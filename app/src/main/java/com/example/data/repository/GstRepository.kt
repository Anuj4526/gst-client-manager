package com.example.data.repository

import com.example.data.firebase.FirestoreClient
import com.example.data.firebase.FirestoreGstReturn
import com.example.data.firebase.FirestoreNote
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.domain.model.ClientModel
import com.example.domain.model.ClientStatus
import com.example.domain.model.DashboardMetrics
import com.example.domain.model.ExportRow
import com.example.domain.model.FilingFrequency
import com.example.domain.model.FilingStatus
import com.example.domain.model.FinancialYearHelper
import com.example.domain.model.GstReturnRecord
import com.example.domain.model.NoteModel
import com.example.domain.model.ReturnType
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@JsonClass(generateAdapter = true)
data class BackupClientDto(
    val id: String,
    val clientName: String,
    val tradeName: String,
    val status: String,
    val mobileNumber: String = "",
    val filingFrequency: String = "MONTHLY",
    val createdAt: Long,
    val updatedAt: Long
)

@JsonClass(generateAdapter = true)
data class BackupReturnDto(
    val id: String,
    val clientId: String,
    val financialYear: String,
    val monthIndex: Int,
    val returnType: String,
    val filingStatus: String,
    val actualFilingDate: String,
    val taxPeriod: String,
    val remarks: String,
    val isLocked: Boolean,
    val updatedAt: Long
)

