package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.preferences.AppLockType
import com.example.data.preferences.AppPreferencesDataStore
import com.example.data.preferences.AppSecurityPreferences
import com.example.data.repository.GstRepository
import com.example.domain.model.ClientModel
import com.example.domain.model.ClientStatus
import com.example.domain.model.DashboardMetrics
import com.example.domain.model.FinancialYearHelper
import com.example.domain.model.NoteModel
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ClientFilterMode(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    INACTIVE("Inactive")
}

enum class NoteFilterMode(val label: String) {
    ALL("All Notes"),
    GENERAL("General"),
    CLIENT_LINKED("Client Linked")
}

object ClientSearchHelper {
    fun filterAndRank(clients: List<ClientModel>, rawQuery: String): List<ClientModel> {
        val normalized = rawQuery.trim().lowercase()
        if (normalized.isEmpty()) return clients
        val tokens = normalized.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return clients
            .filter { client ->
                val searchable = "${client.clientName} ${client.tradeName} ${client.gstUsername}".lowercase()
                tokens.all { token -> searchable.contains(token) }
            }
            .sortedWith(
                compareBy<ClientModel>(
                    {
                        val name = it.clientName.lowercase()
                        val trade = it.tradeName.lowercase()
                        when {
                            name == normalized -> 0
                            name.startsWith(normalized) -> 1
                            trade.startsWith(normalized) -> 2
                            name.contains(normalized) -> 3
                            trade.contains(normalized) -> 4
                            else -> 5
                        }
                    },
                    { it.clientName.lowercase() }
                )
            )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: GstRepository,
    private val preferences: AppPreferencesDataStore
) : ViewModel() {

    private val _selectedDashboardFy = MutableStateFlow(FinancialYearHelper.currentFinancialYear())
    val selectedDashboardFy: StateFlow<String> = _selectedDashboardFy.asStateFlow()

    private val _selectedDashboardMonthIndex = MutableStateFlow<Int?>(FinancialYearHelper.currentFiscalMonthIndex())
    val selectedDashboardMonthIndex: StateFlow<Int?> = _selectedDashboardMonthIndex.asStateFlow()

    private val _clientSearchQuery = MutableStateFlow("")
    val clientSearchQuery: StateFlow<String> = _clientSearchQuery.asStateFlow()

    private val _clientFilterMode = MutableStateFlow(ClientFilterMode.ALL)
    val clientFilterMode: StateFlow<ClientFilterMode> = _clientFilterMode.asStateFlow()

    private val _noteSearchQuery = MutableStateFlow("")
    val noteSearchQuery: StateFlow<String> = _noteSearchQuery.asStateFlow()

    private val _noteFilterMode = MutableStateFlow(NoteFilterMode.ALL)
    val noteFilterMode: StateFlow<NoteFilterMode> = _noteFilterMode.asStateFlow()

    private val _isAppUnlocked = MutableStateFlow(false)
    val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

    private val _syncErrorMessage = MutableStateFlow<String?>(null)
    val syncErrorMessage: StateFlow<String?> = _syncErrorMessage.asStateFlow()

    val securityPrefs: StateFlow<AppSecurityPreferences> = preferences.securityPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSecurityPreferences())

    val allClients: StateFlow<List<ClientModel>> = repository.observeAllClients()
        .catch { e ->
            handleFlowException("observeAllClients", e)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        _selectedDashboardFy,
        _selectedDashboardMonthIndex
    ) { fy, monthIdx -> fy to monthIdx }
        .flatMapLatest { (fy, monthIdx) ->
            repository.observeDashboardMetrics(fy, monthIdx)
        }
        .catch { e ->
            handleFlowException("observeDashboardMetrics", e)
            emit(DashboardMetrics())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardMetrics())

