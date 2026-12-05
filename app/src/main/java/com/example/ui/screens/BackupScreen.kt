package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.backup.BackupFormat
import com.example.domain.model.FinancialYearHelper
import com.example.ui.components.BackupPassphraseDialog
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedSoft
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TealSoftContainer
import com.example.ui.theme.TealSuccess
import com.example.ui.viewmodel.BackupViewModel

private sealed interface LocalPassphraseTarget {
    data object LocalEncryptedExport : LocalPassphraseTarget
    data class LocalRestore(val uri: Uri) : LocalPassphraseTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    viewModel: BackupViewModel
) {
    val context = LocalContext.current
    val backupPrefs by viewModel.backupPrefs.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var passphraseTarget by remember { mutableStateOf<LocalPassphraseTarget?>(null) }
    var pendingLocalEncryptedPassphrase by remember { mutableStateOf<String?>(null) }

    val createExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupFormat.EXCEL.mimeType)
    ) { uri ->
        uri?.let { viewModel.exportToLocalUri(context.contentResolver, it, BackupFormat.EXCEL) }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupFormat.CSV.mimeType)
    ) { uri ->
        uri?.let { viewModel.exportToLocalUri(context.contentResolver, it, BackupFormat.CSV) }
    }

    val createEncryptedJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupFormat.ENCRYPTED_JSON.mimeType)
    ) { uri ->
        val pass = pendingLocalEncryptedPassphrase
        pendingLocalEncryptedPassphrase = null
        if (uri != null && !pass.isNullOrBlank()) {
            viewModel.exportToLocalUri(context.contentResolver, uri, BackupFormat.ENCRYPTED_JSON, pass)
        }
    }

    val openLocalRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            passphraseTarget = LocalPassphraseTarget.LocalRestore(uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("BACKUP & EXPORT", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Offline Excel, CSV & Encrypted Local Backups",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (uiState.isBusy) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = SkyBlueSoft,
                        border = BorderStroke(1.dp, SkyBluePrimary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp,
                                color = NavyPrimary
                            )
                            Text(
                                text = uiState.progressLabel ?: "Processing backup...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NavyPrimary
                            )
                        }
                    }
                }
            }

            uiState.successMessage?.let { msg ->
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = TealSoftContainer,
                        border = BorderStroke(1.dp, TealSuccess.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Success", tint = TealSuccess)
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::clearBanners) { Text("OK") }
                        }
                    }
                }
            }

            uiState.errorMessage?.let { err ->
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = DangerRedSoft,
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = "Error", tint = DangerRed)
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = DangerRed,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::clearBanners) { Text("Dismiss") }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Storage, contentDescription = null, tint = TealSuccess)
                            Text("Backup Status", style = MaterialTheme.typography.titleMedium)
                        }

                        BackupMetaRow(
                            label = "Last Backup Date",
                            value = backupPrefs.lastBackupTimestamp?.let {
                                FinancialYearHelper.formatDateTime(it)
                            } ?: "Never backed up"
                        )
                        BackupMetaRow(
                            label = "Backup Status",
                            value = backupPrefs.lastBackupStatus ?: "No completed backup yet"
                        )
                        if (!backupPrefs.lastBackupFileName.isNullOrBlank()) {
                            BackupMetaRow(
                                label = "Last File",
                                value = backupPrefs.lastBackupFileName!!
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Export & Backup Now",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Save spreadsheets or encrypted full backups directly to your device storage—works 100% offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        LocalExportActionButton(
                            icon = Icons.Filled.TableChart,
                            title = "Export Excel (.xlsx)",
                            subtitle = "10 GST return columns + Client Notes sheet",
                            enabled = !uiState.isBusy,
                            isPrimary = true,
                            testTag = "local_export_excel_btn",
                            onClick = {
                                createExcelLauncher.launch(viewModel.suggestedLocalFileName(BackupFormat.EXCEL))
                            }
                        )

                        LocalExportActionButton(
                            icon = Icons.Filled.Description,
                            title = "Export CSV (.csv)",
                            subtitle = "Standard UTF-8 CSV spreadsheet",
                            enabled = !uiState.isBusy,
                            isPrimary = false,
                            testTag = "local_export_csv_btn",
                            onClick = {
                                createCsvLauncher.launch(viewModel.suggestedLocalFileName(BackupFormat.CSV))
                            }
                        )

                        LocalExportActionButton(
                            icon = Icons.Filled.Lock,
                            title = "Encrypted Full Backup (.json)",
                            subtitle = "AES-256-GCM encrypted clients, GST returns & notes",
                            enabled = !uiState.isBusy,
                            isPrimary = false,
                            testTag = "local_export_json_btn",
                            onClick = { passphraseTarget = LocalPassphraseTarget.LocalEncryptedExport }
                        )

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = TealSuccess,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "100% Offline: All exports and AES-256-GCM backups stay directly on your device.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Restore Backup",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Select an encrypted full backup (.anvikbackup.json) from your device to restore all clients, returns, and notes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                openLocalRestoreLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                            enabled = !uiState.isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = SkyBluePrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("restore_from_local_btn")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Restore from Local Backup File")
                        }
                    }
                }
            }
        }
    }

    passphraseTarget?.let { target ->
        val isExport = target is LocalPassphraseTarget.LocalEncryptedExport
        BackupPassphraseDialog(
            title = if (isExport) "Encrypt Local Full Backup" else "Decrypt Local Backup",
            subtitle = if (isExport) {
                "Set a passphrase to encrypt all clients, returns, and notes with AES-256-GCM."
            } else {
                "Enter the backup passphrase to decrypt and restore your database."
            },
            requireConfirmation = isExport,
            confirmLabel = if (isExport) "Choose Save Location" else "Decrypt & Restore",
            onDismiss = { passphraseTarget = null },
            onConfirm = { passphrase ->
                passphraseTarget = null
                when (target) {
                    LocalPassphraseTarget.LocalEncryptedExport -> {
                        pendingLocalEncryptedPassphrase = passphrase
                        createEncryptedJsonLauncher.launch(
                            viewModel.suggestedLocalFileName(BackupFormat.ENCRYPTED_JSON)
                        )
                    }
                    is LocalPassphraseTarget.LocalRestore -> {
                        viewModel.restoreFromLocalUri(context.contentResolver, target.uri, passphrase)
                    }
                }
            }
        )
    }
}

@Composable
private fun BackupMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LocalExportActionButton(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    isPrimary: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = if (isPrimary) NavyPrimary else MaterialTheme.colorScheme.surfaceVariant
    val titleColor = if (isPrimary) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (isPrimary) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
    val iconColor = if (isPrimary) Color.White else MaterialTheme.colorScheme.primary

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) bgColor else bgColor.copy(alpha = 0.55f),
        border = if (isPrimary) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconColor,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subColor
                )
            }
            Icon(
                imageVector = Icons.Filled.SaveAlt,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
