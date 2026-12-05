package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ClientModel
import com.example.domain.model.PortalType
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TealSoftContainer
import com.example.ui.theme.TealSuccess

@Composable
fun PortalCredentialsCard(
    client: ClientModel,
    onEditCredentials: () -> Unit,
    onOpenPortal: (PortalType) -> Unit,
    onCopiedMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showGstPass by remember(client.id) { mutableStateOf(false) }
    var showEwbPass by remember(client.id) { mutableStateOf(false) }

    fun copyValue(label: String, value: String) {
        if (value.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        onCopiedMessage("$label copied")
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        tint = SkyBluePrimary,
                        modifier = Modifier.size(21.dp)
                    )
                    Column {
                        Text(
                            text = "PORTAL LOGINS & QUICK ACCESS",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Save GST & E-Way Bill logins for 1-tap browser login",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onEditCredentials,
                    modifier = Modifier.testTag("profile_edit_portal_credentials_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit Portal Logins",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
            }

            // GST Portal Block
            PortalCredentialBlock(
                title = "GST Portal",
                icon = Icons.Filled.Language,
                accentColor = SkyBluePrimary,
                softTint = SkyBlueSoft,
                usernameLabel = "Username",
                username = client.gstUsername,
                password = client.gstPassword,
                showPassword = showGstPass,
                onTogglePassword = { showGstPass = !showGstPass },
                onCopyUsername = { copyValue("GST Username", client.gstUsername) },
                onCopyPassword = { copyValue("GST Password", client.gstPassword) },
                onAddCredentials = onEditCredentials,
                onLoginClick = { onOpenPortal(PortalType.GST_PORTAL) },
                loginButtonLabel = "Login to GST Portal",
                loginButtonTag = "profile_gst_portal_login_btn",
                emptyHint = "Save GST username & password to login directly in the in-built browser."
            )

            // E-Way Bill Portal Block
            PortalCredentialBlock(
                title = "E-Way Bill Portal",
                icon = Icons.Filled.LocalShipping,
                accentColor = TealSuccess,
                softTint = TealSoftContainer,
                usernameLabel = "User ID",
                username = client.ewayBillId,
                password = client.ewayBillPassword,
                showPassword = showEwbPass,
                onTogglePassword = { showEwbPass = !showEwbPass },
                onCopyUsername = { copyValue("E-Way Bill ID", client.ewayBillId) },
                onCopyPassword = { copyValue("E-Way Bill Password", client.ewayBillPassword) },
                onAddCredentials = onEditCredentials,
                onLoginClick = { onOpenPortal(PortalType.EWAY_BILL) },
                loginButtonLabel = "Login to E-Way Bill",
                loginButtonTag = "profile_eway_portal_login_btn",
                emptyHint = "Save E-Way Bill ID & password to login directly in the in-built browser."
            )
        }
    }
}

@Composable
private fun PortalCredentialBlock(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    softTint: Color,
    usernameLabel: String,
    username: String,
    password: String,
    showPassword: Boolean,
    onTogglePassword: () -> Unit,
    onCopyUsername: () -> Unit,
    onCopyPassword: () -> Unit,
    onAddCredentials: () -> Unit,
    onLoginClick: () -> Unit,
    loginButtonLabel: String,
    loginButtonTag: String,
    emptyHint: String
) {
    val hasCredentials = username.isNotBlank() || password.isNotBlank()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            width = 1.dp,
            color = if (hasCredentials) accentColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = softTint
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier
                                .padding(7.dp)
                                .size(18.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (hasCredentials) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = softTint
                    ) {
                        Text(
                            text = "Saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (!hasCredentials) {
                Text(
                    text = emptyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onAddCredentials,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Login")
                    }
                    OutlinedButton(
                        onClick = onLoginClick,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag(loginButtonTag)
                    ) {
                        Icon(
                            Icons.Filled.Login,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Open Portal", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = usernameLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = username.ifBlank { "Not set" },
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (username.isNotBlank()) {
                            IconButton(onClick = onCopyUsername) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy $usernameLabel",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Password",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = when {
                                    password.isBlank() -> "Not set"
                                    showPassword -> password
                                    else -> "•".repeat(password.length.coerceIn(6, 12))
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (password.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = onTogglePassword) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showPassword) "Hide Password" else "Show Password",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(onClick = onCopyPassword) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy Password",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onLoginClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(vertical = 11.dp, horizontal = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(loginButtonTag)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Login,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = loginButtonLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun EditPortalCredentialsDialog(
    clientName: String,
    initialGstUsername: String,
    initialGstPassword: String,
    initialEwayBillId: String,
    initialEwayBillPassword: String,
    onDismiss: () -> Unit,
    onSave: (
        gstUsername: String,
        gstPassword: String,
        ewayBillId: String,
        ewayBillPassword: String
    ) -> Unit
) {
    var gstUsername by remember { mutableStateOf(initialGstUsername) }
    var gstPassword by remember { mutableStateOf(initialGstPassword) }
    var showGstPass by remember { mutableStateOf(false) }

    var ewayBillId by remember { mutableStateOf(initialEwayBillId) }
    var ewayBillPassword by remember { mutableStateOf(initialEwayBillPassword) }
    var showEwbPass by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Portal Login Details", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = clientName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "GST Portal Login",
                    style = MaterialTheme.typography.labelLarge,
                    color = SkyBluePrimary,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = gstUsername,
                    onValueChange = { gstUsername = it },
                    label = { Text("GST Username") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("portal_dialog_gst_username")
                )
                OutlinedTextField(
                    value = gstPassword,
                    onValueChange = { gstPassword = it },
                    label = { Text("GST Password") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = if (showGstPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGstPass = !showGstPass }) {
                            Icon(
                                imageVector = if (showGstPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showGstPass) "Hide Password" else "Show Password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("portal_dialog_gst_password")
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Text(
                    text = "E-Way Bill Portal Login",
                    style = MaterialTheme.typography.labelLarge,
                    color = TealSuccess,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = ewayBillId,
                    onValueChange = { ewayBillId = it },
                    label = { Text("E-Way Bill User ID") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("portal_dialog_eway_id")
                )
                OutlinedTextField(
                    value = ewayBillPassword,
                    onValueChange = { ewayBillPassword = it },
                    label = { Text("E-Way Bill Password") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = if (showEwbPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showEwbPass = !showEwbPass }) {
                            Icon(
                                imageVector = if (showEwbPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showEwbPass) "Hide Password" else "Show Password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("portal_dialog_eway_password")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(gstUsername, gstPassword, ewayBillId, ewayBillPassword)
                },
                modifier = Modifier.testTag("portal_dialog_save_btn")
            ) {
                Text("Save Logins")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
