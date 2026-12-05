package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.auth.signOutFromFirebase
import com.example.ui.navigation.GstManagerNavRoot
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.GstManagerTheme
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as GstManagerApp).container

        setContent {
            GstManagerTheme {
                val auth = remember { Firebase.auth }
                val scope = rememberCoroutineScope()
                var currentUser by remember { mutableStateOf(auth.currentUser) }
                var splashFinished by remember { mutableStateOf(false) }

                DisposableEffect(auth) {
                    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                        currentUser = firebaseAuth.currentUser
                    }
                    auth.addAuthStateListener(listener)
                    onDispose {
                        auth.removeAuthStateListener(listener)
                    }
                }

                when {
                    !splashFinished -> {
                        SplashScreen(onFinished = { splashFinished = true })
                    }
                    currentUser == null -> {
                        AuthScreen(
                            onSignedIn = { user ->
                                currentUser = user
                            }
                        )
                    }
                    else -> {
                        val user = currentUser!!
                        key(user.uid) {
                            val mainViewModel: MainViewModel = viewModel(
                                key = "main_${user.uid}",
                                factory = MainViewModel.Factory(appContainer)
                            )
                            val securityPrefs by mainViewModel.securityPrefs.collectAsStateWithLifecycle()
                            val isAppUnlocked by mainViewModel.isAppUnlocked.collectAsStateWithLifecycle()

                            LaunchedEffect(user.uid) {
                                mainViewModel.syncUserProfile(user)
                            }

                            if (securityPrefs.isAppLockEnabled && !isAppUnlocked) {
                                AppLockScreen(
                                    securityPrefs = securityPrefs,
                                    onVerifyPin = { pin, onResult ->
                                        mainViewModel.verifySecurityPin(pin, onResult)
                                    },
                                    onVerifyPattern = { pattern, onResult ->
                                        mainViewModel.verifySecurityPattern(pattern, onResult)
                                    },
                                    onBiometricUnlocked = {
                                        mainViewModel.markAppUnlocked()
                                    }
                                )
                            } else {
                                GstManagerNavRoot(
                                    appContainer = appContainer,
                                    mainViewModel = mainViewModel,
                                    userUid = user.uid,
                                    userDisplayName = user.displayName.orEmpty(),
                                    userEmail = user.email.orEmpty(),
                                    onSignOut = {
                                        scope.launch {
                                            signOutFromFirebase(this@MainActivity)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
