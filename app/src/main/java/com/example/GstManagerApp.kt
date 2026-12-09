package com.example

import android.app.Application
import com.example.data.backup.BackupExportGenerator
import com.example.data.preferences.AppPreferencesDataStore
import com.example.data.repository.GstRepository
import com.example.security.KeystoreCryptoManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(application: Application) {
    val cryptoManager: KeystoreCryptoManager by lazy { KeystoreCryptoManager() }
    val auth: FirebaseAuth by lazy { Firebase.auth }
    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(
            application.getString(R.string.firestore_database_id)
        )
    }
    val preferences: AppPreferencesDataStore by lazy { AppPreferencesDataStore(application) }
    val repository: GstRepository by lazy { GstRepository(firestore = firestore, auth = auth) }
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
