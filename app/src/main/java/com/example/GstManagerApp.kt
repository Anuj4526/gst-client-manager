package com.example

import android.app.Application
import com.example.data.backup.BackupExportGenerator
import com.example.data.local.AppDatabase
import com.example.data.preferences.AppPreferencesDataStore
import com.example.data.repository.GstRepository
import com.example.security.KeystoreCryptoManager

class AppContainer(application: Application) {
    val cryptoManager: KeystoreCryptoManager = KeystoreCryptoManager()
    val database: AppDatabase = AppDatabase.getInstance(application)
    val preferences: AppPreferencesDataStore = AppPreferencesDataStore(application)
    val repository: GstRepository = GstRepository(database, cryptoManager)
    val exportGenerator: BackupExportGenerator = BackupExportGenerator(cryptoManager)
}

class GstManagerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
