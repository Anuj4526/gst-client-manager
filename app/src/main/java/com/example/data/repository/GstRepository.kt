package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.ClientEntity
import com.example.data.local.GstReturnEntity
import com.example.data.local.NoteEntity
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
import com.squareup.moshi.JsonClass
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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

/**
 * All reads and writes go to the on-device Room database ([AppDatabase]) only. There is no
 * account, no server and no network call anywhere in this class: everything the user adds stays
 * on this phone, and the only way data leaves is the explicit export/backup file in [BackupScreen].
 */
class GstRepository(private val database: AppDatabase) {

    private val clientDao = database.clientDao()
    private val gstReturnDao = database.gstReturnDao()
    private val noteDao = database.noteDao()

    private val safeIdRegex = Regex("^[a-zA-Z0-9_\\-]+$")

    private fun newId(): String = UUID.randomUUID().toString()

    private fun buildReturnId(
        clientId: String,
        financialYear: String,
        monthIndex: Int,
        returnType: ReturnType
    ): String = "${clientId}_${financialYear}_${monthIndex}_${returnType.name}"

    // ----- Clients -----

    fun observeAllClients(): Flow<List<ClientModel>> =
        clientDao.observeAll().map { list -> list.map { it.toModel() } }

    fun observeClientById(clientId: String): Flow<ClientModel?> {
        if (clientId.isBlank()) return flowOf(null)
        return clientDao.observeById(clientId).map { it?.toModel() }
    }