    val filteredClients: StateFlow<List<ClientModel>> = combine(
        allClients,
        _clientSearchQuery,
        _clientFilterMode
    ) { clients, query, filter ->
        val statusFiltered = clients.filter { client ->
            when (filter) {
                ClientFilterMode.ALL -> true
                ClientFilterMode.ACTIVE -> client.status == ClientStatus.ACTIVE
                ClientFilterMode.INACTIVE -> client.status == ClientStatus.INACTIVE
            }
        }
        ClientSearchHelper.filterAndRank(statusFiltered, query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allNotes: StateFlow<List<NoteModel>> = repository.observeAllNotesWithClient()
        .catch { e ->
            handleFlowException("observeAllNotes", e)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredNotes: StateFlow<List<NoteModel>> = combine(
        allNotes,
        _noteSearchQuery,
        _noteFilterMode
    ) { notes, query, filter ->
        val q = query.trim().lowercase()
        val tokens = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
        notes.filter { note ->
            val matchesFilter = when (filter) {
                NoteFilterMode.ALL -> true
                NoteFilterMode.GENERAL -> note.clientId == null
                NoteFilterMode.CLIENT_LINKED -> note.clientId != null
            }
            val searchable = "${note.title} ${note.description} ${note.linkedClientName.orEmpty()}".lowercase()
            val matchesQuery = tokens.isEmpty() || tokens.all { searchable.contains(it) }
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun clearSyncError() {
        _syncErrorMessage.value = null
    }

    fun syncUserProfile(user: FirebaseUser) {
        viewModelScope.launch {
            repository.ensureUserProfile(user).onFailure { err ->
                _syncErrorMessage.value = "Could not update your account profile. Please check your connection."
                Log.e("MainViewModel", "syncUserProfile failed", err)
            }
        }
    }

    fun selectDashboardFinancialYear(fy: String) {
        _selectedDashboardFy.value = fy
        viewModelScope.launch { preferences.setSelectedFinancialYear(fy) }
    }

    fun selectDashboardMonth(monthIndex: Int?) {
        _selectedDashboardMonthIndex.value = monthIndex
    }

    fun updateClientSearch(query: String) {
        _clientSearchQuery.value = query
    }

    fun updateClientFilter(mode: ClientFilterMode) {
        _clientFilterMode.value = mode
    }

    fun updateNoteSearch(query: String) {
        _noteSearchQuery.value = query
    }

    fun updateNoteFilter(mode: NoteFilterMode) {
        _noteFilterMode.value = mode
    }

    fun saveClient(
        id: String = "",
        clientName: String,
        tradeName: String,
        status: ClientStatus,
        gstUsername: String = "",
        gstPassword: String = "",
        ewayBillId: String = "",
        ewayBillPassword: String = "",
        onSaved: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveClient(
                id = id,
                clientName = clientName,
                tradeName = tradeName,
                status = status,
                gstUsername = gstUsername,
                gstPassword = gstPassword,
                ewayBillId = ewayBillId,
                ewayBillPassword = ewayBillPassword
            ).onSuccess { savedId ->
                onSaved(savedId)
            }.onFailure { err ->
                _syncErrorMessage.value = err.message ?: "Failed to save client."
            }
        }
    }

    fun toggleClientStatus(client: ClientModel) {
        viewModelScope.launch {
            val next = if (client.status == ClientStatus.ACTIVE) ClientStatus.INACTIVE else ClientStatus.ACTIVE
            repository.updateClientStatus(client.id, next).onFailure { err ->
                _syncErrorMessage.value = err.message ?: "Failed to update client status."
            }
        }
    }

    fun deleteClient(clientId: String) {
        viewModelScope.launch {
            repository.deleteClient(clientId).onFailure { err ->
                _syncErrorMessage.value = err.message ?: "Failed to delete client."
            }
        }
    }

    fun saveNote(
        id: String = "",
        title: String,
        description: String,
        clientId: String?,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveNote(
                id = id,
                title = title,
                description = description,
                clientId = clientId
            ).onSuccess {
                onSaved()
            }.onFailure { err ->
                _syncErrorMessage.value = err.message ?: "Failed to save note."
            }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId).onFailure { err ->
                _syncErrorMessage.value = err.message ?: "Failed to delete note."
            }
        }
    }

    fun markAppUnlocked() {
        _isAppUnlocked.value = true
    }

    fun setAppLockType(type: AppLockType, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            preferences.setAppLockType(type)
            _isAppUnlocked.value = true
            onDone()
        }
    }

    fun setSecurityPin(pin: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            preferences.setSecurityPin(pin)
            onDone()
        }
    }

    fun verifySecurityPin(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val valid = preferences.verifySecurityPin(pin)
            if (valid) {
                _isAppUnlocked.value = true
            }
            onResult(valid)
        }
    }

    fun clearSecurityPin(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            preferences.clearSecurityPin()
            onDone()
        }
    }

    fun setSecurityPattern(pattern: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            preferences.setSecurityPattern(pattern)
            onDone()
        }
    }

    fun verifySecurityPattern(pattern: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val valid = preferences.verifySecurityPattern(pattern)
            if (valid) {
                _isAppUnlocked.value = true
            }
            onResult(valid)
        }
    }

    fun clearSecurityPattern(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            preferences.clearSecurityPattern()
            onDone()
        }
    }

    fun setRequirePinOnLaunch(enabled: Boolean) {
        viewModelScope.launch { preferences.setRequirePinOnLaunch(enabled) }
    }

    fun setRequirePinForReturnUnlock(enabled: Boolean) {
        viewModelScope.launch { preferences.setRequirePinForReturnUnlock(enabled) }
    }

    fun setRequirePinForPasswordView(enabled: Boolean) {
        viewModelScope.launch { preferences.setRequirePinForPasswordView(enabled) }
    }

    private fun handleFlowException(source: String, e: Throwable) {
        val rootCause = if (e is CancellationException) e.cause else e
        if (rootCause is FirebaseFirestoreException) {
            Log.e("MainViewModel", "Sync stream error in $source: ${rootCause.code}", rootCause)
            _syncErrorMessage.value = when (rootCause.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Session expired. Please sign in again with your Google account."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Connection unavailable. Changes will sync automatically when online."
                else -> "Unable to sync right now. Please check your internet connection."
            }
        } else if (e is CancellationException) {
            throw e
        } else {
            Log.e("MainViewModel", "Unexpected stream error in $source", e)
            _syncErrorMessage.value = "Unable to load records right now."
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container.repository, container.preferences) as T
        }
    }
}