@JsonClass(generateAdapter = true)
data class BackupNoteDto(
    val id: String,
    val title: String,
    val description: String,
    val clientId: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@JsonClass(generateAdapter = true)
data class FullBackupPayload(
    val schemaVersion: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val clients: List<BackupClientDto>,
    val returns: List<BackupReturnDto>,
    val notes: List<BackupNoteDto>
)

class GstRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private val safeDocIdRegex = Regex("^[a-zA-Z0-9_\\-]+$")

    private fun currentUid(): String? = auth.currentUser?.uid

    private fun requireUid(): String =
        currentUid() ?: throw IllegalStateException("Please sign in with Google to access your cloud records.")

    private fun userDocRef(uid: String) = firestore.collection("users").document(uid)
    private fun clientsCol(uid: String) = userDocRef(uid).collection("clients")
    private fun returnsCol(uid: String) = userDocRef(uid).collection("gst_returns")
    private fun notesCol(uid: String) = userDocRef(uid).collection("notes")

    private fun buildReturnDocId(
        clientId: String,
        financialYear: String,
        monthIndex: Int,
        returnType: ReturnType
    ): String = "${clientId}_${financialYear}_${monthIndex}_${returnType.name}"

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = user.uid
        val path = "users/$uid"
        try {
            val docRef = userDocRef(uid)
            val snapshot = docRef.get().await()
            val safeName = (user.displayName ?: "").trim().take(100)
            val safeEmail = (user.email ?: "").trim().take(200)
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val update = mapOf(
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(update).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path)
            } catch (wrapped: RuntimeException) {
                Result.failure(wrapped)
            }
        }
    }

    fun observeAllClients(): Flow<List<ClientModel>> {
        val uid = currentUid() ?: return flowOf(emptyList())
        return clientsCol(uid).snapshots().map { snapshot ->
            snapshot.documents
                .mapNotNull { doc -> doc.toClientModel() }
                .sortedByDescending { it.updatedAt }
        }
    }

    fun observeClientById(clientId: String): Flow<ClientModel?> {
        val uid = currentUid() ?: return flowOf(null)
        if (clientId.isBlank() || !safeDocIdRegex.matches(clientId)) return flowOf(null)
        return clientsCol(uid).document(clientId).snapshots().map { doc ->
            if (doc.exists()) doc.toClientModel() else null
        }
    }

    fun observeDashboardMetrics(
        financialYear: String,
        selectedMonthIndex: Int?
    ): Flow<DashboardMetrics> {
        val uid = currentUid() ?: return flowOf(DashboardMetrics())
        val returnsFlow = returnsCol(uid)
            .whereEqualTo("financialYear", financialYear)
            .snapshots()
            .map { snapshot -> snapshot.documents.mapNotNull { it.toGstReturnRecord() } }

        return combine(observeAllClients(), returnsFlow) { clients, returnRecords ->
            val activeClients = clients.filter { it.status == ClientStatus.ACTIVE }
            val inactiveCount = clients.size - activeClients.size
            val clientsById = clients.associateBy { it.id }

            val returnsByKey = returnRecords.associateBy {
                "${it.clientId}_${it.monthIndex}_${it.returnType.name}"
            }

            val monthsToEvaluate = if (selectedMonthIndex != null) {
                listOf(selectedMonthIndex)
            } else {
                val currentFy = FinancialYearHelper.currentFinancialYear()
                if (financialYear == currentFy) {
                    (0..FinancialYearHelper.currentFiscalMonthIndex()).toList()
                } else {
                    (0..11).toList()
                }
            }

            var gstr1Filed = 0
            var gstr1Pending = 0
            var gstr3bFiled = 0
            var gstr3bPending = 0

            val filteredReturns = if (selectedMonthIndex != null) {
                returnRecords.filter { ret ->
                    val freq = clientsById[ret.clientId]?.filingFrequency ?: FilingFrequency.MONTHLY
                    ret.monthIndex == selectedMonthIndex &&
                        (freq == FilingFrequency.MONTHLY || ret.monthIndex in FinancialYearHelper.quarterEndMonthIndices)
                }
            } else {
                returnRecords.filter { ret ->
                    val freq = clientsById[ret.clientId]?.filingFrequency ?: FilingFrequency.MONTHLY
                    ret.monthIndex in monthsToEvaluate &&
                        (freq == FilingFrequency.MONTHLY || ret.monthIndex in FinancialYearHelper.quarterEndMonthIndices)
                }
            }

            for (ret in filteredReturns) {
                if (ret.filingStatus == FilingStatus.FILED) {
                    when (ret.returnType) {
                        ReturnType.GSTR_1 -> gstr1Filed++
                        ReturnType.GSTR_3B -> gstr3bFiled++
                    }
                }
            }

            for (client in activeClients) {
                val applicableMonths = if (client.filingFrequency == FilingFrequency.QUARTERLY) {
                    monthsToEvaluate.filter { it in FinancialYearHelper.quarterEndMonthIndices }
                } else {
                    monthsToEvaluate
                }
                for (month in applicableMonths) {
                    val r1 = returnsByKey["${client.id}_${month}_${ReturnType.GSTR_1.name}"]
                    if ((r1?.filingStatus ?: FilingStatus.PENDING) == FilingStatus.PENDING) {
                        gstr1Pending++
                    }
                    val r3b = returnsByKey["${client.id}_${month}_${ReturnType.GSTR_3B.name}"]
                    if ((r3b?.filingStatus ?: FilingStatus.PENDING) == FilingStatus.PENDING) {
                        gstr3bPending++
                    }
                }
            }

            DashboardMetrics(
                totalClients = clients.size,
                activeClients = activeClients.size,
                inactiveClients = inactiveCount,
                gstr1Filed = gstr1Filed,
                gstr1Pending = gstr1Pending,
                gstr3bFiled = gstr3bFiled,
                gstr3bPending = gstr3bPending,
                recentClients = clients.take(5)
            )
        }
    }

    suspend fun saveClient(
        id: String = "",
        clientName: String,
        tradeName: String,
        status: ClientStatus,
        mobileNumber: String = "",
        filingFrequency: FilingFrequency = FilingFrequency.MONTHLY
    ): Result<String> = withContext(Dispatchers.IO) {
        val uid = requireUid()
        val cleanedName = clientName.trim().take(150)
        val cleanedTrade = tradeName.trim().take(150)
        val cleanedMobile = mobileNumber.trim().take(20)
        if (cleanedName.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Client Name is required."))
        }

        val isCreate = id.isBlank()
        val docRef = if (isCreate) clientsCol(uid).document() else clientsCol(uid).document(id)
        val path = "users/$uid/clients/${docRef.id}"
        try {
            if (isCreate) {
                val payload = mapOf(
                    "clientName" to cleanedName,
                    "tradeName" to cleanedTrade,
                    "status" to status.name,
                    "mobileNumber" to cleanedMobile,
                    "filingFrequency" to filingFrequency.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val update = mapOf(
                    "clientName" to cleanedName,
                    "tradeName" to cleanedTrade,
                    "status" to status.name,
                    "mobileNumber" to cleanedMobile,
                    "filingFrequency" to filingFrequency.name,
                    "gstUsername" to FieldValue.delete(),
                    "gstPassword" to FieldValue.delete(),
                    "ewayBillId" to FieldValue.delete(),
                    "ewayBillPassword" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(update).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            } catch (wrapped: RuntimeException) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun updateClientStatus(clientId: String, status: ClientStatus): Result<Unit> =
        withContext(Dispatchers.IO) {
            val uid = requireUid()
            val path = "users/$uid/clients/$clientId"
            try {
                // Inactive clients' historical records are NEVER deleted.
                clientsCol(uid).document(clientId).update(
                    mapOf(
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                try {
                    handleFirestoreError(e, OperationType.UPDATE, path)
                } catch (wrapped: RuntimeException) {
                    Result.failure(wrapped)
                }
            }
        }

    suspend fun deleteClient(clientId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = requireUid()
        val path = "users/$uid/clients/$clientId"
        try {
            val clientReturns = returnsCol(uid).whereEqualTo("clientId", clientId).get().await()
            val linkedNotes = notesCol(uid).whereEqualTo("clientId", clientId).get().await()

            val operations = mutableListOf<suspend (com.google.firebase.firestore.WriteBatch) -> Unit>()
            for (retDoc in clientReturns.documents) {
                operations.add { batch -> batch.delete(retDoc.reference) }
            }
            for (noteDoc in linkedNotes.documents) {
                operations.add { batch ->
                    batch.update(
                        noteDoc.reference,
                        mapOf(
                            "clientId" to null,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            operations.add { batch -> batch.delete(clientsCol(uid).document(clientId)) }
            commitChunkedBatches(operations)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.DELETE, path)
            } catch (wrapped: RuntimeException) {
                Result.failure(wrapped)
            }
        }
    }

    fun observeReturnsForClientYear(
        clientId: String,
        financialYear: String
    ): Flow<List<GstReturnRecord>> {
        val uid = currentUid() ?: return flowOf(emptyList())
        if (clientId.isBlank()) return flowOf(emptyList())
        return returnsCol(uid)
            .whereEqualTo("clientId", clientId)
            .whereEqualTo("financialYear", financialYear)
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { it.toGstReturnRecord() }
                    .sortedWith(compareBy<GstReturnRecord> { it.monthIndex }.thenBy { it.returnType.name })
            }
    }

    suspend fun saveGstReturn(
        clientId: String,
        financialYear: String,
        monthIndex: Int,
        returnType: ReturnType,
        filingStatus: FilingStatus,
        actualFilingDate: String,
        remarks: String,
        authorizedUnlock: Boolean,
        filingFrequency: FilingFrequency = FilingFrequency.MONTHLY
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = requireUid()
        val cleanedDate = actualFilingDate.trim().take(20)
        val cleanedRemarks = remarks.trim().take(500)
        if (filingStatus == FilingStatus.FILED && cleanedDate.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Actual Filing Date is mandatory when marking a return as Filed.")
            )
        }

        val effectiveDate = if (filingStatus == FilingStatus.FILED) cleanedDate else ""
        val taxPeriod = FinancialYearHelper.taxPeriodLabel(financialYear, monthIndex, filingFrequency).take(40)
        val docId = buildReturnDocId(clientId, financialYear, monthIndex, returnType)
        val docRef = returnsCol(uid).document(docId)
        val path = "users/$uid/gst_returns/$docId"

        try {
            val existingSnap = docRef.get().await()
            val existing = if (existingSnap.exists()) existingSnap.toGstReturnRecord() else null

            if (existing != null && existing.isLocked && !authorizedUnlock) {
                return@withContext Result.failure(
                    IllegalStateException("This filed return is locked. Unlock with your Security PIN before editing.")
                )
            }

            val willBeLocked = filingStatus == FilingStatus.FILED
            if (existing == null) {
                val payload = mapOf(
                    "clientId" to clientId,
                    "financialYear" to financialYear,
                    "monthIndex" to monthIndex,
                    "returnType" to returnType.name,
                    "filingStatus" to filingStatus.name,
                    "actualFilingDate" to effectiveDate,
                    "taxPeriod" to taxPeriod,
                    "remarks" to cleanedRemarks,
                    "locked" to willBeLocked,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val update = mapOf(
                    "filingStatus" to filingStatus.name,
                    "actualFilingDate" to effectiveDate,
                    "taxPeriod" to taxPeriod,
                    "remarks" to cleanedRemarks,
                    "locked" to willBeLocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(update).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path)
            } catch (wrapped: RuntimeException) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun bulkSaveGstReturns(
        clientId: String,
        financialYear: String,
        monthIndices: List<Int>,
        returnTypes: List<ReturnType>,
        filingStatus: FilingStatus,
        actualFilingDate: String,
        remarks: String,
        overwriteLocked: Boolean,
        filingFrequency: FilingFrequency = FilingFrequency.MONTHLY
    ): Result<Int> = withContext(Dispatchers.IO) {
        val uid = requireUid()
        val cleanedMonths = monthIndices.distinct().filter { it in 0..11 }
        val cleanedTypes = returnTypes.distinct()
        if (cleanedMonths.isEmpty() || cleanedTypes.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Select at least one period and one return type.")
            )
        }

        val cleanedDate = actualFilingDate.trim().take(20)
        val effectiveDate = if (filingStatus == FilingStatus.FILED) {
            cleanedDate.ifBlank { FinancialYearHelper.formatIsoDate(System.currentTimeMillis()) }
        } else {
            ""
        }
        val cleanedRemarks = remarks.trim().take(500)
        val path = "users/$uid/gst_returns"

        try {
            val existingDocs = returnsCol(uid)
                .whereEqualTo("clientId", clientId)
                .whereEqualTo("financialYear", financialYear)
                .get()
                .await()
                .documents
                .mapNotNull { it.toGstReturnRecord() }
                .associateBy { it.id }

            val operations = mutableListOf<suspend (com.google.firebase.firestore.WriteBatch) -> Unit>()
            var updatedCount = 0

            for (monthIndex in cleanedMonths) {
                val taxPeriod = FinancialYearHelper.taxPeriodLabel(financialYear, monthIndex, filingFrequency).take(40)
                for (returnType in cleanedTypes) {
                    val docId = buildReturnDocId(clientId, financialYear, monthIndex, returnType)
                    val existing = existingDocs[docId]
                    if (existing != null && existing.isLocked && !overwriteLocked) {
                        continue
                    }

                    val willBeLocked = filingStatus == FilingStatus.FILED
                    val resolvedRemarks = if (cleanedRemarks.isNotBlank()) {
                        cleanedRemarks
                    } else {
                        existing?.remarks ?: ""
                    }.take(500)

                    val docRef = returnsCol(uid).document(docId)
                    if (existing == null) {
                        val payload = mapOf(
                            "clientId" to clientId,
                            "financialYear" to financialYear,
                            "monthIndex" to monthIndex,
                            "returnType" to returnType.name,
                            "filingStatus" to filingStatus.name,
                            "actualFilingDate" to effectiveDate,
                            "taxPeriod" to taxPeriod,
                            "remarks" to resolvedRemarks,
                            "locked" to willBeLocked,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        operations.add { batch -> batch.set(docRef, payload) }
                    } else {
                        val update = mapOf(
                            "filingStatus" to filingStatus.name,
                            "actualFilingDate" to effectiveDate,
                            "taxPeriod" to taxPeriod,
                            "remarks" to resolvedRemarks,
                            "locked" to willBeLocked,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        operations.add { batch -> batch.update(docRef, update) }
                    }
                    updatedCount++
                }
            }

            if (operations.isNotEmpty()) {
                commitChunkedBatches(operations)
            }
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path)
            } catch (wrapped: RuntimeException) {
                Result.failure(wrapped)
            }
        }
    }

    fun observeAllNotesWithClient(): Flow<List<NoteModel>> {
        val uid = currentUid() ?: return flowOf(emptyList())
        val notesFlow = notesCol(uid).snapshots().map { snapshot ->
            snapshot.documents
                .mapNotNull { it.toNoteModel() }
                .sortedByDescending { it.updatedAt }
        }
        return combine(notesFlow, observeAllClients()) { notes, clients ->
            val clientNamesById = clients.associate { it.id to it.clientName }
            notes.map { note ->
                note.copy(linkedClientName = note.clientId?.let { clientNamesById[it] })
            }
        }
    }

    fun observeNotesForClient(clientId: String): Flow<List<NoteModel>> {
        val uid = currentUid() ?: return flowOf(emptyList())
        if (clientId.isBlank()) return flowOf(emptyList())
        val notesFlow = notesCol(uid)
            .whereEqualTo("clientId", clientId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { it.toNoteModel() }
                    .sortedByDescending { it.updatedAt }
            }
        return combine(notesFlow, observeClientById(clientId)) { notes, client ->
            notes.map { note -> note.copy(linkedClientName = client?.clientName) }
        }
    }

    suspend fun saveNote(
        id: String = "",
        title: String,
        description: String,
        clientId: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        val uid = requireUid()
        val cleanedTitle = title.trim().take(200)
        val cleanedDesc = description.trim().take(2000)
        if (cleanedTitle.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Note Title is required."))
        }
        val normalizedClientId = clientId?.trim()?.takeIf { it.isNotEmpty() }
        val isCreate = id.isBlank()
        val docRef = if (isCreate) notesCol(uid).document() else notesCol(uid).document(id)
        val path = "users/$uid/notes/${docRef.id}"

        try {
            if (isCreate) {
                val payload = mapOf<String, Any?>(
                    "title" to cleanedTitle,
                    "description" to cleanedDesc,
                    "clientId" to normalizedClientId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val update = mapOf<String, Any?>(
                    "title" to cleanedTitle,
                    "description" to cleanedDesc,
                    "clientId" to normalizedClientId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(update).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            } catch (wrapped: RuntimeException) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = requireUid()
        val path = "users/$uid/notes/$noteId"
        try {
            notesCol(uid).document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.DELETE, path)
            } catch (wrapped: RuntimeException) {
                Result.failure(wrapped)
            }
        }
    }

    suspend fun getExportRows(financialYearFilter: String? = null): List<ExportRow> = withContext(Dispatchers.IO) {
        val uid = requireUid()
        try {
            val clients = clientsCol(uid).get().await().documents
                .mapNotNull { it.toClientModel() }
                .sortedBy { it.clientName.lowercase() }

            val returnsQuery = if (financialYearFilter != null) {
                returnsCol(uid).whereEqualTo("financialYear", financialYearFilter)
            } else {
                returnsCol(uid)
            }
            val allReturns = returnsQuery.get().await().documents
                .mapNotNull { it.toGstReturnRecord() }

            val returnsByClient = allReturns.groupBy { it.clientId }
            val defaultFy = financialYearFilter ?: FinancialYearHelper.currentFinancialYear()

            val rows = mutableListOf<ExportRow>()
            for (client in clients) {
                val clientReturns = returnsByClient[client.id].orEmpty()
                    .sortedWith(compareBy<GstReturnRecord>({ it.financialYear }, { it.monthIndex }, { it.returnType.name }))
                val statusLabel = client.status.label
                if (clientReturns.isEmpty()) {
                    rows.add(
                        ExportRow(
                            clientName = client.clientName,
                            tradeName = client.tradeName,
                            clientStatus = statusLabel,
                            financialYear = defaultFy,
                            month = "-",
                            returnType = "-",
                            filingStatus = "Pending",
                            actualFilingDate = "",
                            taxPeriod = "-",
                            remarks = ""
                        )
                    )
                } else {
                    for (ret in clientReturns) {
                        rows.add(
                            ExportRow(
                                clientName = client.clientName,
                                tradeName = client.tradeName,
                                clientStatus = "$statusLabel (${client.filingFrequency.shortLabel})",
                                financialYear = ret.financialYear,
                                month = FinancialYearHelper.periodShortName(ret.monthIndex, client.filingFrequency),
                                returnType = ret.returnType.displayName,
                                filingStatus = ret.filingStatus.label,
                                actualFilingDate = ret.actualFilingDate,
                                taxPeriod = ret.taxPeriod,
                                remarks = ret.remarks
                            )
                        )
                    }
                }
            }
            rows
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid/clients")
        }
    }

    suspend fun getAllNotesOnce(): List<NoteModel> = withContext(Dispatchers.IO) {
        val uid = requireUid()
        try {
            val clientsById = clientsCol(uid).get().await().documents
                .mapNotNull { it.toClientModel() }
                .associate { it.id to it.clientName }
            notesCol(uid).get().await().documents
                .mapNotNull { it.toNoteModel() }
                .sortedByDescending { it.updatedAt }
                .map { note -> note.copy(linkedClientName = note.clientId?.let { clientsById[it] }) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid/notes")
        }
    }

    suspend fun buildFullBackupPayload(): FullBackupPayload = withContext(Dispatchers.IO) {
        val uid = requireUid()
        try {
            val clients = clientsCol(uid).get().await().documents
                .mapNotNull { it.toClientModel() }
                .map { c ->
                    BackupClientDto(
                        id = c.id,
                        clientName = c.clientName,
                        tradeName = c.tradeName,
                        status = c.status.name,
                        mobileNumber = c.mobileNumber,
                        filingFrequency = c.filingFrequency.name,
                        createdAt = c.createdAt,
                        updatedAt = c.updatedAt
                    )
                }
            val returns = returnsCol(uid).get().await().documents
                .mapNotNull { it.toGstReturnRecord() }
                .map { r ->
                    BackupReturnDto(
                        id = r.id,
                        clientId = r.clientId,
                        financialYear = r.financialYear,
                        monthIndex = r.monthIndex,
                        returnType = r.returnType.name,
                        filingStatus = r.filingStatus.name,
                        actualFilingDate = r.actualFilingDate,
                        taxPeriod = r.taxPeriod,
                        remarks = r.remarks,
                        isLocked = r.isLocked,
                        updatedAt = r.updatedAt
                    )
                }
            val notes = notesCol(uid).get().await().documents
                .mapNotNull { it.toNoteModel() }
                .map { n ->
                    BackupNoteDto(
                        id = n.id,
                        title = n.title,
                        description = n.description,
                        clientId = n.clientId,
                        createdAt = n.createdAt,
                        updatedAt = n.updatedAt
                    )
                }
            FullBackupPayload(
                clients = clients,
                returns = returns,
                notes = notes
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid")
        }
    }

    suspend fun restoreFromBackupPayload(payload: FullBackupPayload) = withContext(Dispatchers.IO) {
        val uid = requireUid()
        try {
            // 1. Delete existing child docs first, then clients
            val existingReturns = returnsCol(uid).get().await().documents
            val existingNotes = notesCol(uid).get().await().documents
            val existingClients = clientsCol(uid).get().await().documents

            val deleteOps = mutableListOf<suspend (com.google.firebase.firestore.WriteBatch) -> Unit>()
            existingReturns.forEach { doc -> deleteOps.add { it.delete(doc.reference) } }
            existingNotes.forEach { doc -> deleteOps.add { it.delete(doc.reference) } }
            existingClients.forEach { doc -> deleteOps.add { it.delete(doc.reference) } }
            commitChunkedBatches(deleteOps)

            // 2. Commit clients FIRST so Firestore exists() rules pass for gst_returns & linked notes
            val clientIdMap = mutableMapOf<String, String>()
            val clientOps = mutableListOf<suspend (com.google.firebase.firestore.WriteBatch) -> Unit>()
            for (dto in payload.clients) {
                val safeId = sanitizeOrGenerateId(dto.id) { clientsCol(uid).document().id }
                clientIdMap[dto.id] = safeId
                val docRef = clientsCol(uid).document(safeId)
                val status = ClientStatus.fromString(dto.status).name
                val clientName = dto.clientName.trim().ifBlank { "Unnamed Client" }.take(150)
                val tradeName = dto.tradeName.trim().take(150)
                val mobileNumber = dto.mobileNumber.trim().take(20)
                val filingFrequency = FilingFrequency.fromString(dto.filingFrequency).name
                val data = mapOf(
                    "clientName" to clientName,
                    "tradeName" to tradeName,
                    "status" to status,
                    "mobileNumber" to mobileNumber,
                    "filingFrequency" to filingFrequency,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                clientOps.add { it.set(docRef, data) }
            }
            commitChunkedBatches(clientOps)

            // 3. Commit gst_returns and notes referencing committed clients
            val childOps = mutableListOf<suspend (com.google.firebase.firestore.WriteBatch) -> Unit>()
            for (dto in payload.returns) {
                val mappedClientId = clientIdMap[dto.clientId] ?: continue
                if (dto.monthIndex !in 0..11) continue
                val returnType = ReturnType.fromString(dto.returnType)
                val filingStatus = FilingStatus.fromString(dto.filingStatus)
                val fy = dto.financialYear.trim().take(12).ifBlank { FinancialYearHelper.currentFinancialYear() }
                val docId = buildReturnDocId(mappedClientId, fy, dto.monthIndex, returnType)
                val docRef = returnsCol(uid).document(docId)
                val taxPeriod = dto.taxPeriod.trim().take(40)
                    .ifBlank { FinancialYearHelper.taxPeriodLabel(fy, dto.monthIndex) }
                val data = mapOf(
                    "clientId" to mappedClientId,
                    "financialYear" to fy,
                    "monthIndex" to dto.monthIndex,
                    "returnType" to returnType.name,
                    "filingStatus" to filingStatus.name,
                    "actualFilingDate" to dto.actualFilingDate.trim().take(20),
                    "taxPeriod" to taxPeriod,
                    "remarks" to dto.remarks.trim().take(500),
                    "locked" to dto.isLocked,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                childOps.add { it.set(docRef, data) }
            }

            for (dto in payload.notes) {
                val safeNoteId = sanitizeOrGenerateId(dto.id) { notesCol(uid).document().id }
                val mappedClientId = dto.clientId?.let { clientIdMap[it] }
                val docRef = notesCol(uid).document(safeNoteId)
                val title = dto.title.trim().ifBlank { "Restored Note" }.take(200)
                val desc = dto.description.trim().take(2000)
                val data = mapOf<String, Any?>(
                    "title" to title,
                    "description" to desc,
                    "clientId" to mappedClientId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                childOps.add { it.set(docRef, data) }
            }
            commitChunkedBatches(childOps)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
        }
    }

    private fun sanitizeOrGenerateId(candidate: String, fallback: () -> String): String {
        val trimmed = candidate.trim()
        return if (trimmed.length in 1..128 && safeDocIdRegex.matches(trimmed)) trimmed else fallback()
    }

    private suspend fun commitChunkedBatches(
        operations: List<suspend (com.google.firebase.firestore.WriteBatch) -> Unit>
    ) {
        if (operations.isEmpty()) return
        operations.chunked(450).forEach { chunk ->
            val batch = firestore.batch()
            for (op in chunk) {
                op(batch)
            }
            batch.commit().await()
        }
    }

    private fun DocumentSnapshot.toClientModel(): ClientModel? {
        val dto = toObject(FirestoreClient::class.java) ?: return null
        val createdMillis = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: System.currentTimeMillis()
        val updatedMillis = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: createdMillis
        return ClientModel(
            id = id,
            clientName = dto.clientName,
            tradeName = dto.tradeName,
            status = ClientStatus.fromString(dto.status),
            mobileNumber = dto.mobileNumber,
            filingFrequency = FilingFrequency.fromString(dto.filingFrequency),
            createdAt = createdMillis,
            updatedAt = updatedMillis
        )
    }

    private fun DocumentSnapshot.toGstReturnRecord(): GstReturnRecord? {
        val dto = toObject(FirestoreGstReturn::class.java) ?: return null
        val updatedMillis = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: System.currentTimeMillis()
        return GstReturnRecord(
            id = id,
            clientId = dto.clientId,
            financialYear = dto.financialYear,
            monthIndex = dto.monthIndex,
            returnType = ReturnType.fromString(dto.returnType),
            filingStatus = FilingStatus.fromString(dto.filingStatus),
            actualFilingDate = dto.actualFilingDate,
            taxPeriod = dto.taxPeriod.ifBlank {
                FinancialYearHelper.taxPeriodLabel(dto.financialYear, dto.monthIndex)
            },
            remarks = dto.remarks,
            isLocked = dto.locked,
            updatedAt = updatedMillis
        )
    }

    private fun DocumentSnapshot.toNoteModel(): NoteModel? {
        val dto = toObject(FirestoreNote::class.java) ?: return null
        val createdMillis = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: System.currentTimeMillis()
        val updatedMillis = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: createdMillis
        return NoteModel(
            id = id,
            title = dto.title,
            description = dto.description,
            clientId = dto.clientId?.takeIf { it.isNotBlank() },
            createdAt = createdMillis,
            updatedAt = updatedMillis
        )
    }
}