    fun observeDashboardMetrics(
        financialYear: String,
        selectedMonthIndex: Int?
    ): Flow<DashboardMetrics> {
        val returnsFlow = gstReturnDao.observeForYear(financialYear)
            .map { list -> list.map { it.toModel() } }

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
        val cleanedName = clientName.trim().take(150)
        val cleanedTrade = tradeName.trim().take(150)
        val cleanedMobile = mobileNumber.trim().take(20)
        if (cleanedName.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Client Name is required."))
        }

        try {
            val now = System.currentTimeMillis()
            val existing = if (id.isNotBlank()) clientDao.getByIdOnce(id) else null
            val resolvedId = id.ifBlank { newId() }
            val entity = ClientEntity(
                id = resolvedId,
                clientName = cleanedName,
                tradeName = cleanedTrade,
                status = status.name,
                mobileNumber = cleanedMobile,
                filingFrequency = filingFrequency.name,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            clientDao.upsert(entity)
            Result.success(resolvedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateClientStatus(clientId: String, status: ClientStatus): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val existing = clientDao.getByIdOnce(clientId)
                    ?: return@withContext Result.failure(IllegalStateException("Client not found."))
                // Inactive clients' historical records are NEVER deleted.
                clientDao.upsert(
                    existing.copy(status = status.name, updatedAt = System.currentTimeMillis())
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun deleteClient(clientId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            database.withTransaction {
                gstReturnDao.deleteForClient(clientId)
                noteDao.detachClient(clientId, System.currentTimeMillis())
                clientDao.deleteById(clientId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ----- Returns -----

    fun observeReturnsForClientYear(
        clientId: String,
        financialYear: String
    ): Flow<List<GstReturnRecord>> {
        if (clientId.isBlank()) return flowOf(emptyList())
        return gstReturnDao.observeForClientYear(clientId, financialYear).map { list ->
            list.map { it.toModel() }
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
        val cleanedDate = actualFilingDate.trim().take(20)
        val cleanedRemarks = remarks.trim().take(500)
        if (filingStatus == FilingStatus.FILED && cleanedDate.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Actual Filing Date is mandatory when marking a return as Filed.")
            )
        }

        try {
            val effectiveDate = if (filingStatus == FilingStatus.FILED) cleanedDate else ""
            val taxPeriod = FinancialYearHelper.taxPeriodLabel(financialYear, monthIndex, filingFrequency).take(40)
            val docId = buildReturnId(clientId, financialYear, monthIndex, returnType)
            val existing = gstReturnDao.getByIdOnce(docId)

            if (existing != null && existing.isLocked && !authorizedUnlock) {
                return@withContext Result.failure(
                    IllegalStateException("This filed return is locked. Unlock with your Security PIN before editing.")
                )
            }

            val now = System.currentTimeMillis()
            val willBeLocked = filingStatus == FilingStatus.FILED
            val entity = GstReturnEntity(
                id = docId,
                clientId = clientId,
                financialYear = financialYear,
                monthIndex = monthIndex,
                returnType = returnType.name,
                filingStatus = filingStatus.name,
                actualFilingDate = effectiveDate,
                taxPeriod = taxPeriod,
                remarks = cleanedRemarks,
                isLocked = willBeLocked,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            gstReturnDao.upsert(entity)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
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

        try {
            val existingByDocId = gstReturnDao.getForClientYearOnce(clientId, financialYear)
                .associateBy { it.id }

            val now = System.currentTimeMillis()
            val toUpsert = mutableListOf<GstReturnEntity>()
            var updatedCount = 0

            for (monthIndex in cleanedMonths) {
                val taxPeriod = FinancialYearHelper.taxPeriodLabel(financialYear, monthIndex, filingFrequency).take(40)
                for (returnType in cleanedTypes) {
                    val docId = buildReturnId(clientId, financialYear, monthIndex, returnType)
                    val existing = existingByDocId[docId]
                    if (existing != null && existing.isLocked && !overwriteLocked) {
                        continue
                    }

                    val willBeLocked = filingStatus == FilingStatus.FILED
                    val resolvedRemarks = if (cleanedRemarks.isNotBlank()) {
                        cleanedRemarks
                    } else {
                        existing?.remarks ?: ""
                    }.take(500)

                    toUpsert.add(
                        GstReturnEntity(
                            id = docId,
                            clientId = clientId,
                            financialYear = financialYear,
                            monthIndex = monthIndex,
                            returnType = returnType.name,
                            filingStatus = filingStatus.name,
                            actualFilingDate = effectiveDate,
                            taxPeriod = taxPeriod,
                            remarks = resolvedRemarks,
                            isLocked = willBeLocked,
                            createdAt = existing?.createdAt ?: now,
                            updatedAt = now
                        )
                    )
                    updatedCount++
                }
            }

            if (toUpsert.isNotEmpty()) {
                gstReturnDao.upsertAll(toUpsert)
            }
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ----- Notes -----

    fun observeAllNotesWithClient(): Flow<List<NoteModel>> {
        val notesFlow = noteDao.observeAll().map { list ->
            list.map { it.toModel() }
        }
        return combine(notesFlow, observeAllClients()) { notes, clients ->
            val clientNamesById = clients.associate { it.id to it.clientName }
            notes.map { note ->
                note.copy(linkedClientName = note.clientId?.let { clientNamesById[it] })
            }
        }
    }

    fun observeNotesForClient(clientId: String): Flow<List<NoteModel>> {
        if (clientId.isBlank()) return flowOf(emptyList())
        val notesFlow = noteDao.observeForClient(clientId).map { list -> list.map { it.toModel() } }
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
        val cleanedTitle = title.trim().take(200)
        val cleanedDesc = description.trim().take(2000)
        if (cleanedTitle.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Note Title is required."))
        }
        val normalizedClientId = clientId?.trim()?.takeIf { it.isNotEmpty() }

        try {
            val now = System.currentTimeMillis()
            val existing = if (id.isNotBlank()) noteDao.getByIdOnce(id) else null
            val resolvedId = id.ifBlank { newId() }
            val entity = NoteEntity(
                id = resolvedId,
                title = cleanedTitle,
                description = cleanedDesc,
                clientId = normalizedClientId,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            noteDao.upsert(entity)
            Result.success(resolvedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            noteDao.deleteById(noteId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ----- Export / backup -----

    suspend fun getExportRows(financialYearFilter: String? = null): List<ExportRow> = withContext(Dispatchers.IO) {
        val clients = clientDao.getAllOnce().map { it.toModel() }.sortedBy { it.clientName.lowercase() }

        val allReturns = if (financialYearFilter != null) {
            gstReturnDao.getForYearOnce(financialYearFilter)
        } else {
            gstReturnDao.getAllOnce()
        }.map { it.toModel() }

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
    }

    suspend fun getAllNotesOnce(): List<NoteModel> = withContext(Dispatchers.IO) {
        val clientsById = clientDao.getAllOnce().associate { it.id to it.clientName }
        noteDao.getAllOnce()
            .map { it.toModel() }
            .map { note -> note.copy(linkedClientName = note.clientId?.let { clientsById[it] }) }
    }

    suspend fun buildFullBackupPayload(): FullBackupPayload = withContext(Dispatchers.IO) {
        val clients = clientDao.getAllOnce().map { c ->
            BackupClientDto(
                id = c.id,
                clientName = c.clientName,
                tradeName = c.tradeName,
                status = c.status,
                mobileNumber = c.mobileNumber,
                filingFrequency = c.filingFrequency,
                createdAt = c.createdAt,
                updatedAt = c.updatedAt
            )
        }
        val returns = gstReturnDao.getAllOnce().map { r ->
            BackupReturnDto(
                id = r.id,
                clientId = r.clientId,
                financialYear = r.financialYear,
                monthIndex = r.monthIndex,
                returnType = r.returnType,
                filingStatus = r.filingStatus,
                actualFilingDate = r.actualFilingDate,
                taxPeriod = r.taxPeriod,
                remarks = r.remarks,
                isLocked = r.isLocked,
                updatedAt = r.updatedAt
            )
        }
        val notes = noteDao.getAllOnce().map { n ->
            BackupNoteDto(
                id = n.id,
                title = n.title,
                description = n.description,
                clientId = n.clientId,
                createdAt = n.createdAt,
                updatedAt = n.updatedAt
            )
        }
        FullBackupPayload(clients = clients, returns = returns, notes = notes)
    }

    suspend fun restoreFromBackupPayload(payload: FullBackupPayload) = withContext(Dispatchers.IO) {
        database.withTransaction {
            // 1. Clear everything currently on this phone before writing the restored data.
            gstReturnDao.deleteAll()
            noteDao.deleteAll()
            clientDao.deleteAll()

            // 2. Clients first, remembering old id -> new id so returns/notes can relink.
            val clientIdMap = mutableMapOf<String, String>()
            for (dto in payload.clients) {
                val safeId = sanitizeOrGenerateId(dto.id)
                clientIdMap[dto.id] = safeId
                clientDao.upsert(
                    ClientEntity(
                        id = safeId,
                        clientName = dto.clientName.trim().ifBlank { "Unnamed Client" }.take(150),
                        tradeName = dto.tradeName.trim().take(150),
                        status = ClientStatus.fromString(dto.status).name,
                        mobileNumber = dto.mobileNumber.trim().take(20),
                        filingFrequency = FilingFrequency.fromString(dto.filingFrequency).name,
                        createdAt = dto.createdAt,
                        updatedAt = dto.updatedAt
                    )
                )
            }

            // 3. Returns and notes, referencing the (possibly remapped) client ids.
            val returnEntities = mutableListOf<GstReturnEntity>()
            for (dto in payload.returns) {
                val mappedClientId = clientIdMap[dto.clientId] ?: continue
                if (dto.monthIndex !in 0..11) continue
                val returnType = ReturnType.fromString(dto.returnType)
                val filingStatus = FilingStatus.fromString(dto.filingStatus)
                val fy = dto.financialYear.trim().take(12).ifBlank { FinancialYearHelper.currentFinancialYear() }
                val docId = buildReturnId(mappedClientId, fy, dto.monthIndex, returnType)
                val taxPeriod = dto.taxPeriod.trim().take(40)
                    .ifBlank { FinancialYearHelper.taxPeriodLabel(fy, dto.monthIndex) }
                returnEntities.add(
                    GstReturnEntity(
                        id = docId,
                        clientId = mappedClientId,
                        financialYear = fy,
                        monthIndex = dto.monthIndex,
                        returnType = returnType.name,
                        filingStatus = filingStatus.name,
                        actualFilingDate = dto.actualFilingDate.trim().take(20),
                        taxPeriod = taxPeriod,
                        remarks = dto.remarks.trim().take(500),
                        isLocked = dto.isLocked,
                        createdAt = dto.updatedAt,
                        updatedAt = dto.updatedAt
                    )
                )
            }
            if (returnEntities.isNotEmpty()) {
                gstReturnDao.upsertAll(returnEntities)
            }

            for (dto in payload.notes) {
                val safeNoteId = sanitizeOrGenerateId(dto.id)
                val mappedClientId = dto.clientId?.let { clientIdMap[it] }
                noteDao.upsert(
                    NoteEntity(
                        id = safeNoteId,
                        title = dto.title.trim().ifBlank { "Restored Note" }.take(200),
                        description = dto.description.trim().take(2000),
                        clientId = mappedClientId,
                        createdAt = dto.createdAt,
                        updatedAt = dto.updatedAt
                    )
                )
            }
        }
    }

    private fun sanitizeOrGenerateId(candidate: String): String {
        val trimmed = candidate.trim()
        return if (trimmed.length in 1..128 && safeIdRegex.matches(trimmed)) trimmed else newId()
    }

    private fun ClientEntity.toModel(): ClientModel = ClientModel(
        id = id,
        clientName = clientName,
        tradeName = tradeName,
        status = ClientStatus.fromString(status),
        mobileNumber = mobileNumber,
        filingFrequency = FilingFrequency.fromString(filingFrequency),
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun GstReturnEntity.toModel(): GstReturnRecord = GstReturnRecord(
        id = id,
        clientId = clientId,
        financialYear = financialYear,
        monthIndex = monthIndex,
        returnType = ReturnType.fromString(returnType),
        filingStatus = FilingStatus.fromString(filingStatus),
        actualFilingDate = actualFilingDate,
        taxPeriod = taxPeriod.ifBlank { FinancialYearHelper.taxPeriodLabel(financialYear, monthIndex) },
        remarks = remarks,
        isLocked = isLocked,
        updatedAt = updatedAt
    )

    private fun NoteEntity.toModel(): NoteModel = NoteModel(
        id = id,
        title = title,
        description = description,
        clientId = clientId?.takeIf { it.isNotBlank() },
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
