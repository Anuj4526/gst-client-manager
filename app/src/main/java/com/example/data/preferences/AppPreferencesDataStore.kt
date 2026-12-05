package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.PinHashManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "anvik_gst_prefs")

data class AppSecurityPreferences(
    val isPinConfigured: Boolean = false,
    val requirePinOnLaunch: Boolean = false,
    val requirePinForReturnUnlock: Boolean = true,
    val requirePinForPasswordView: Boolean = false
)

data class BackupPreferences(
    val lastBackupTimestamp: Long? = null,
    val lastBackupStatus: String? = null,
    val lastBackupFileName: String? = null,
    val lastBackupLocation: String? = null
)

class AppPreferencesDataStore(private val context: Context) {

    private object Keys {
        val PIN_HASH = stringPreferencesKey("security_pin_hash")
        val PIN_SALT = stringPreferencesKey("security_pin_salt")
        val REQUIRE_PIN_ON_LAUNCH = booleanPreferencesKey("require_pin_on_launch")
        val REQUIRE_PIN_FOR_RETURN_UNLOCK = booleanPreferencesKey("require_pin_for_return_unlock")
        val REQUIRE_PIN_FOR_PASSWORD_VIEW = booleanPreferencesKey("require_pin_for_password_view")
        val SELECTED_FINANCIAL_YEAR = stringPreferencesKey("selected_financial_year")
        val LAST_BACKUP_TIMESTAMP = longPreferencesKey("last_backup_timestamp")
        val LAST_BACKUP_STATUS = stringPreferencesKey("last_backup_status")
        val LAST_BACKUP_FILE_NAME = stringPreferencesKey("last_backup_file_name")
        val LAST_BACKUP_LOCATION = stringPreferencesKey("last_backup_location")
    }

    val securityPreferences: Flow<AppSecurityPreferences> = context.dataStore.data.map { prefs ->
        val hasPin = !prefs[Keys.PIN_HASH].isNullOrBlank() && !prefs[Keys.PIN_SALT].isNullOrBlank()
        AppSecurityPreferences(
            isPinConfigured = hasPin,
            requirePinOnLaunch = hasPin && (prefs[Keys.REQUIRE_PIN_ON_LAUNCH] ?: false),
            requirePinForReturnUnlock = prefs[Keys.REQUIRE_PIN_FOR_RETURN_UNLOCK] ?: true,
            requirePinForPasswordView = hasPin && (prefs[Keys.REQUIRE_PIN_FOR_PASSWORD_VIEW] ?: false)
        )
    }

    val backupPreferences: Flow<BackupPreferences> = context.dataStore.data.map { prefs ->
        BackupPreferences(
            lastBackupTimestamp = prefs[Keys.LAST_BACKUP_TIMESTAMP],
            lastBackupStatus = prefs[Keys.LAST_BACKUP_STATUS],
            lastBackupFileName = prefs[Keys.LAST_BACKUP_FILE_NAME],
            lastBackupLocation = prefs[Keys.LAST_BACKUP_LOCATION]
        )
    }

    val selectedFinancialYear: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.SELECTED_FINANCIAL_YEAR] ?: "2026-27"
    }

    suspend fun setSelectedFinancialYear(fy: String) {
        context.dataStore.edit { it[Keys.SELECTED_FINANCIAL_YEAR] = fy }
    }

    suspend fun setSecurityPin(pin: String) {
        val hashed = PinHashManager.hashPin(pin)
        context.dataStore.edit { prefs ->
            prefs[Keys.PIN_HASH] = hashed.hashBase64
            prefs[Keys.PIN_SALT] = hashed.saltBase64
        }
    }

    suspend fun verifySecurityPin(pin: String): Boolean {
        val prefs = context.dataStore.data.first()
        return PinHashManager.verifyPin(
            pin = pin,
            storedHashBase64 = prefs[Keys.PIN_HASH],
            storedSaltBase64 = prefs[Keys.PIN_SALT]
        )
    }

    suspend fun clearSecurityPin() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.PIN_SALT)
            prefs[Keys.REQUIRE_PIN_ON_LAUNCH] = false
            prefs[Keys.REQUIRE_PIN_FOR_PASSWORD_VIEW] = false
        }
    }

    suspend fun setRequirePinOnLaunch(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REQUIRE_PIN_ON_LAUNCH] = enabled }
    }

    suspend fun setRequirePinForReturnUnlock(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REQUIRE_PIN_FOR_RETURN_UNLOCK] = enabled }
    }

    suspend fun setRequirePinForPasswordView(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REQUIRE_PIN_FOR_PASSWORD_VIEW] = enabled }
    }

    suspend fun recordBackupResult(
        timestamp: Long,
        status: String,
        fileName: String,
        location: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_TIMESTAMP] = timestamp
            prefs[Keys.LAST_BACKUP_STATUS] = status
            prefs[Keys.LAST_BACKUP_FILE_NAME] = fileName
            prefs[Keys.LAST_BACKUP_LOCATION] = location
        }
    }
}
