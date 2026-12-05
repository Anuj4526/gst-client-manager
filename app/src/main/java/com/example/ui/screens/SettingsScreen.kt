package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ui.components.AnvikShieldLogo
import com.example.ui.components.PinSetupDialog
import com.example.ui.components.PinVerificationDialog
import com.example.ui.theme.DangerRed
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.TealSuccess
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

private enum class SettingsPinPurpose {
    CHANGE_PIN,
    REMOVE_PIN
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
    val securityPrefs by viewModel.securityPrefs.collectAsStateWithLifecycle()
    val clients by viewModel.allClients.collectAsStateWithLifecycle()
    val notes by viewModel.allNotes.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showPinSetupDialog by remember { mutableStateOf(false) }
    var pendingPinVerifyPurpose by remember { mutableStateOf<SettingsPinPurpose?>(null) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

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
                                text = "GST CLIENT MANAGER BY ANVIK",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Firebase Cloud Firestore  •  Offline Sync",
                                style = MaterialTheme.typography.labelSmall,
                                color = TealSuccess
                            )
                        }
                    }
                }
            }

            // Firebase Cloud Account & Sign Out
            item {
                SettingsSectionCard(title = "Cloud Account & Sync", icon = Icons.Filled.CloudDone) {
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
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName.ifBlank { "Signed-in Google Account" },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = userEmail.ifBlank { "Firebase Cloud Sync Active" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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

            // Security & PIN Settings
            item {
                SettingsSectionCard(title = "Security & PIN Authentication", icon = Icons.Filled.Security) {
                    SettingsNavRow(
                        icon = Icons.Filled.Key,
                        title = if (securityPrefs.isPinConfigured) "Change Security PIN" else "Set Security PIN",
                        subtitle = if (securityPrefs.isPinConfigured) {
                            "PIN active (salted PBKDF2 hash stored securely)"
                        } else {
                            "Create a 4-6 digit PIN to lock app & filed returns"
                        },
                        testTag = "settings_configure_pin_row",
                        onClick = {
                            if (securityPrefs.isPinConfigured) {
                                pendingPinVerifyPurpose = SettingsPinPurpose.CHANGE_PIN
                            } else {
                                showPinSetupDialog = true
                            }
                        }
                    )

                    if (securityPrefs.isPinConfigured) {
                        HorizontalDivider()
                        SettingsSwitchRow(
                            title = "Require PIN on App Launch",
                            subtitle = "Locks client records & notes whenever app opens",
                            checked = securityPrefs.requirePinOnLaunch,
                            testTag = "settings_pin_on_launch_switch",
                            onCheckedChange = viewModel::setRequirePinOnLaunch
                        )
                        HorizontalDivider()
                        SettingsSwitchRow(
                            title = "Require PIN to Unlock Filed Returns",
                            subtitle = "Filed returns stay locked until unlocked with PIN",
                            checked = securityPrefs.requirePinForReturnUnlock,
                            testTag = "settings_pin_return_unlock_switch",
                            onCheckedChange = viewModel::setRequirePinForReturnUnlock
                        )
                        HorizontalDivider()
                        SettingsNavRow(
                            icon = Icons.Filled.Lock,
                            title = "Remove Security PIN",
                            subtitle = "Disables App Lock and filed-return unlock PIN checks",
                            tint = DangerRed,
                            testTag = "settings_remove_pin_row",
                            onClick = { pendingPinVerifyPurpose = SettingsPinPurpose.REMOVE_PIN }
                        )
                    }
                }
            }

            // Data Management
            item {
                SettingsSectionCard(title = "Data Management", icon = Icons.Filled.Storage) {
                    SettingsNavRow(
                        icon = Icons.Filled.SaveAlt,
                        title = "Local Backup & Export",
                        subtitle = "${clients.size} clients, ${notes.size} notes synced to cloud",
                        testTag = "settings_open_backup_row",
                        onClick = onNavigateToBackup
                    )
                }
            }

            // Legal & Developer Information
            item {
                SettingsSectionCard(title = "About & Legal", icon = Icons.Filled.Info) {
                    SettingsNavRow(
                        icon = Icons.Filled.Policy,
                        title = "Privacy Policy",
                        subtitle = "Offline storage, Keystore encryption & local backup terms",
                        testTag = "settings_privacy_policy_row",
                        onClick = onNavigateToPrivacyPolicy
                    )
                    HorizontalDivider()
                    SettingsNavRow(
                        icon = Icons.Filled.Info,
                        title = "About App & Developer Information",
                        subtitle = "Developed & Managed By ANVIK",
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
            subtitle = "Choose a 4 to 6 digit numeric PIN. Your PIN is hashed with PBKDF2-HMAC-SHA256 and never stored in plaintext.",
            onConfirmPin = { newPin ->
                viewModel.setSecurityPin(newPin) {
                    showPinSetupDialog = false
                    scope.launch { snackbarHostState.showSnackbar("Security PIN updated.") }
                }
            },
            onDismiss = { showPinSetupDialog = false }
        )
    }

    pendingPinVerifyPurpose?.let { purpose ->
        val title = when (purpose) {
            SettingsPinPurpose.CHANGE_PIN -> "Verify Current PIN"
            SettingsPinPurpose.REMOVE_PIN -> "Verify PIN to Remove"
        }
        PinVerificationDialog(
            title = title,
            subtitle = "Enter your current Security PIN to continue.",
            onVerify = { pin, cb -> viewModel.verifySecurityPin(pin, cb) },
            onSuccess = {
                pendingPinVerifyPurpose = null
                when (purpose) {
                    SettingsPinPurpose.CHANGE_PIN -> showPinSetupDialog = true
                    SettingsPinPurpose.REMOVE_PIN -> {
                        viewModel.clearSecurityPin {
                            scope.launch { snackbarHostState.showSnackbar("Security PIN removed.") }
                        }
                    }
                }
            },
            onDismiss = { pendingPinVerifyPurpose = null }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Sign Out?") },
            text = {
                Text("Your GST clients, monthly returns, and notes remain safely stored in Firebase Cloud Firestore. Sign back in anytime with Google to access them.")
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
