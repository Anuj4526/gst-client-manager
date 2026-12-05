package com.example.ui.viewmodel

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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ClientProfileViewModel(
    private val clientId: Long,
    private val repository: GstRepository,
    private val preferences: AppPreferencesDataStore
) : ViewModel() {

    private val _selectedFinancialYear = MutableStateFlow(FinancialYearHelper.currentFinancialYear())
    val selectedFinancialYear: StateFlow<String> = _selectedFinancialYear.asStateFlow()

    val client: StateFlow<ClientModel?> = repository.observeClientById(clientId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val returnsForYear: StateFlow<List<GstReturnRecord>> = _selectedFinancialYear
        .flatMapLatest { fy -> repository.observeReturnsForClientYear(clientId, fy) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val clientNotes: StateFlow<List<NoteModel>> = repository.observeNotesForClient(clientId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val securityPrefs: StateFlow<AppSecurityPreferences> = preferences.securityPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSecurityPreferences())

    fun selectFinancialYear(fy: String) {
        _selectedFinancialYear.value = fy
    }

    fun updateClientDetails(
        clientName: String,
        tradeName: String,
        status: ClientStatus,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveClient(
                id = clientId,
                clientName = clientName,
                tradeName = tradeName,
                status = status
            )
            onDone()
        }
    }

    fun saveClientNote(
        id: Long = 0L,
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
            )
            onDone()
        }
    }

    fun deleteClientNote(noteId: Long) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
        }
    }

    fun toggleStatus(current: ClientStatus) {
        viewModelScope.launch {
            val next = if (current == ClientStatus.ACTIVE) ClientStatus.INACTIVE else ClientStatus.ACTIVE
            repository.updateClientStatus(clientId, next)
        }
    }

    fun deleteClient(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteClient(clientId)
            onDeleted()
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

    class Factory(
        private val clientId: Long,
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
