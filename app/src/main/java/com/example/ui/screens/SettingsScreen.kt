package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pattern
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.preferences.AppLockType
import com.example.security.BiometricHelper
import com.example.ui.components.AnvikShieldLogo
import com.example.ui.components.AppActionHelpers
import com.example.ui.components.PatternSetupDialog
import com.example.ui.components.PatternVerificationDialog
import com.example.ui.components.PinSetupDialog
import com.example.ui.components.PinVerificationDialog
import com.example.ui.theme.DangerRed
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TealSoftContainer
import com.example.ui.theme.TealSuccess
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

private enum class SettingsPinPurpose {
    CHANGE_PIN,
    VERIFY_BEFORE_DISABLE
}

private enum class SettingsPatternPurpose {
    CHANGE_PATTERN,
    VERIFY_BEFORE_DISABLE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    userDisplayName: String,
    userEmail: String,
    onSignOut: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToPrivacyPolicy: () -> Unit
) {
    val context = LocalContext.current
    val securityPrefs by viewModel.securityPrefs.collectAsStateWithLifecycle()
    val clients by viewModel.allClients.collectAsStateWithLifecycle()
    val notes by viewModel.allNotes.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showPinSetupDialog by remember { mutableStateOf(false) }
    var activatePinAfterSetup by remember { mutableStateOf(false) }
    var pendingPinVerifyPurpose by remember { mutableStateOf<SettingsPinPurpose?>(null) }

    var showPatternSetupDialog by remember { mutableStateOf(false) }
    var activatePatternAfterSetup by remember { mutableStateOf(false) }
    var pendingPatternVerifyPurpose by remember { mutableStateOf<SettingsPatternPurpose?>(null) }

    var showSignOutConfirm by remember { mutableStateOf(false) }

    val biometricAvailable = remember(context) { BiometricHelper.canUseBiometric(context) }

    fun selectAppLockType(target: AppLockType) {
        if (target == securityPrefs.appLockType) return
        when (target) {
            AppLockType.NONE -> {
                when (securityPrefs.appLockType) {
                    AppLockType.PIN -> pendingPinVerifyPurpose = SettingsPinPurpose.VERIFY_BEFORE_DISABLE
                    AppLockType.PATTERN -> pendingPatternVerifyPurpose = SettingsPatternPurpose.VERIFY_BEFORE_DISABLE
                    AppLockType.BIOMETRIC -> {
                        val activity = BiometricHelper.findFragmentActivity(context)
                        if (activity != null && biometricAvailable) {
                            BiometricHelper.authenticate(
                                activity = activity,
                                title = "Disable App Lock",
                                subtitle = "Verify your identity to turn off App Lock",
                                onSuccess = {
                                    viewModel.setAppLockType(AppLockType.NONE) {
                                        scope.launch { snackbarHostState.showSnackbar("App Lock turned off.") }
                                    }
                                },
                                onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        } else {
                            viewModel.setAppLockType(AppLockType.NONE) {
                                scope.launch { snackbarHostState.showSnackbar("App Lock turned off.") }
                            }
                        }
                    }
                    AppLockType.NONE -> Unit
                }
            }
            AppLockType.PIN -> {
                if (securityPrefs.isPinConfigured) {
                    viewModel.setAppLockType(AppLockType.PIN) {
                        scope.launch { snackbarHostState.showSnackbar("PIN App Lock enabled.") }
                    }
                } else {
                    activatePinAfterSetup = true
                    showPinSetupDialog = true
                }
            }
            AppLockType.PATTERN -> {
                if (securityPrefs.isPatternConfigured) {
                    viewModel.setAppLockType(AppLockType.PATTERN) {
                        scope.launch { snackbarHostState.showSnackbar("Pattern App Lock enabled.") }
                    }
                } else {
                    activatePatternAfterSetup = true
                    showPatternSetupDialog = true
                }
            }
            AppLockType.BIOMETRIC -> {
                val activity = BiometricHelper.findFragmentActivity(context)
                if (!biometricAvailable || activity == null) {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            "Set up Fingerprint, Face Unlock, or screen lock in device settings first."
                        )
                    }
                    return
                }
                BiometricHelper.authenticate(
                    activity = activity,
                    title = "Enable Biometric Lock",
                    subtitle = "Confirm with your fingerprint, face, or device lock",
                    onSuccess = {
                        viewModel.setAppLockType(AppLockType.BIOMETRIC) {
                            scope.launch { snackbarHostState.showSnackbar("Biometric App Lock enabled.") }
                        }
                    },
                    onError = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.titleLarge) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // App Information & Version Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AnvikShieldLogo(size = 54.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GST Client Manager",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "ANVIK AND ASSOCIATES",
                                style = MaterialTheme.typography.labelSmall,
                                color = TealSuccess,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Account Section
            item {
                SettingsSectionCard(title = "Account", icon = Icons.Filled.Person) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountCircle,
                            contentDescription = "Google Account",
                            tint = SkyBluePrimary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName.ifBlank { "Google Account" },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (userEmail.isNotBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                    SettingsNavRow(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        title = "Sign Out",
                        subtitle = "Switch Google account on this device",
                        tint = DangerRed,
                        testTag = "settings_sign_out_row",
                        onClick = { showSignOutConfirm = true }
                    )
                }
            }

            // User-Selectable App Lock (Off / PIN / Pattern / Biometrics)
            item {
                SettingsSectionCard(title = "App Lock & Security", icon = Icons.Filled.Security) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Choose how to lock the app",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Select PIN, Pattern, or Biometrics (Fingerprint / Face) according to your preference.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        AppLockOptionTile(
                            icon = Icons.Filled.LockOpen,
                            title = AppLockType.NONE.label,
                            subtitle = AppLockType.NONE.subtitle,
                            selected = securityPrefs.appLockType == AppLockType.NONE,
                            testTag = "app_lock_option_none",
                            onClick = { selectAppLockType(AppLockType.NONE) }
                        )
                        AppLockOptionTile(
                            icon = Icons.Filled.Pin,
                            title = AppLockType.PIN.label,
                            subtitle = if (securityPrefs.isPinConfigured) "4–6 digit PIN configured" else AppLockType.PIN.subtitle,
                            selected = securityPrefs.appLockType == AppLockType.PIN,
                            testTag = "app_lock_option_pin",
                            onClick = { selectAppLockType(AppLockType.PIN) }
                        )
                        AppLockOptionTile(
                            icon = Icons.Filled.Pattern,
                            title = AppLockType.PATTERN.label,
                            subtitle = if (securityPrefs.isPatternConfigured) "3×3 pattern configured" else AppLockType.PATTERN.subtitle,
                            selected = securityPrefs.appLockType == AppLockType.PATTERN,
                            testTag = "app_lock_option_pattern",
                            onClick = { selectAppLockType(AppLockType.PATTERN) }
                        )
                        AppLockOptionTile(
                            icon = Icons.Filled.Fingerprint,
                            title = AppLockType.BIOMETRIC.label,
                            subtitle = if (biometricAvailable) {
                                AppLockType.BIOMETRIC.subtitle
                            } else {
                                "Enable fingerprint or screen lock in device settings"
                            },
                            selected = securityPrefs.appLockType == AppLockType.BIOMETRIC,
                            testTag = "app_lock_option_biometric",
                            onClick = { selectAppLockType(AppLockType.BIOMETRIC) }
                        )
                    }

                    HorizontalDivider()
                    SettingsNavRow(
                        icon = Icons.Filled.Key,
                        title = if (securityPrefs.isPinConfigured) "Change Security PIN" else "Set Security PIN",
                        subtitle = if (securityPrefs.isPinConfigured) {
                            "Update your 4–6 digit PIN"
                        } else {
                            "Used for PIN Lock & unlocking filed GST returns"
                        },
                        testTag = "settings_configure_pin_row",
                        onClick = {
                            if (securityPrefs.isPinConfigured) {
                                pendingPinVerifyPurpose = SettingsPinPurpose.CHANGE_PIN
                            } else {
                                activatePinAfterSetup = false
                                showPinSetupDialog = true
                            }
                        }
                    )

                    if (securityPrefs.isPatternConfigured) {
                        HorizontalDivider()
                        SettingsNavRow(
                            icon = Icons.Filled.Pattern,
                            title = "Change Security Pattern",
                            subtitle = "Draw a new 3×3 unlock pattern",
                            testTag = "settings_change_pattern_row",
                            onClick = {
                                pendingPatternVerifyPurpose = SettingsPatternPurpose.CHANGE_PATTERN
                            }
                        )
                    }

                    HorizontalDivider()
                    SettingsSwitchRow(
                        title = "Require PIN to Unlock Filed Returns",
                        subtitle = "Filed returns stay locked until authorized with PIN",
                        checked = securityPrefs.requirePinForReturnUnlock,
                        testTag = "settings_pin_return_unlock_switch",
                        onCheckedChange = viewModel::setRequirePinForReturnUnlock
                    )
                }
            }

            // Data Management
            item {
                SettingsSectionCard(title = "Data & Exports", icon = Icons.Filled.Storage) {
                    SettingsNavRow(
                        icon = Icons.Filled.SaveAlt,
                        title = "Backup & Export",
                        subtitle = "${clients.size} clients, ${notes.size} notes available for export",
                        testTag = "settings_open_backup_row",
                        onClick = onNavigateToBackup
                    )
                }
            }

            // Legal & Developer Information
            item {
                SettingsSectionCard(title = "About & Legal", icon = Icons.Filled.Info) {
                    SettingsNavRow(
                        icon = Icons.Filled.Share,
                        title = "Share App",
                        subtitle = "Share GST Client Manager with colleagues & team",
                        tint = TealSuccess,
                        testTag = "settings_share_app_row",
                        onClick = { AppActionHelpers.shareApp(context) }
                    )
                    HorizontalDivider()
                    SettingsNavRow(
                        icon = Icons.Filled.Policy,
                        title = "Privacy Policy",
                        subtitle = "Data protection, App Lock & encrypted backup terms",
                        testTag = "settings_privacy_policy_row",
                        onClick = onNavigateToPrivacyPolicy
                    )
                    HorizontalDivider()
                    SettingsNavRow(
                        icon = Icons.Filled.Info,
                        title = "About App & Developer Information",
                        subtitle = "Developed & Managed By ANVIK AND ASSOCIATES",
                        testTag = "settings_about_app_row",
                        onClick = onNavigateToAbout
                    )
                }
            }
        }
    }

    if (showPinSetupDialog) {
        PinSetupDialog(
            title = if (securityPrefs.isPinConfigured) "Set New Security PIN" else "Create Security PIN",
            subtitle = "Choose a 4 to 6 digit numeric PIN. Your PIN is securely hashed and never stored in plain text.",
            onConfirmPin = { newPin ->
                viewModel.setSecurityPin(newPin) {
                    if (activatePinAfterSetup) {
                        viewModel.setAppLockType(AppLockType.PIN)
                        activatePinAfterSetup = false
                    }
                    showPinSetupDialog = false
                    scope.launch { snackbarHostState.showSnackbar("Security PIN saved.") }
                }
            },
            onDismiss = {
                activatePinAfterSetup = false
                showPinSetupDialog = false
            }
        )
    }

    if (showPatternSetupDialog) {
        PatternSetupDialog(
            title = if (securityPrefs.isPatternConfigured) "Draw New Pattern" else "Create Pattern Lock",
            onConfirmPattern = { newPattern ->
                viewModel.setSecurityPattern(newPattern) {
                    if (activatePatternAfterSetup) {
                        viewModel.setAppLockType(AppLockType.PATTERN)
                        activatePatternAfterSetup = false
                    }
                    showPatternSetupDialog = false
                    scope.launch { snackbarHostState.showSnackbar("Pattern Lock saved.") }
                }
            },
            onDismiss = {
                activatePatternAfterSetup = false
                showPatternSetupDialog = false
            }
        )
    }

    pendingPinVerifyPurpose?.let { purpose ->
        val title = when (purpose) {
            SettingsPinPurpose.CHANGE_PIN -> "Verify Current PIN"
            SettingsPinPurpose.VERIFY_BEFORE_DISABLE -> "Verify PIN to Turn Off"
        }
        PinVerificationDialog(
            title = title,
            subtitle = "Enter your current Security PIN to continue.",
            onVerify = { pin, cb -> viewModel.verifySecurityPin(pin, cb) },
            onSuccess = {
                pendingPinVerifyPurpose = null
                when (purpose) {
                    SettingsPinPurpose.CHANGE_PIN -> {
                        activatePinAfterSetup = false
                        showPinSetupDialog = true
                    }
                    SettingsPinPurpose.VERIFY_BEFORE_DISABLE -> {
                        viewModel.setAppLockType(AppLockType.NONE) {
                            scope.launch { snackbarHostState.showSnackbar("App Lock turned off.") }
                        }
                    }
                }
            },
            onDismiss = { pendingPinVerifyPurpose = null }
        )
    }

    pendingPatternVerifyPurpose?.let { purpose ->
        val title = when (purpose) {
            SettingsPatternPurpose.CHANGE_PATTERN -> "Verify Current Pattern"
            SettingsPatternPurpose.VERIFY_BEFORE_DISABLE -> "Verify Pattern to Turn Off"
        }
        PatternVerificationDialog(
            title = title,
            subtitle = "Draw your current pattern to continue.",
            onVerify = { pattern, cb -> viewModel.verifySecurityPattern(pattern, cb) },
            onSuccess = {
                pendingPatternVerifyPurpose = null
                when (purpose) {
                    SettingsPatternPurpose.CHANGE_PATTERN -> {
                        activatePatternAfterSetup = false
                        showPatternSetupDialog = true
                    }
                    SettingsPatternPurpose.VERIFY_BEFORE_DISABLE -> {
                        viewModel.setAppLockType(AppLockType.NONE) {
                            scope.launch { snackbarHostState.showSnackbar("App Lock turned off.") }
                        }
                    }
                }
            },
            onDismiss = { pendingPatternVerifyPurpose = null }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Sign Out?") },
            text = {
                Text("Your client records, GST return history, and notes are safely saved to your account. Sign back in anytime with Google.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AppLockOptionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val borderColor = if (selected) SkyBluePrimary else MaterialTheme.colorScheme.outline
    val bgColor = if (selected) SkyBlueSoft.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) SkyBluePrimary else MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) NavyPrimary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) NavyPrimary.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = TealSuccess,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = SkyBluePrimary, modifier = Modifier.size(19.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (tint == DangerRed) DangerRed else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
