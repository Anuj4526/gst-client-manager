package com.example.ui.viewmodel

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.backup.BackupExportGenerator
import com.example.data.backup.BackupFormat
import com.example.data.preferences.AppPreferencesDataStore
import com.example.data.preferences.BackupPreferences
import com.example.data.repository.GstRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BackupUiState(
    val isBusy: Boolean = false,
    val progressLabel: String? = null,
    val successMessage: String? = null,
    val errorMessage: String? = null
)

class BackupViewModel(
    private val repository: GstRepository,
    private val preferences: AppPreferencesDataStore,
    private val exportGenerator: BackupExportGenerator
) : ViewModel() {

    val backupPrefs: StateFlow<BackupPreferences> = preferences.backupPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BackupPreferences())

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    fun clearBanners() {
        _uiState.value = _uiState.value.copy(successMessage = null, errorMessage = null)
    }

    fun suggestedLocalFileName(format: BackupFormat): String =
        exportGenerator.buildBackupFileName(format)

    fun exportToLocalUri(
        contentResolver: ContentResolver,
        uri: Uri,
        format: BackupFormat,
        passphrase: String? = null
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isBusy = true,
                progressLabel = "Exporting ${format.label} to device...",
                successMessage = null,
                errorMessage = null
            )
            try {
                val bytes = generateExportBytes(format, passphrase)
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(bytes)
                        stream.flush()
                    } ?: throw IllegalStateException("Unable to open destination file for writing.")
                }
                val fileName = exportGenerator.buildBackupFileName(format)
                preferences.recordBackupResult(
                    timestamp = System.currentTimeMillis(),
                    status = "Exported Locally",
                    fileName = fileName,
                    location = "Local Device Storage"
                )
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    progressLabel = null,
                    successMessage = "Local ${format.label} saved successfully."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    progressLabel = null,
                    errorMessage = "Local export failed: ${e.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    fun restoreFromLocalUri(
        contentResolver: ContentResolver,
        uri: Uri,
        passphrase: String
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isBusy = true,
                progressLabel = "Reading and decrypting local backup...",
                successMessage = null,
                errorMessage = null
            )
            try {
                val rawBytes = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Unable to read selected backup file.")
                }
                decryptAndRestoreBytes(rawBytes, passphrase)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    progressLabel = null,
                    errorMessage = "Local restore failed: ${e.localizedMessage ?: "Unable to read file."}"
                )
            }
        }
    }

    private suspend fun generateExportBytes(format: BackupFormat, passphrase: String?): ByteArray {
        return withContext(Dispatchers.IO) {
            when (format) {
                BackupFormat.CSV -> {
                    val rows = repository.getExportRows()
                    exportGenerator.generateCsvBytes(rows)
                }
                BackupFormat.EXCEL -> {
                    val rows = repository.getExportRows()
                    val notes = repository.getAllNotesOnce()
                    exportGenerator.generateXlsxBytes(rows, notes)
                }
                BackupFormat.ENCRYPTED_JSON -> {
                    val payload = repository.buildFullBackupPayload()
                    val chars = (passphrase ?: "").toCharArray()
                    try {
                        exportGenerator.generateEncryptedBackupBytes(payload, chars)
                    } finally {
                        chars.fill('\u0000')
                    }
                }
            }
        }
    }

    private suspend fun decryptAndRestoreBytes(
        rawBytes: ByteArray,
        passphrase: String
    ) {
        try {
            val payload = withContext(Dispatchers.IO) {
                val chars = passphrase.toCharArray()
                try {
                    exportGenerator.parseAndDecryptBackupBytes(rawBytes, chars)
                } finally {
                    chars.fill('\u0000')
                }
            }
            repository.restoreFromBackupPayload(payload)
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                progressLabel = null,
                successMessage = "Restored ${payload.clients.size} clients, ${payload.returns.size} return records, and ${payload.notes.size} notes from Local File.",
                errorMessage = null
            )
        } catch (_: javax.crypto.AEADBadTagException) {
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                progressLabel = null,
                errorMessage = "Incorrect backup passphrase or modified backup file. Decryption failed."
            )
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                progressLabel = null,
                errorMessage = "Restore failed: ${e.localizedMessage ?: "Invalid encrypted backup file."}"
            )
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BackupViewModel(
                repository = container.repository,
                preferences = container.preferences,
                exportGenerator = container.exportGenerator
            ) as T
        }
    }
}
