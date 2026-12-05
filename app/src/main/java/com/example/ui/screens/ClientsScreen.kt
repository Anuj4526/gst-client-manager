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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ClientModel
import com.example.domain.model.ClientStatus
import com.example.ui.components.ClientStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.DangerRed
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TealBright
import com.example.ui.theme.TealSoftContainer
import com.example.ui.theme.TealSuccess
import com.example.ui.viewmodel.ClientFilterMode
import com.example.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientsScreen(
    viewModel: MainViewModel,
    openAddDialogImmediately: Boolean = false,
    onConsumeAddDialogTrigger: () -> Unit = {},
    onOpenClientProfile: (String) -> Unit
) {
    val clients by viewModel.filteredClients.collectAsStateWithLifecycle()
    val allClients by viewModel.allClients.collectAsStateWithLifecycle()
    val searchQuery by viewModel.clientSearchQuery.collectAsStateWithLifecycle()
    val filterMode by viewModel.clientFilterMode.collectAsStateWithLifecycle()

    var editingClient by remember { mutableStateOf<ClientModel?>(null) }
    var showAddEditDialog by remember(openAddDialogImmediately) {
        mutableStateOf(openAddDialogImmediately)
    }
    var deletingClient by remember { mutableStateOf<ClientModel?>(null) }

    if (openAddDialogImmediately) {
        onConsumeAddDialogTrigger()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Clients", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "${clients.size} matching  •  ${allClients.size} total"
                            } else {
                                "${allClients.size} total  •  ${allClients.count { it.status == ClientStatus.ACTIVE }} active"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingClient = null
                    showAddEditDialog = true
                },
                containerColor = TealBright,
                contentColor = Color.White,
                modifier = Modifier.testTag("clients_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Client")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Search and Filter Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = viewModel::updateClientSearch,
                    placeholder = { Text("Search client by name or trade name...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.updateClientSearch("") },
                                modifier = Modifier.testTag("clients_search_clear")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear Search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clients_search_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClientFilterMode.entries.forEach { mode ->
                        FilterChip(
                            selected = filterMode == mode,
                            onClick = { viewModel.updateClientFilter(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("clients_filter_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            if (clients.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Filled.Business,
                        title = if (allClients.isEmpty()) "No Clients Yet" else "No Matching Clients",
                        subtitle = if (allClients.isEmpty()) {
                            "Add your first GST client to track monthly GSTR-1, GSTR-3B returns, portal logins, and client notes."
                        } else {
                            "Try clearing your search or switching the status filter."
                        },
                        actionLabel = if (allClients.isEmpty()) "Add Client" else null,
                        onAction = if (allClients.isEmpty()) {
                            {
                                editingClient = null
                                showAddEditDialog = true
                            }
                        } else null
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(clients, key = { it.id }) { client ->
                        ClientListCard(
                            client = client,
                            onOpenProfile = { onOpenClientProfile(client.id) },
                            onEdit = {
                                editingClient = client
                                showAddEditDialog = true
                            },
                            onToggleStatus = { viewModel.toggleClientStatus(client) },
                            onDelete = { deletingClient = client }
                        )
                    }
                }
            }
        }
    }

    if (showAddEditDialog) {
        AddEditClientDialog(
            initialClient = editingClient,
            onDismiss = {
                showAddEditDialog = false
                editingClient = null
            },
            onSave = { name, tradeName, status, gstUser, gstPass, ewbId, ewbPass ->
                viewModel.saveClient(
                    id = editingClient?.id ?: "",
                    clientName = name,
                    tradeName = tradeName,
                    status = status,
                    gstUsername = gstUser,
                    gstPassword = gstPass,
                    ewayBillId = ewbId,
                    ewayBillPassword = ewbPass
                ) {
                    showAddEditDialog = false
                    editingClient = null
                }
            }
        )
    }

    deletingClient?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingClient = null },
            title = { Text("Delete Client?") },
            text = {
                Text(
                    "Are you sure you want to permanently delete ${target.clientName}? This removes their GST return history. To preserve historical records, mark the client Inactive instead."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteClient(target.id)
                        deletingClient = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    modifier = Modifier.testTag("confirm_delete_client_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingClient = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ClientListCard(
    client: ClientModel,
    onOpenProfile: () -> Unit,
    onEdit: () -> Unit,
    onToggleStatus: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenProfile)
            .testTag("client_item_card_${client.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = client.clientName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = client.clientName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (client.tradeName.isNotBlank()) {
                            Text(
                                text = client.tradeName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                ClientStatusBadge(status = client.status)
            }

            if (client.gstUsername.isNotBlank() || client.ewayBillId.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (client.gstUsername.isNotBlank()) {
                        PortalSavedPill(label = "GST Login", tint = SkyBluePrimary, bg = SkyBlueSoft)
                    }
                    if (client.ewayBillId.isNotBlank()) {
                        PortalSavedPill(label = "E-Way Login", tint = TealSuccess, bg = TealSoftContainer)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tap for profile, logins & returns",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onToggleStatus,
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            text = if (client.status == ClientStatus.ACTIVE) "Set Inactive" else "Set Active",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_client_btn_${client.id}")
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "Edit Client",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_client_btn_${client.id}")
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Delete Client",
                            tint = DangerRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalSavedPill(label: String, tint: Color, bg: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Key,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun AddEditClientDialog(
    initialClient: ClientModel?,
    onDismiss: () -> Unit,
    onSave: (
        clientName: String,
        tradeName: String,
        status: ClientStatus,
        gstUsername: String,
        gstPassword: String,
        ewayBillId: String,
        ewayBillPassword: String
    ) -> Unit
) {
    var clientName by remember { mutableStateOf(initialClient?.clientName ?: "") }
    var tradeName by remember { mutableStateOf(initialClient?.tradeName ?: "") }
    var isActive by remember {
        mutableStateOf((initialClient?.status ?: ClientStatus.ACTIVE) == ClientStatus.ACTIVE)
    }
    var gstUsername by remember { mutableStateOf(initialClient?.gstUsername ?: "") }
    var gstPassword by remember { mutableStateOf(initialClient?.gstPassword ?: "") }
    var showGstPass by remember { mutableStateOf(false) }

    var ewayBillId by remember { mutableStateOf(initialClient?.ewayBillId ?: "") }
    var ewayBillPassword by remember { mutableStateOf(initialClient?.ewayBillPassword ?: "") }
    var showEwbPass by remember { mutableStateOf(false) }

    var nameError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialClient == null) "Add New GST Client" else "Edit Client Details",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = clientName,
                    onValueChange = {
                        clientName = it
                        nameError = null
                    },
                    label = { Text("Client Name *") },
                    singleLine = true,
                    isError = nameError != null,
                    supportingText = nameError?.let { { Text(it, color = DangerRed) } },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_form_name")
                )

                OutlinedTextField(
                    value = tradeName,
                    onValueChange = { tradeName = it },
                    label = { Text("Trade Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_form_trade_name")
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Client Status: ${if (isActive) "Active" else "Inactive"}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Historical records are preserved when Inactive.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isActive,
                            onCheckedChange = { isActive = it },
                            modifier = Modifier.testTag("client_form_status_switch")
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                Text(
                    text = "GST Portal Login (Optional)",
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
                        .testTag("client_form_gst_username")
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
                                contentDescription = if (showGstPass) "Hide GST Password" else "Show GST Password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_form_gst_password")
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                Text(
                    text = "E-Way Bill Portal Login (Optional)",
                    style = MaterialTheme.typography.labelLarge,
                    color = TealSuccess,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = ewayBillId,
                    onValueChange = { ewayBillId = it },
                    label = { Text("E-Way Bill ID") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_form_eway_id")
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
                                contentDescription = if (showEwbPass) "Hide E-Way Bill Password" else "Show E-Way Bill Password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_form_eway_password")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (clientName.isBlank()) {
                        nameError = "Client Name is required."
                        return@Button
                    }
                    onSave(
                        clientName,
                        tradeName,
                        if (isActive) ClientStatus.ACTIVE else ClientStatus.INACTIVE,
                        gstUsername,
                        gstPassword,
                        ewayBillId,
                        ewayBillPassword
                    )
                },
                modifier = Modifier.testTag("client_form_save_button")
            ) {
                Text(if (initialClient == null) "Add Client" else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
