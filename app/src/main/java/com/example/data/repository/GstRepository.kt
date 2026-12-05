package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.ClientEntity
import com.example.data.local.GstReturnEntity
import com.example.data.local.NoteEntity
import com.example.data.local.ReturnAuditLogEntity
import com.example.domain.model.ClientModel
import com.example.domain.model.ClientStatus
import com.example.domain.model.DashboardMetrics
import com.example.domain.model.ExportRow
import com.example.domain.model.FilingStatus
import com.example.domain.model.FinancialYearHelper
import com.example.domain.model.GstReturnRecord
import com.example.domain.model.NoteModel
import com.example.domain.model.ReturnType
import com.example.security.KeystoreCryptoManager
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@JsonClass(generateAdapter = true)
data class BackupClientDto(
    val id: Long,
    val clientName: String,
    val tradeName: String,
    val gstin: String,
    val gstPortalLoginId: String,
    val gstPortalPassword: String,
    val mobileNumber: String,
    val status: String,
    val ewayBillLoginId: String,
    val ewayBillPassword: String,
    val createdAt: Long,
    val updatedAt: Long
)

@JsonClass(generateAdapter = true)
data class BackupReturnDto(
    val id: Long,
    val clientId: Long,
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
data class BackupAuditLogDto(
    val id: Long,
    val clientId: Long,
    val financialYear: String,
    val monthIndex: Int,
    val returnType: String,
    val action: String,
    val previousStatus: String,
    val newStatus: String,
    val previousFilingDate: String,
    val newFilingDate: String,
    val previousRemarks: String,
    val newRemarks: String,
    val timestamp: Long
)

@JsonClass(generateAdapter = true)
data class BackupNoteDto(
    val id: Long,
    val title: String,
    val description: String,
    val clientId: Long?,
    val createdAt: Long,
    val updatedAt: Long
)

@JsonClass(generateAdapter = true)
data class FullBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val clients: List<BackupClientDto>,
    val returns: List<BackupReturnDto>,
    val auditLogs: List<BackupAuditLogDto>,
    val notes: List<BackupNoteDto>
)

