package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.preferences.AppPreferencesDataStore
import com.example.data.preferences.AppSecurityPreferences
import com.example.data.repository.GstRepository
import com.example.domain.model.ClientModel
import com.example.domain.model.ClientStatus
import com.example.domain.model.FilingStatus
import com.example.domain.model.FinancialYearHelper
import com.example.domain.model.GstReturnRecord
import com.example.domain.model.NoteModel
import com.example.domain.model.ReturnType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ClientProfileViewModel(
    private val clientId: String,
    private val repository: GstRepository,
    private val preferences: AppPreferencesDataStore
) : ViewModel() {

    private val _selectedFinancialYear = MutableStateFlow(FinancialYearHelper.currentFinancialYear())
    val selectedFinancialYear: StateFlow<String> = _selectedFinancialYear.asStateFlow()

    private val _syncErrorMessage = MutableStateFlow<String?>(null)
    val syncErrorMessage: StateFlow<String?> = _syncErrorMessage.asStateFlow()

    val client: StateFlow<ClientModel?> = repository.observeClientById(clientId)
        .catch { e ->
            handleFlowException("observeClientById", e)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val returnsForYear: StateFlow<List<GstReturnRecord>> = _selectedFinancialYear
        .flatMapLatest { fy -> repository.observeReturnsForClientYear(clientId, fy) }
        .catch { e ->
            handleFlowException("observeReturnsForClientYear", e)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val clientNotes: StateFlow<List<NoteModel>> = repository.observeNotesForClient(clientId)
        .catch { e ->
            handleFlowException("observeNotesForClient", e)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val securityPrefs: StateFlow<AppSecurityPreferences> = preferences.securityPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSecurityPreferences())

    fun clearSyncError() {
        _syncErrorMessage.value = null
    }

    fun selectFinancialYear(fy: String) {
        _selectedFinancialYear.value = fy
    }

    fun updateClientDetails(
        clientName: String,
        tradeName: String,
        status: ClientStatus,
        gstUsername: String = client.value?.gstUsername ?: "",
        gstPassword: String = client.value?.gstPassword ?: "",
        ewayBillId: String = client.value?.ewayBillId ?: "",
        ewayBillPassword: String = client.value?.ewayBillPassword ?: "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveClient(
                id = clientId,
                clientName = clientName,
                tradeName = tradeName,
                status = status,
                gstUsername = gstUsername,
                gstPassword = gstPassword,
                ewayBillId = ewayBillId,
                ewayBillPassword = ewayBillPassword
            ).onSuccess {
                onDone()
            }.onFailure { err ->
                _syncErrorMessage.value = err.message ?: "Failed to update client."
            }
        }
    }

    fun updatePortalCredentials(
        gstUsername: String,
        gstPassword: String,
        ewayBillId: String,
        ewayBillPassword: String,
        onDone: () -> Unit = {}
    ) {
        val current = client.value ?: return
        updateClientDetails(
            clientName = current.clientName,
            tradeName = current.tradeName,
            status = current.status,
            gstUsername = gstUsername,
            gstPassword = gstPassword,
            ewayBillId = ewayBillId,
            ewayBillPassword = ewayBillPassword,
            onDone = onDone
        )
    }

    fun saveClientNote(
        id: String = "",
        title: String,
        description: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveNote(
                id = id,
                title = title,
                description = description,
                clientId = clientId
            ).onSuccess {
                onDone()
            }.onFailure { err ->
                _syncErrorMessage.value = err.message ?: "Failed to save note."
            }
        }
    }

    fun deleteClientNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId).onFailure { err ->
                _syncErrorMessage.value = err.message ?: "Failed to delete note."
            }
        }
    }

    fun toggleStatus(current: ClientStatus) {
        viewModelScope.launch {
            val next = if (current == ClientStatus.ACTIVE) ClientStatus.INACTIVE else ClientStatus.ACTIVE
            repository.updateClientStatus(clientId, next).onFailure { err ->
                _syncErrorMessage.value = err.message ?: "Failed to update client status."
            }
        }
    }

    fun deleteClient(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteClient(clientId).onSuccess {
                onDeleted()
            }.onFailure { err ->
                _syncErrorMessage.value = err.message ?: "Failed to delete client."
            }
        }
    }

    fun saveGstReturn(
        monthIndex: Int,
        returnType: ReturnType,
        filingStatus: FilingStatus,
        actualFilingDate: String,
        remarks: String,
        authorizedUnlock: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.saveGstReturn(
                clientId = clientId,
                financialYear = _selectedFinancialYear.value,
                monthIndex = monthIndex,
                returnType = returnType,
                filingStatus = filingStatus,
                actualFilingDate = actualFilingDate,
                remarks = remarks,
                authorizedUnlock = authorizedUnlock
            )
            onResult(result)
        }
    }

    fun quickMarkReturnFiled(
        monthIndex: Int,
        returnType: ReturnType,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val todayIso = FinancialYearHelper.formatIsoDate(System.currentTimeMillis())
            val result = repository.saveGstReturn(
                clientId = clientId,
                financialYear = _selectedFinancialYear.value,
                monthIndex = monthIndex,
                returnType = returnType,
                filingStatus = FilingStatus.FILED,
                actualFilingDate = todayIso,
                remarks = "",
                authorizedUnlock = false
            )
            onResult(result)
        }
    }

    fun bulkSaveGstReturns(
        monthIndices: List<Int>,
        returnTypes: List<ReturnType>,
        filingStatus: FilingStatus,
        actualFilingDate: String,
        remarks: String,
        overwriteLocked: Boolean,
        onResult: (Result<Int>) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.bulkSaveGstReturns(
                clientId = clientId,
                financialYear = _selectedFinancialYear.value,
                monthIndices = monthIndices,
                returnTypes = returnTypes,
                filingStatus = filingStatus,
                actualFilingDate = actualFilingDate,
                remarks = remarks,
                overwriteLocked = overwriteLocked
            )
            onResult(result)
        }
    }

    fun verifyPin(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(preferences.verifySecurityPin(pin))
        }
    }

    fun setupPin(pin: String, onDone: () -> Unit) {
        viewModelScope.launch {
            preferences.setSecurityPin(pin)
            onDone()
        }
    }

    private fun handleFlowException(source: String, e: Throwable) {
        val rootCause = if (e is CancellationException) e.cause else e
        if (rootCause is FirebaseFirestoreException) {
            Log.e("ClientProfileViewModel", "Sync stream error in $source: ${rootCause.code}", rootCause)
            _syncErrorMessage.value = when (rootCause.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Session expired. Please sign in again."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Offline mode active. Changes will sync automatically when connected."
                else -> "Unable to sync right now. Please try again shortly."
            }
        } else if (e is CancellationException) {
            throw e
        } else {
            Log.e("ClientProfileViewModel", "Unexpected stream error in $source", e)
            _syncErrorMessage.value = "Failed to load client details."
        }
    }

    class Factory(
        private val clientId: String,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ClientProfileViewModel(
                clientId = clientId,
                repository = container.repository,
                preferences = container.preferences
            ) as T
        }
    }
}
