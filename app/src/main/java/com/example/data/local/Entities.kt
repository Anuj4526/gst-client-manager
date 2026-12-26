package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * All data lives only in this on-device Room database (see [AppDatabase]). Nothing here is ever
 * sent to a server: there is no account and no cloud sync in this app.
 */
@Entity(tableName = "clients")
data class ClientEntity(
    @PrimaryKey val id: String,
    val clientName: String,
    val tradeName: String,
    val status: String,
    val mobileNumber: String,
    val filingFrequency: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "gst_returns")
data class GstReturnEntity(
    @PrimaryKey val id: String,
    val clientId: String,
    val financialYear: String,
    val monthIndex: Int,
    val returnType: String,
    val filingStatus: String,
    val actualFilingDate: String,
    val taxPeriod: String,
    val remarks: String,
    val isLocked: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val clientId: String?,
    val createdAt: Long,
    val updatedAt: Long
)
