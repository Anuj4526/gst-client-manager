package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.AppLockType
import com.example.data.preferences.AppSecurityPreferences
import com.example.security.BiometricHelper
import com.example.ui.components.AnvikShieldLogo
import com.example.ui.components.PatternLockPad
import com.example.ui.theme.DangerRed
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SkyBlueMuted
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.TealBright
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val scale = remember { Animatable(0.84f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(380, easing = FastOutSlowInEasing))
        scale.animateTo(1f, animationSpec = tween(380, easing = FastOutSlowInEasing))
        delay(550)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(NavyDeep, NavyPrimary, NavyContainer)
                )
            )
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .alpha(alpha.value)
                .scale(scale.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnvikShieldLogo(size = 98.dp)
            Spacer(Modifier.height(22.dp))
            Text(
                text = "GST CLIENT MANAGER",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = TealBright.copy(alpha = 0.16f)
            ) {
                Text(
                    text = "ANVIK AND ASSOCIATES",
                    style = MaterialTheme.typography.labelMedium,
                    color = TealBright,
                    letterSpacing = 1.6.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Professional Accounting & GST Compliance",
                style = MaterialTheme.typography.bodyMedium,
                color = SkyBlueMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun AppLockScreen(
    securityPrefs: AppSecurityPreferences,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit,
    onVerifyPattern: (String, (Boolean) -> Unit) -> Unit,
    onBiometricUnlocked: () -> Unit
) {
    val context = LocalContext.current
    var activeMode by remember(securityPrefs.appLockType) { mutableStateOf(securityPrefs.appLockType) }
    var pin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }

    fun triggerBiometric() {
        val activity = BiometricHelper.findFragmentActivity(context)
        if (activity == null) {
            errorMessage = "Biometric prompt is unavailable on this screen."
            return
        }
        errorMessage = null
        BiometricHelper.authenticate(
            activity = activity,
            title = "Unlock GST Client Manager",
            subtitle = "Verify your identity to open the app",
            onSuccess = onBiometricUnlocked,
            onError = { err -> errorMessage = err }
        )
    }

    LaunchedEffect(activeMode) {
        if (activeMode == AppLockType.BIOMETRIC) {
            delay(200)
            triggerBiometric()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(NavyDeep, NavyPrimary, NavyContainer)
                )
            )
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnvikShieldLogo(size = 62.dp)
                Text(
                    text = "GST Client Manager",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                when (activeMode) {
                    AppLockType.BIOMETRIC -> {
                        Text(
                            text = "Use your Fingerprint or Face Unlock to continue.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (errorMessage != null) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = DangerRed,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { triggerBiometric() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SkyBluePrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("app_lock_biometric_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = "Unlock with Biometrics",
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Unlock with Biometrics", fontWeight = FontWeight.SemiBold)
                        }
                        if (securityPrefs.isPinConfigured) {
                            TextButton(onClick = { activeMode = AppLockType.PIN; errorMessage = null }) {
                                Text("Use PIN instead")
                            }
                        } else if (securityPrefs.isPatternConfigured) {
                            TextButton(onClick = { activeMode = AppLockType.PATTERN; errorMessage = null }) {
                                Text("Use Pattern instead")
                            }
                        }
                    }

                    AppLockType.PATTERN -> {
                        Text(
                            text = errorMessage ?: "Draw your unlock pattern",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (errorMessage != null) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        PatternLockPad(
                            isError = errorMessage != null,
                            onPatternStart = { errorMessage = null },
                            onPatternCompleted = { drawn ->
                                onVerifyPattern(drawn) { ok ->
                                    if (!ok) {
                                        errorMessage = "Incorrect pattern. Please try again."
                                    }
                                }
                            }
                        )
                        if (securityPrefs.isPinConfigured) {
                            TextButton(onClick = { activeMode = AppLockType.PIN; errorMessage = null }) {
                                Text("Use PIN instead")
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = "Enter your Security PIN to unlock.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { input ->
                                if (input.length <= 6 && input.all { it.isDigit() }) {
                                    pin = input
                                    errorMessage = null
                                }
                            },
                            label = { Text("Security PIN") },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            isError = errorMessage != null,
                            supportingText = errorMessage?.let { { Text(it, color = DangerRed) } },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SkyBlueBright
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("app_lock_pin_input")
                        )
                        Button(
                            onClick = {
                                checking = true
                                onVerifyPin(pin) { ok ->
                                    checking = false
                                    if (!ok) {
                                        errorMessage = "Incorrect Security PIN."
                                        pin = ""
                                    }
                                }
                            },
                            enabled = pin.length >= 4 && !checking,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SkyBluePrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("app_lock_unlock_button")
                        ) {
                            Text(
                                text = if (checking) "Verifying..." else "Unlock App",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
