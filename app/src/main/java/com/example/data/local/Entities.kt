package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "clients",
    indices = [
        Index(value = ["clientName"]),
        Index(value = ["gstin"]),
        Index(value = ["status"])
    ]
)
data class ClientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val clientName: String,
    val tradeName: String,
    val gstin: String,
    val gstPortalLoginId: String,
    val gstPortalPasswordEncrypted: String,
    val mobileNumber: String,
    val status: String,
    val ewayBillLoginId: String = "",
    val ewayBillPasswordEncrypted: String = "",
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "gst_returns",
    foreignKeys = [
        ForeignKey(
            entity = ClientEntity::class,
            parentColumns = ["id"],
            childColumns = ["clientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(
            value = ["clientId", "financialYear", "monthIndex", "returnType"],
            unique = true
        ),
        Index(value = ["clientId"]),
        Index(value = ["financialYear", "monthIndex"])
    ]
)
data class GstReturnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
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

@Entity(
    tableName = "return_audit_logs",
    foreignKeys = [
        ForeignKey(
            entity = ClientEntity::class,
            parentColumns = ["id"],
            childColumns = ["clientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["clientId"]),
        Index(value = ["timestamp"])
    ]
)
data class ReturnAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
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

@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(
            entity = ClientEntity::class,
            parentColumns = ["id"],
            childColumns = ["clientId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["clientId"]),
        Index(value = ["updatedAt"])
    ]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String,
    val clientId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)
