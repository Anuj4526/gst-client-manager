package com.example

import android.app.Application
import com.example.data.backup.BackupExportGenerator
import com.example.data.local.AppDatabase
import com.example.data.preferences.AppPreferencesDataStore
import com.example.data.repository.GstRepository
import com.example.security.KeystoreCryptoManager

class AppContainer(application: Application) {
    val cryptoManager: KeystoreCryptoManager by lazy { KeystoreCryptoManager() }
    val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
    val preferences: AppPreferencesDataStore by lazy { AppPreferencesDataStore(application) }
    val repository: GstRepository by lazy { GstRepository(database) }
    val exportGenerator: BackupExportGenerator by lazy { BackupExportGenerator(cryptoManager) }
}

class GstManagerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
