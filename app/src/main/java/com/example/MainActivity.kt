package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.GstManagerNavRoot
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.GstManagerTheme
import com.example.ui.viewmodel.MainViewModel

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as GstManagerApp).container

        setContent {
            GstManagerTheme {
                var splashFinished by remember { mutableStateOf(false) }

                if (!splashFinished) {
                    SplashScreen(onFinished = { splashFinished = true })
                } else {
                    val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(appContainer))
                    val securityPrefs by mainViewModel.securityPrefs.collectAsStateWithLifecycle()
                    val isAppUnlocked by mainViewModel.isAppUnlocked.collectAsStateWithLifecycle()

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
                            mainViewModel = mainViewModel
                        )
                    }
                }
            }
        }
    }
}
