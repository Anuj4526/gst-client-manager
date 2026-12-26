package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ClientDao {
    @Query("SELECT * FROM clients ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ClientEntity>>

    @Query("SELECT * FROM clients WHERE id = :id")
    fun observeById(id: String): Flow<ClientEntity?>

    @Query("SELECT * FROM clients WHERE id = :id")
    suspend fun getByIdOnce(id: String): ClientEntity?

    @Query("SELECT * FROM clients ORDER BY clientName COLLATE NOCASE ASC")
    suspend fun getAllOnce(): List<ClientEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ClientEntity)

    @Query("DELETE FROM clients WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM clients")
    suspend fun deleteAll()
}

@Dao
interface GstReturnDao {
    @Query("SELECT * FROM gst_returns WHERE clientId = :clientId AND financialYear = :financialYear")
    fun observeForClientYear(clientId: String, financialYear: String): Flow<List<GstReturnEntity>>

    @Query("SELECT * FROM gst_returns WHERE financialYear = :financialYear")
    fun observeForYear(financialYear: String): Flow<List<GstReturnEntity>>

    @Query("SELECT * FROM gst_returns WHERE id = :id")
    suspend fun getByIdOnce(id: String): GstReturnEntity?

    @Query("SELECT * FROM gst_returns WHERE clientId = :clientId AND financialYear = :financialYear")
    suspend fun getForClientYearOnce(clientId: String, financialYear: String): List<GstReturnEntity>

    @Query("SELECT * FROM gst_returns WHERE financialYear = :financialYear")
    suspend fun getForYearOnce(financialYear: String): List<GstReturnEntity>

    @Query("SELECT * FROM gst_returns")
    suspend fun getAllOnce(): List<GstReturnEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GstReturnEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<GstReturnEntity>)

    @Query("DELETE FROM gst_returns WHERE clientId = :clientId")
    suspend fun deleteForClient(clientId: String)

    @Query("DELETE FROM gst_returns")
    suspend fun deleteAll()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE clientId = :clientId ORDER BY updatedAt DESC")
    fun observeForClient(clientId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getByIdOnce(id: String): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NoteEntity)

    @Query("UPDATE notes SET clientId = NULL, updatedAt = :updatedAt WHERE clientId = :clientId")
    suspend fun detachClient(clientId: String, updatedAt: Long)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}
