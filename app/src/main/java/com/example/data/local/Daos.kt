package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClientDao {
    @Query("SELECT * FROM clients ORDER BY updatedAt DESC, clientName ASC")
    fun observeAllClients(): Flow<List<ClientEntity>>

    @Query("SELECT * FROM clients WHERE id = :clientId LIMIT 1")
    fun observeClientById(clientId: Long): Flow<ClientEntity?>

    @Query("SELECT * FROM clients WHERE id = :clientId LIMIT 1")
    suspend fun getClientById(clientId: Long): ClientEntity?

    @Query("SELECT * FROM clients ORDER BY clientName ASC")
    suspend fun getAllClientsOnce(): List<ClientEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClient(client: ClientEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClients(clients: List<ClientEntity>)

    @Update
    suspend fun updateClient(client: ClientEntity)

    @Query("UPDATE clients SET status = :status, updatedAt = :updatedAt WHERE id = :clientId")
    suspend fun updateClientStatus(clientId: Long, status: String, updatedAt: Long)

    @Query(
        "UPDATE clients SET ewayBillLoginId = :loginId, ewayBillPasswordEncrypted = :encryptedPassword, updatedAt = :updatedAt WHERE id = :clientId"
    )
    suspend fun updateEwayBillCredentials(
        clientId: Long,
        loginId: String,
        encryptedPassword: String,
        updatedAt: Long
    )

    @Query("DELETE FROM clients WHERE id = :clientId")
    suspend fun deleteClientById(clientId: Long)

    @Query("DELETE FROM clients")
    suspend fun deleteAllClients()
}

@Dao
interface GstReturnDao {
    @Query(
        "SELECT * FROM gst_returns WHERE clientId = :clientId AND financialYear = :financialYear ORDER BY monthIndex ASC, returnType ASC"
    )
    fun observeReturnsForClientYear(
        clientId: Long,
        financialYear: String
    ): Flow<List<GstReturnEntity>>

    @Query("SELECT * FROM gst_returns WHERE financialYear = :financialYear")
    fun observeReturnsForYear(financialYear: String): Flow<List<GstReturnEntity>>

    @Query("SELECT * FROM gst_returns ORDER BY clientId ASC, financialYear DESC, monthIndex ASC, returnType ASC")
    suspend fun getAllReturnsOnce(): List<GstReturnEntity>

    @Query(
        "SELECT * FROM gst_returns WHERE clientId = :clientId AND financialYear = :financialYear AND monthIndex = :monthIndex AND returnType = :returnType LIMIT 1"
    )
    suspend fun getSingleReturn(
        clientId: Long,
        financialYear: String,
        monthIndex: Int,
        returnType: String
    ): GstReturnEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReturn(record: GstReturnEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReturns(records: List<GstReturnEntity>)

    @Query("DELETE FROM gst_returns")
    suspend fun deleteAllReturns()
}

@Dao
interface ReturnAuditLogDao {
    @Query("SELECT * FROM return_audit_logs WHERE clientId = :clientId ORDER BY timestamp DESC")
    fun observeAuditLogsForClient(clientId: Long): Flow<List<ReturnAuditLogEntity>>

    @Query("SELECT * FROM return_audit_logs ORDER BY timestamp DESC")
    suspend fun getAllAuditLogsOnce(): List<ReturnAuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: ReturnAuditLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLogs(logs: List<ReturnAuditLogEntity>)

    @Query("DELETE FROM return_audit_logs")
    suspend fun deleteAllAuditLogs()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE clientId = :clientId ORDER BY updatedAt DESC")
    fun observeNotesForClient(clientId: Long): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    suspend fun getAllNotesOnce(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(notes: List<NoteEntity>)

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: Long)

    @Query("DELETE FROM notes")
    suspend fun deleteAllNotes()
}
