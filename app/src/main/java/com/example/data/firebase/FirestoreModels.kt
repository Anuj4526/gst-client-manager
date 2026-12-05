package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val email: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreClient(
    @DocumentId val id: String = "",
    val clientName: String = "",
    val tradeName: String = "",
    val status: String = "ACTIVE",
    val gstUsername: String = "",
    val gstPassword: String = "",
    val ewayBillId: String = "",
    val ewayBillPassword: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreGstReturn(
    @DocumentId val id: String = "",
    val clientId: String = "",
    val financialYear: String = "",
    val monthIndex: Int = 0,
    val returnType: String = "GSTR_1",
    val filingStatus: String = "PENDING",
    val actualFilingDate: String = "",
    val taxPeriod: String = "",
    val remarks: String = "",
    val locked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreNote(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val clientId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