class GstRepository(
    private val database: AppDatabase,
    private val cryptoManager: KeystoreCryptoManager
) {
    private val clientDao = database.clientDao()
    private val returnDao = database.gstReturnDao()
    private val auditLogDao = database.returnAuditLogDao()
    private val noteDao = database.noteDao()

    fun observeAllClients(): Flow<List<ClientModel>> {
        return clientDao.observeAllClients().map { list ->
            list.map { it.toDomain() }
        }
    }

    fun observeClientById(clientId: Long): Flow<ClientModel?> {
        return clientDao.observeClientById(clientId).map { it?.toDomain() }
    }

    fun observeDashboardMetrics(
        financialYear: String,
        selectedMonthIndex: Int? // null = all months in FY, or 0..11 for specific month
    ): Flow<DashboardMetrics> {
        return combine(
            clientDao.observeAllClients(),
            returnDao.observeReturnsForYear(financialYear)
        ) { clientEntities, returnEntities ->
            val clients = clientEntities.map { it.toDomain() }
            val activeClients = clients.filter { it.status == ClientStatus.ACTIVE }
            val inactiveCount = clients.size - activeClients.size
            val activeIds = activeClients.map { it.id }.toSet()

            val returnsByKey = returnEntities.associateBy {
                "${it.clientId}_${it.monthIndex}_${it.returnType}"
            }

            val monthsToEvaluate = if (selectedMonthIndex != null) {
                listOf(selectedMonthIndex)
            } else {
                // For current FY, evaluate up to current fiscal month; for past FYs evaluate all 12 months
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

            // Count filed across all clients (including inactive clients' historical filings)
            val filteredReturns = if (selectedMonthIndex != null) {
                returnEntities.filter { it.monthIndex == selectedMonthIndex }
            } else {
                returnEntities.filter { it.monthIndex in monthsToEvaluate }
            }

            for (ret in filteredReturns) {
                if (FilingStatus.fromString(ret.filingStatus) == FilingStatus.FILED) {
                    when (ReturnType.fromString(ret.returnType)) {
                        ReturnType.GSTR_1 -> gstr1Filed++
                        ReturnType.GSTR_3B -> gstr3bFiled++
                    }
                }
            }

            // Count pending for active clients in evaluated months
            for (clientId in activeIds) {
                for (month in monthsToEvaluate) {
                    val r1 = returnsByKey["${clientId}_${month}_${ReturnType.GSTR_1.name}"]
                    val r1Status = r1?.let { FilingStatus.fromString(it.filingStatus) } ?: FilingStatus.PENDING
                    if (r1Status == FilingStatus.PENDING) {
                        gstr1Pending++
                    }

                    val r3b = returnsByKey["${clientId}_${month}_${ReturnType.GSTR_3B.name}"]
                    val r3bStatus = r3b?.let { FilingStatus.fromString(it.filingStatus) } ?: FilingStatus.PENDING
                    if (r3bStatus == FilingStatus.PENDING) {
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
        id: Long = 0L,
        clientName: String,
        tradeName: String,
        status: ClientStatus
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = if (id > 0L) clientDao.getClientById(id) else null

        val entity = ClientEntity(
            id = id,
            clientName = clientName.trim(),
            tradeName = tradeName.trim(),
            gstin = "",
            gstPortalLoginId = "",
            gstPortalPasswordEncrypted = "",
            mobileNumber = "",
            status = status.name,
            ewayBillLoginId = "",
            ewayBillPasswordEncrypted = "",
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        if (existing == null) {
            clientDao.insertClient(entity)
        } else {
            clientDao.updateClient(entity)
            existing.id
        }
    }

    suspend fun updateClientStatus(clientId: Long, status: ClientStatus) = withContext(Dispatchers.IO) {
        // Inactive clients' historical records are NEVER deleted.
        clientDao.updateClientStatus(
            clientId = clientId,
            status = status.name,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteClient(clientId: Long) = withContext(Dispatchers.IO) {
        clientDao.deleteClientById(clientId)
    }

    fun observeReturnsForClientYear(
        clientId: Long,
        financialYear: String
    ): Flow<List<GstReturnRecord>> {
        return returnDao.observeReturnsForClientYear(clientId, financialYear).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun saveGstReturn(
        clientId: Long,
        financialYear: String,
        monthIndex: Int,
        returnType: ReturnType,
        filingStatus: FilingStatus,
        actualFilingDate: String,
        remarks: String,
        authorizedUnlock: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanedDate = actualFilingDate.trim()
        val cleanedRemarks = remarks.trim()
        if (filingStatus == FilingStatus.FILED && cleanedDate.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Actual Filing Date is mandatory when marking a return as Filed.")
            )
        }

        val effectiveDate = if (filingStatus == FilingStatus.FILED) cleanedDate else ""
        val taxPeriod = FinancialYearHelper.taxPeriodLabel(financialYear, monthIndex)
        val now = System.currentTimeMillis()

        try {
            database.withTransaction {
                // Strictly query only this specific returnType so GSTR-1 and GSTR-3B never interfere.
                val existing = returnDao.getSingleReturn(
                    clientId = clientId,
                    financialYear = financialYear,
                    monthIndex = monthIndex,
                    returnType = returnType.name
                )

                if (existing != null && existing.isLocked && !authorizedUnlock) {
                    throw IllegalStateException("This filed return is locked. Unlock with your Security PIN before editing.")
                }

                val willBeLocked = filingStatus == FilingStatus.FILED
                val newEntity = GstReturnEntity(
                    id = existing?.id ?: 0L,
                    clientId = clientId,
                    financialYear = financialYear,
                    monthIndex = monthIndex,
                    returnType = returnType.name,
                    filingStatus = filingStatus.name,
                    actualFilingDate = effectiveDate,
                    taxPeriod = taxPeriod,
                    remarks = cleanedRemarks,
                    isLocked = willBeLocked,
                    updatedAt = now
                )
                returnDao.upsertReturn(newEntity)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun bulkSaveGstReturns(
        clientId: Long,
        financialYear: String,
        monthIndices: List<Int>,
        returnTypes: List<ReturnType>,
        filingStatus: FilingStatus,
        actualFilingDate: String,
        remarks: String,
        overwriteLocked: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        val cleanedMonths = monthIndices.distinct().filter { it in 0..11 }
        val cleanedTypes = returnTypes.distinct()
        if (cleanedMonths.isEmpty() || cleanedTypes.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Select at least one month and one return type.")
            )
        }

        val cleanedDate = actualFilingDate.trim()
        val effectiveDate = if (filingStatus == FilingStatus.FILED) {
            cleanedDate.ifBlank { FinancialYearHelper.formatIsoDate(System.currentTimeMillis()) }
        } else {
            ""
        }
        val cleanedRemarks = remarks.trim()
        val now = System.currentTimeMillis()

        try {
            var updatedCount = 0
            database.withTransaction {
                for (monthIndex in cleanedMonths) {
                    val taxPeriod = FinancialYearHelper.taxPeriodLabel(financialYear, monthIndex)
                    for (returnType in cleanedTypes) {
                        val existing = returnDao.getSingleReturn(
                            clientId = clientId,
                            financialYear = financialYear,
                            monthIndex = monthIndex,
                            returnType = returnType.name
                        )
                        if (existing != null && existing.isLocked && !overwriteLocked) {
                            continue
                        }

                        val willBeLocked = filingStatus == FilingStatus.FILED
                        val resolvedRemarks = if (cleanedRemarks.isNotBlank()) {
                            cleanedRemarks
                        } else {
                            existing?.remarks ?: ""
                        }

                        val newEntity = GstReturnEntity(
                            id = existing?.id ?: 0L,
                            clientId = clientId,
                            financialYear = financialYear,
                            monthIndex = monthIndex,
                            returnType = returnType.name,
                            filingStatus = filingStatus.name,
                            actualFilingDate = effectiveDate,
                            taxPeriod = taxPeriod,
                            remarks = resolvedRemarks,
                            isLocked = willBeLocked,
                            updatedAt = now
                        )
                        returnDao.upsertReturn(newEntity)
                        updatedCount++
                    }
                }
            }
            Result.success(updatedCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeAllNotesWithClient(): Flow<List<NoteModel>> {
        return combine(
            noteDao.observeAllNotes(),
            clientDao.observeAllClients()
        ) { notes, clients ->
            val clientNamesById = clients.associate { it.id to it.clientName }
            notes.map { note ->
                NoteModel(
                    id = note.id,
                    title = note.title,
                    description = note.description,
                    clientId = note.clientId,
                    linkedClientName = note.clientId?.let { clientNamesById[it] },
                    createdAt = note.createdAt,
                    updatedAt = note.updatedAt
                )
            }
        }
    }

    fun observeNotesForClient(clientId: Long): Flow<List<NoteModel>> {
        return combine(
            noteDao.observeNotesForClient(clientId),
            clientDao.observeClientById(clientId)
        ) { notes, client ->
            notes.map { note ->
                NoteModel(
                    id = note.id,
                    title = note.title,
                    description = note.description,
                    clientId = note.clientId,
                    linkedClientName = client?.clientName,
                    createdAt = note.createdAt,
                    updatedAt = note.updatedAt
                )
            }
        }
    }

    suspend fun saveNote(
        id: Long = 0L,
        title: String,
        description: String,
        clientId: Long?
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existingNotes = if (id > 0L) noteDao.getAllNotesOnce().firstOrNull { it.id == id } else null
        val entity = NoteEntity(
            id = id,
            title = title.trim(),
            description = description.trim(),
            clientId = clientId,
            createdAt = existingNotes?.createdAt ?: now,
            updatedAt = now
        )
        if (existingNotes == null) {
            noteDao.insertNote(entity)
        } else {
            noteDao.updateNote(entity)
            existingNotes.id
        }
    }

    suspend fun deleteNote(noteId: Long) = withContext(Dispatchers.IO) {
        noteDao.deleteNoteById(noteId)
    }

    /**
     * Generates rows for Excel/CSV export.
     * STRICT SECURITY: Never includes GST Portal Password or E-Way Bill Portal Password.
     */
    suspend fun getExportRows(financialYearFilter: String? = null): List<ExportRow> = withContext(Dispatchers.IO) {
        val clients = clientDao.getAllClientsOnce()
        val allReturns = returnDao.getAllReturnsOnce()
            .let { list ->
                if (financialYearFilter != null) list.filter { it.financialYear == financialYearFilter } else list
            }
        val returnsByClient = allReturns.groupBy { it.clientId }
        val defaultFy = financialYearFilter ?: FinancialYearHelper.currentFinancialYear()

        val rows = mutableListOf<ExportRow>()
        for (client in clients) {
            val clientReturns = returnsByClient[client.id].orEmpty()
            val statusLabel = ClientStatus.fromString(client.status).label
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
                            clientStatus = statusLabel,
                            financialYear = ret.financialYear,
                            month = FinancialYearHelper.monthName(ret.monthIndex),
                            returnType = ReturnType.fromString(ret.returnType).displayName,
                            filingStatus = FilingStatus.fromString(ret.filingStatus).label,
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
        val clients = clientDao.getAllClientsOnce().associate { it.id to it.clientName }
        noteDao.getAllNotesOnce().map { note ->
            NoteModel(
                id = note.id,
                title = note.title,
                description = note.description,
                clientId = note.clientId,
                linkedClientName = note.clientId?.let { clients[it] },
                createdAt = note.createdAt,
                updatedAt = note.updatedAt
            )
        }
    }

    suspend fun buildFullBackupPayload(): FullBackupPayload = withContext(Dispatchers.IO) {
        val clients = clientDao.getAllClientsOnce().map { entity ->
            BackupClientDto(
                id = entity.id,
                clientName = entity.clientName,
                tradeName = entity.tradeName,
                gstin = entity.gstin,
                gstPortalLoginId = entity.gstPortalLoginId,
                gstPortalPassword = cryptoManager.decrypt(entity.gstPortalPasswordEncrypted),
                mobileNumber = entity.mobileNumber,
                status = entity.status,
                ewayBillLoginId = entity.ewayBillLoginId,
                ewayBillPassword = cryptoManager.decrypt(entity.ewayBillPasswordEncrypted),
                createdAt = entity.createdAt,
                updatedAt = entity.updatedAt
            )
        }
        val returns = returnDao.getAllReturnsOnce().map {
            BackupReturnDto(
                id = it.id,
                clientId = it.clientId,
                financialYear = it.financialYear,
                monthIndex = it.monthIndex,
                returnType = it.returnType,
                filingStatus = it.filingStatus,
                actualFilingDate = it.actualFilingDate,
                taxPeriod = it.taxPeriod,
                remarks = it.remarks,
                isLocked = it.isLocked,
                updatedAt = it.updatedAt
            )
        }
        val logs = auditLogDao.getAllAuditLogsOnce().map {
            BackupAuditLogDto(
                id = it.id,
                clientId = it.clientId,
                financialYear = it.financialYear,
                monthIndex = it.monthIndex,
                returnType = it.returnType,
                action = it.action,
                previousStatus = it.previousStatus,
                newStatus = it.newStatus,
                previousFilingDate = it.previousFilingDate,
                newFilingDate = it.newFilingDate,
                previousRemarks = it.previousRemarks,
                newRemarks = it.newRemarks,
                timestamp = it.timestamp
            )
        }
        val notes = noteDao.getAllNotesOnce().map {
            BackupNoteDto(
                id = it.id,
                title = it.title,
                description = it.description,
                clientId = it.clientId,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        }
        FullBackupPayload(
            clients = clients,
            returns = returns,
            auditLogs = logs,
            notes = notes
        )
    }

    suspend fun restoreFromBackupPayload(payload: FullBackupPayload) = withContext(Dispatchers.IO) {
        database.withTransaction {
            noteDao.deleteAllNotes()
            auditLogDao.deleteAllAuditLogs()
            returnDao.deleteAllReturns()
            clientDao.deleteAllClients()

            val clientEntities = payload.clients.map { dto ->
                ClientEntity(
                    id = dto.id,
                    clientName = dto.clientName,
                    tradeName = dto.tradeName,
                    gstin = dto.gstin,
                    gstPortalLoginId = dto.gstPortalLoginId,
                    gstPortalPasswordEncrypted = cryptoManager.encrypt(dto.gstPortalPassword),
                    mobileNumber = dto.mobileNumber,
                    status = dto.status,
                    ewayBillLoginId = dto.ewayBillLoginId,
                    ewayBillPasswordEncrypted = cryptoManager.encrypt(dto.ewayBillPassword),
                    createdAt = dto.createdAt,
                    updatedAt = dto.updatedAt
                )
            }
            clientDao.insertClients(clientEntities)

            val validClientIds = clientEntities.map { it.id }.toSet()

            val returnEntities = payload.returns
                .filter { it.clientId in validClientIds }
                .map { dto ->
                    GstReturnEntity(
                        id = dto.id,
                        clientId = dto.clientId,
                        financialYear = dto.financialYear,
                        monthIndex = dto.monthIndex,
                        returnType = dto.returnType,
                        filingStatus = dto.filingStatus,
                        actualFilingDate = dto.actualFilingDate,
                        taxPeriod = dto.taxPeriod,
                        remarks = dto.remarks,
                        isLocked = dto.isLocked,
                        updatedAt = dto.updatedAt
                    )
                }
            returnDao.insertReturns(returnEntities)

            val logEntities = payload.auditLogs
                .filter { it.clientId in validClientIds }
                .map { dto ->
                    ReturnAuditLogEntity(
                        id = dto.id,
                        clientId = dto.clientId,
                        financialYear = dto.financialYear,
                        monthIndex = dto.monthIndex,
                        returnType = dto.returnType,
                        action = dto.action,
                        previousStatus = dto.previousStatus,
                        newStatus = dto.newStatus,
                        previousFilingDate = dto.previousFilingDate,
                        newFilingDate = dto.newFilingDate,
                        previousRemarks = dto.previousRemarks,
                        newRemarks = dto.newRemarks,
                        timestamp = dto.timestamp
                    )
                }
            auditLogDao.insertAuditLogs(logEntities)

            val noteEntities = payload.notes.map { dto ->
                NoteEntity(
                    id = dto.id,
                    title = dto.title,
                    description = dto.description,
                    clientId = dto.clientId?.takeIf { it in validClientIds },
                    createdAt = dto.createdAt,
                    updatedAt = dto.updatedAt
                )
            }
            noteDao.insertNotes(noteEntities)
        }
    }

    private fun ClientEntity.toDomain(): ClientModel = ClientModel(
        id = id,
        clientName = clientName,
        tradeName = tradeName,
        status = ClientStatus.fromString(status),
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun GstReturnEntity.toDomain(): GstReturnRecord = GstReturnRecord(
        id = id,
        clientId = clientId,
        financialYear = financialYear,
        monthIndex = monthIndex,
        returnType = ReturnType.fromString(returnType),
        filingStatus = FilingStatus.fromString(filingStatus),
        actualFilingDate = actualFilingDate,
        taxPeriod = taxPeriod,
        remarks = remarks,
        isLocked = isLocked,
        updatedAt = updatedAt
    )
}
