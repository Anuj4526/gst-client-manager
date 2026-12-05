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

enum class AppLockType(val label: String, val subtitle: String) {
    NONE("Off", "Open app directly without lock"),
    PIN("PIN Lock", "Unlock with your 4–6 digit PIN"),
    PATTERN("Pattern Lock", "Unlock by drawing your 3×3 pattern"),
    BIOMETRIC("Biometric Lock", "Unlock with Fingerprint or Face Unlock");

    companion object {
        fun fromString(value: String?): AppLockType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NONE
    }
}

data class AppSecurityPreferences(
    val appLockType: AppLockType = AppLockType.NONE,
    val isPinConfigured: Boolean = false,
    val isPatternConfigured: Boolean = false,
    val requirePinOnLaunch: Boolean = false,
    val requirePinForReturnUnlock: Boolean = true,
    val requirePinForPasswordView: Boolean = false
) {
    val isAppLockEnabled: Boolean
        get() = appLockType != AppLockType.NONE
}

data class BackupPreferences(
    val lastBackupTimestamp: Long? = null,
    val lastBackupStatus: String? = null,
    val lastBackupFileName: String? = null,
    val lastBackupLocation: String? = null
)

class AppPreferencesDataStore(private val context: Context) {

    private object Keys {
        val APP_LOCK_TYPE = stringPreferencesKey("app_lock_type")
        val PIN_HASH = stringPreferencesKey("security_pin_hash")
        val PIN_SALT = stringPreferencesKey("security_pin_salt")
        val PATTERN_HASH = stringPreferencesKey("security_pattern_hash")
        val PATTERN_SALT = stringPreferencesKey("security_pattern_salt")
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
        val hasPattern = !prefs[Keys.PATTERN_HASH].isNullOrBlank() && !prefs[Keys.PATTERN_SALT].isNullOrBlank()
        val legacyPinOnLaunch = hasPin && (prefs[Keys.REQUIRE_PIN_ON_LAUNCH] ?: false)
        val rawLockType = prefs[Keys.APP_LOCK_TYPE]
        val resolvedLockType = when (AppLockType.fromString(rawLockType)) {
            AppLockType.PIN -> if (hasPin) AppLockType.PIN else AppLockType.NONE
            AppLockType.PATTERN -> if (hasPattern) AppLockType.PATTERN else AppLockType.NONE
            AppLockType.BIOMETRIC -> AppLockType.BIOMETRIC
            AppLockType.NONE -> if (rawLockType == null && legacyPinOnLaunch) AppLockType.PIN else AppLockType.NONE
        }
        AppSecurityPreferences(
            appLockType = resolvedLockType,
            isPinConfigured = hasPin,
            isPatternConfigured = hasPattern,
            requirePinOnLaunch = resolvedLockType != AppLockType.NONE,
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

    suspend fun setAppLockType(type: AppLockType) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_TYPE] = type.name
            prefs[Keys.REQUIRE_PIN_ON_LAUNCH] = (type == AppLockType.PIN)
        }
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
            if (AppLockType.fromString(prefs[Keys.APP_LOCK_TYPE]) == AppLockType.PIN) {
                prefs[Keys.APP_LOCK_TYPE] = AppLockType.NONE.name
            }
            prefs[Keys.REQUIRE_PIN_ON_LAUNCH] = false
            prefs[Keys.REQUIRE_PIN_FOR_PASSWORD_VIEW] = false
        }
    }

    suspend fun setSecurityPattern(pattern: String) {
        val hashed = PinHashManager.hashPin(pattern)
        context.dataStore.edit { prefs ->
            prefs[Keys.PATTERN_HASH] = hashed.hashBase64
            prefs[Keys.PATTERN_SALT] = hashed.saltBase64
        }
    }

    suspend fun verifySecurityPattern(pattern: String): Boolean {
        val prefs = context.dataStore.data.first()
        return PinHashManager.verifyPin(
            pin = pattern,
            storedHashBase64 = prefs[Keys.PATTERN_HASH],
            storedSaltBase64 = prefs[Keys.PATTERN_SALT]
        )
    }

    suspend fun clearSecurityPattern() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.PATTERN_HASH)
            prefs.remove(Keys.PATTERN_SALT)
            if (AppLockType.fromString(prefs[Keys.APP_LOCK_TYPE]) == AppLockType.PATTERN) {
                prefs[Keys.APP_LOCK_TYPE] = AppLockType.NONE.name
            }
        }
    }

    suspend fun setRequirePinOnLaunch(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REQUIRE_PIN_ON_LAUNCH] = enabled
            prefs[Keys.APP_LOCK_TYPE] = if (enabled) AppLockType.PIN.name else AppLockType.NONE.name
        }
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
