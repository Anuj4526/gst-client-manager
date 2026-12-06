package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ClientModel
import com.example.domain.model.ClientStatus
import com.example.domain.model.FilingFrequency
import com.example.domain.model.FilingStatus
import com.example.domain.model.FinancialYearHelper
import com.example.domain.model.GstReturnRecord
import com.example.domain.model.NoteModel
import com.example.domain.model.ReturnType
import com.example.ui.components.AppActionHelpers
import com.example.ui.components.ClientStatusBadge
import com.example.ui.components.FilingStatusPill
import com.example.ui.components.PinSetupDialog
import com.example.ui.components.PinVerificationDialog
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.TealSoftContainer
import com.example.ui.theme.TealSuccess
import com.example.ui.viewmodel.ClientProfileViewModel
import kotlinx.coroutines.launch

private data class ReturnEditTarget(
    val monthIndex: Int,
    val returnType: ReturnType,
    val existing: GstReturnRecord?,
    val authorizedUnlock: Boolean
)

private sealed interface PendingPinAction {
    data class UnlockReturn(
        val monthIndex: Int,
        val returnType: ReturnType,
        val existing: GstReturnRecord
    ) : PendingPinAction

    data class BulkOverwrite(
        val monthIndices: List<Int>,
        val returnTypes: List<ReturnType>,
        val status: FilingStatus,
        val filingDate: String,
        val remarks: String
    ) : PendingPinAction
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientProfileScreen(
    viewModel: ClientProfileViewModel,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val client by viewModel.client.collectAsStateWithLifecycle()
    val selectedFy by viewModel.selectedFinancialYear.collectAsStateWithLifecycle()
    val returnsForYear by viewModel.returnsForYear.collectAsStateWithLifecycle()
    val clientNotes by viewModel.clientNotes.collectAsStateWithLifecycle()
    val securityPrefs by viewModel.securityPrefs.collectAsStateWithLifecycle()
    val syncError by viewModel.syncErrorMessage.collectAsStateWithLifecycle()

    LaunchedEffect(syncError) {
        syncError?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSyncError()
        }
    }

    var showFyDropdown by remember { mutableStateOf(false) }
    var showEditClientDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showBulkFilingDialog by remember { mutableStateOf(false) }
    var returnEditTarget by remember { mutableStateOf<ReturnEditTarget?>(null) }

    var showNoteEditorDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteModel?>(null) }
    var deletingNote by remember { mutableStateOf<NoteModel?>(null) }

    var pendingPinAction by remember { mutableStateOf<PendingPinAction?>(null) }
    var showPinSetupForAction by remember { mutableStateOf(false) }

    val returnsMap = remember(returnsForYear) {
        returnsForYear.associateBy { "${it.monthIndex}_${it.returnType.name}" }
    }

    fun applyBulkSave(
        monthIndices: List<Int>,
        returnTypes: List<ReturnType>,
        status: FilingStatus,
        filingDate: String,
        remarks: String,
        overwriteLocked: Boolean
    ) {
        viewModel.bulkSaveGstReturns(
            monthIndices = monthIndices,
            returnTypes = returnTypes,
            filingStatus = status,
            actualFilingDate = filingDate,
            remarks = remarks,
            overwriteLocked = overwriteLocked
        ) { result ->
            result.fold(
                onSuccess = { count ->
                    scope.launch {
                        val msg = if (count == 0) {
                            "No unlocked returns needed updating."
                        } else {
                            "$count return${if (count == 1) "" else "s"} marked as ${status.label}."
                        }
                        snackbarHostState.showSnackbar(msg)
                    }
                },
                onFailure = { err ->
                    scope.launch {
                        snackbarHostState.showSnackbar(err.message ?: "Bulk update failed.")
                    }
                }
            )
        }
    }

    fun executeAfterPinAuth(action: PendingPinAction) {
        when (action) {
            is PendingPinAction.UnlockReturn -> {
                returnEditTarget = ReturnEditTarget(
                    monthIndex = action.monthIndex,
                    returnType = action.returnType,
                    existing = action.existing,
                    authorizedUnlock = true
                )
            }
            is PendingPinAction.BulkOverwrite -> {
                applyBulkSave(
                    monthIndices = action.monthIndices,
                    returnTypes = action.returnTypes,
                    status = action.status,
                    filingDate = action.filingDate,
                    remarks = action.remarks,
                    overwriteLocked = true
                )
            }
        }
    }

    fun handleReturnTileTap(monthIndex: Int, returnType: ReturnType) {
        val existing = returnsMap["${monthIndex}_${returnType.name}"]
        if (existing != null && existing.isLocked) {
            if (securityPrefs.isPinConfigured) {
                pendingPinAction = PendingPinAction.UnlockReturn(monthIndex, returnType, existing)
            } else {
                pendingPinAction = PendingPinAction.UnlockReturn(monthIndex, returnType, existing)
                showPinSetupForAction = true
            }
        } else {
            returnEditTarget = ReturnEditTarget(
                monthIndex = monthIndex,
                returnType = returnType,
                existing = existing,
                authorizedUnlock = false
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = client?.clientName ?: "Client Profile",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("profile_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    if (client != null) {
                        IconButton(
                            onClick = { showEditClientDialog = true },
                            modifier = Modifier.testTag("profile_edit_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Client", tint = Color.White)
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("profile_delete_button")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete Client", tint = Color.White)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        val currentClient = client
        if (currentClient == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Loading client profile...")
            }
            return@Scaffold
        }

        val isQuarterly = currentClient.filingFrequency == FilingFrequency.QUARTERLY
        val totalPeriods = if (isQuarterly) 4 else 12

        val relevantReturns = remember(returnsForYear, isQuarterly) {
            if (isQuarterly) {
                returnsForYear.filter { it.monthIndex in FinancialYearHelper.quarterEndMonthIndices }
            } else {
                returnsForYear
            }
        }
        val gstr1FiledCount = relevantReturns.count {
            it.returnType == ReturnType.GSTR_1 && it.filingStatus == FilingStatus.FILED
        }
        val gstr3bFiledCount = relevantReturns.count {
            it.returnType == ReturnType.GSTR_3B && it.filingStatus == FilingStatus.FILED
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Client Summary Card (Name, Trade Name, Filing Frequency, Mobile + Direct Call, Active Status)
            item {
                ClientSummaryCard(
                    client = currentClient,
                    onCallClient = {
                        AppActionHelpers.openDialer(context, currentClient.mobileNumber)
                    },
                    onAddMobileClick = { showEditClientDialog = true },
                    onToggleStatus = { viewModel.toggleStatus(currentClient.status) }
                )
            }

            // Per-Client Notes & Narration Card (Bill amendments, next-month reminders, etc.)
            item {
                ClientNotesNarrationCard(
                    notes = clientNotes,
                    onAddNote = {
                        editingNote = null
                        showNoteEditorDialog = true
                    },
                    onEditNote = { note ->
                        editingNote = note
                        showNoteEditorDialog = true
                    },
                    onDeleteNote = { note ->
                        deletingNote = note
                    }
                )
            }

            // GST RETURN TRACKER Header (Adapts dynamically to Monthly or Quarterly)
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isQuarterly) {
                                        "QUARTERLY GST RETURN TRACKER"
                                    } else {
                                        "MONTHLY GST RETURN TRACKER"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isQuarterly) {
                                        "QRMP client • Use Bulk Tick for quarters or tap ✓ to quick-file"
                                    } else {
                                        "Use Bulk Tick for multiple months or tap ✓ to quick-file"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                OutlinedButton(
                                    onClick = { showFyDropdown = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("profile_fy_selector")
                                ) {
                                    Text("FY $selectedFy", fontWeight = FontWeight.SemiBold)
                                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select Financial Year")
                                }
                                DropdownMenu(
                                    expanded = showFyDropdown,
                                    onDismissRequest = { showFyDropdown = false }
                                ) {
                                    FinancialYearHelper.availableFinancialYears.forEach { fy ->
                                        DropdownMenuItem(
                                            text = { Text("Financial Year $fy") },
                                            onClick = {
                                                viewModel.selectFinancialYear(fy)
                                                showFyDropdown = false
                                            }
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { showBulkFilingDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TealSuccess,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("profile_bulk_tick_button")
                            ) {
                                Icon(
                                    Icons.Filled.DoneAll,
                                    contentDescription = "Bulk Tick",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Bulk Tick", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("GSTR-1 (FY $selectedFy)", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        text = "$gstr1FiledCount / $totalPeriods Filed",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TealSuccess
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("GSTR-3B (FY $selectedFy)", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        text = "$gstr3bFiledCount / $totalPeriods Filed",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = SkyBluePrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Dynamic Return Rows: Quarterly (Q1..Q4) OR Monthly (April..March)
            if (isQuarterly) {
                items(FinancialYearHelper.fiscalQuarters, key = { it.endMonthIndex }) { quarter ->
                    val gstr1 = returnsMap["${quarter.endMonthIndex}_${ReturnType.GSTR_1.name}"]
                    val gstr3b = returnsMap["${quarter.endMonthIndex}_${ReturnType.GSTR_3B.name}"]
                    PeriodReturnCard(
                        periodTitle = FinancialYearHelper.quarterPeriodLabel(selectedFy, quarter),
                        periodSubtitle = "Quarterly • FY $selectedFy",
                        monthIndex = quarter.endMonthIndex,
                        gstr1 = gstr1,
                        gstr3b = gstr3b,
                        onClickGstr1 = { handleReturnTileTap(quarter.endMonthIndex, ReturnType.GSTR_1) },
                        onClickGstr3b = { handleReturnTileTap(quarter.endMonthIndex, ReturnType.GSTR_3B) },
                        onQuickFileGstr1 = {
                            viewModel.quickMarkReturnFiled(quarter.endMonthIndex, ReturnType.GSTR_1) { result ->
                                result.onSuccess {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("GSTR-1 (${quarter.code}) marked Filed.")
                                    }
                                }
                            }
                        },
                        onQuickFileGstr3b = {
                            viewModel.quickMarkReturnFiled(quarter.endMonthIndex, ReturnType.GSTR_3B) { result ->
                                result.onSuccess {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("GSTR-3B (${quarter.code}) marked Filed.")
                                    }
                                }
                            }
                        }
                    )
                }
            } else {
                items(FinancialYearHelper.fiscalMonths, key = { it.index }) { month ->
                    val gstr1 = returnsMap["${month.index}_${ReturnType.GSTR_1.name}"]
                    val gstr3b = returnsMap["${month.index}_${ReturnType.GSTR_3B.name}"]
                    PeriodReturnCard(
                        periodTitle = FinancialYearHelper.taxPeriodLabel(selectedFy, month.index),
                        periodSubtitle = "FY $selectedFy",
                        monthIndex = month.index,
                        gstr1 = gstr1,
                        gstr3b = gstr3b,
                        onClickGstr1 = { handleReturnTileTap(month.index, ReturnType.GSTR_1) },
                        onClickGstr3b = { handleReturnTileTap(month.index, ReturnType.GSTR_3B) },
                        onQuickFileGstr1 = {
                            viewModel.quickMarkReturnFiled(month.index, ReturnType.GSTR_1) { result ->
                                result.onSuccess {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("GSTR-1 (${month.shortName}) marked Filed.")
                                    }
                                }
                            }
                        },
                        onQuickFileGstr3b = {
                            viewModel.quickMarkReturnFiled(month.index, ReturnType.GSTR_3B) { result ->
                                result.onSuccess {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("GSTR-3B (${month.shortName}) marked Filed.")
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    // Dialogs
    client?.let { currentClient ->
        if (showEditClientDialog) {
            AddEditClientDialog(
                initialClient = currentClient,
                onDismiss = { showEditClientDialog = false },
                onSave = { name, tradeName, status, mobileNumber, filingFrequency ->
                    viewModel.updateClientDetails(
                        clientName = name,
                        tradeName = tradeName,
                        status = status,
                        mobileNumber = mobileNumber,
                        filingFrequency = filingFrequency
                    ) {
                        showEditClientDialog = false
                    }
                }
            )
        }

        if (showNoteEditorDialog) {
            ClientNoteEditorDialog(
                clientName = currentClient.clientName,
                initialNote = editingNote,
                onDismiss = {
                    showNoteEditorDialog = false
                    editingNote = null
                },
                onSave = { title, description ->
                    val isNew = editingNote == null
                    viewModel.saveClientNote(
                        id = editingNote?.id ?: "",
                        title = title,
                        description = description
                    ) {
                        showNoteEditorDialog = false
                        editingNote = null
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (isNew) "Note / narration saved." else "Note / narration updated."
                            )
                        }
                    }
                }
            )
        }

        deletingNote?.let { targetNote ->
            AlertDialog(
                onDismissRequest = { deletingNote = null },
                title = { Text("Delete Note?") },
                text = { Text("Delete \"${targetNote.title}\" from ${currentClient.clientName}'s notes?") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteClientNote(targetNote.id)
                            deletingNote = null
                            scope.launch { snackbarHostState.showSnackbar("Note deleted.") }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                    ) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { deletingNote = null }) { Text("Cancel") }
                }
            )
        }

        if (showBulkFilingDialog) {
            BulkFilingStatusDialog(
                clientName = currentClient.clientName,
                financialYear = selectedFy,
                filingFrequency = currentClient.filingFrequency,
                onDismiss = { showBulkFilingDialog = false },
                onApply = { months, types, status, filingDate, remarks, overwriteLocked ->
                    showBulkFilingDialog = false
                    val hasLockedTarget = overwriteLocked && months.any { m ->
                        types.any { t -> returnsMap["${m}_${t.name}"]?.isLocked == true }
                    }
                    if (hasLockedTarget && securityPrefs.requirePinForReturnUnlock) {
                        if (securityPrefs.isPinConfigured) {
                            pendingPinAction = PendingPinAction.BulkOverwrite(
                                monthIndices = months,
                                returnTypes = types,
                                status = status,
                                filingDate = filingDate,
                                remarks = remarks
                            )
                        } else {
                            pendingPinAction = PendingPinAction.BulkOverwrite(
                                monthIndices = months,
                                returnTypes = types,
                                status = status,
                                filingDate = filingDate,
                                remarks = remarks
                            )
                            showPinSetupForAction = true
                        }
                    } else {
                        applyBulkSave(
                            monthIndices = months,
                            returnTypes = types,
                            status = status,
                            filingDate = filingDate,
                            remarks = remarks,
                            overwriteLocked = overwriteLocked
                        )
                    }
                }
            )
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Delete ${currentClient.clientName}?") },
                text = {
                    Text("This permanently deletes this client and all return records. To keep historical filings, switch the client to Inactive instead.")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteClient {
                                showDeleteConfirm = false
                                onNavigateBack()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                    ) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
                }
            )
        }
    }

    // PIN Setup prompt if unlocking a filed return before user configured a PIN
    if (showPinSetupForAction && pendingPinAction != null) {
        PinSetupDialog(
            title = "Set Security PIN to Unlock",
            subtitle = "Filed returns are locked to prevent accidental changes. Set your personal 4-6 digit Security PIN once to authorize unlocking filed returns.",
            onConfirmPin = { newPin ->
                viewModel.setupPin(newPin) {
                    showPinSetupForAction = false
                    val action = pendingPinAction
                    pendingPinAction = null
                    if (action != null) {
                        executeAfterPinAuth(action)
                    }
                }
            },
            onDismiss = {
                showPinSetupForAction = false
                pendingPinAction = null
            }
        )
    } else if (pendingPinAction != null) {
        val action = pendingPinAction!!
        val freq = client?.filingFrequency ?: FilingFrequency.MONTHLY
        val (title, subtitle) = when (action) {
            is PendingPinAction.UnlockReturn -> "Unlock Filed ${action.returnType.displayName}" to
                "This return for ${FinancialYearHelper.taxPeriodLabel(selectedFy, action.monthIndex, freq)} is locked. Enter your Security PIN to authorize editing."
            is PendingPinAction.BulkOverwrite -> "Verify Security PIN" to
                "Enter your Security PIN to overwrite locked filed returns."
        }
        PinVerificationDialog(
            title = title,
            subtitle = subtitle,
            onVerify = { pin, callback -> viewModel.verifyPin(pin, callback) },
            onSuccess = {
                pendingPinAction = null
                executeAfterPinAuth(action)
            },
            onDismiss = { pendingPinAction = null }
        )
    }

    returnEditTarget?.let { target ->
        val freq = client?.filingFrequency ?: FilingFrequency.MONTHLY
        ReturnEditorDialog(
            financialYear = selectedFy,
            monthIndex = target.monthIndex,
            returnType = target.returnType,
            filingFrequency = freq,
            existingRecord = target.existing,
            wasUnlockedViaPin = target.authorizedUnlock,
            onDismiss = { returnEditTarget = null },
            onSave = { status, filingDate, remarks ->
                viewModel.saveGstReturn(
                    monthIndex = target.monthIndex,
                    returnType = target.returnType,
                    filingStatus = status,
                    actualFilingDate = filingDate,
                    remarks = remarks,
                    authorizedUnlock = target.authorizedUnlock
                ) { result ->
                    result.fold(
                        onSuccess = {
                            returnEditTarget = null
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    "${target.returnType.displayName} updated (${status.label})."
                                )
                            }
                        },
                        onFailure = { err ->
                            scope.launch {
                                snackbarHostState.showSnackbar(err.message ?: "Failed to update return.")
                            }
                        }
                    )
                }
            }
        )
    }
}

@Composable
private fun ClientSummaryCard(
    client: ClientModel,
    onCallClient: () -> Unit,
    onAddMobileClick: () -> Unit,
    onToggleStatus: () -> Unit
) {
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
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = client.clientName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (client.tradeName.isNotBlank()) {
                        Text(
                            text = client.tradeName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilingFrequencyPill(frequency = client.filingFrequency)
                    }
                }
                Spacer(Modifier.width(8.dp))
                ClientStatusBadge(status = client.status)
            }

            HorizontalDivider()

            // Client Contact & Direct Call Row
            if (client.mobileNumber.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TealSoftContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, TealSuccess.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = null,
                                tint = TealSuccess,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Client Mobile",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = client.mobileNumber,
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Button(
                            onClick = onCallClient,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TealSuccess,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("profile_call_client_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = "Call Client",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Call", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onAddMobileClick)
                        .testTag("profile_add_mobile_prompt")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "No mobile number saved",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "+ Add Number",
                            style = MaterialTheme.typography.labelMedium,
                            color = SkyBluePrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Client Active Status", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (client.status == ClientStatus.ACTIVE) {
                            "Included in pending compliance tracking"
                        } else {
                            "Inactive • All historical returns preserved"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = client.status == ClientStatus.ACTIVE,
                    onCheckedChange = { onToggleStatus() },
                    modifier = Modifier.testTag("profile_status_switch")
                )
            }
        }
    }
}

@Composable
private fun ClientNotesNarrationCard(
    notes: List<NoteModel>,
    onAddNote: () -> Unit,
    onEditNote: (NoteModel) -> Unit,
    onDeleteNote: (NoteModel) -> Unit
) {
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
                        imageVector = Icons.Filled.EditNote,
                        contentDescription = null,
                        tint = SkyBluePrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "NOTES & NARRATION (${notes.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = SkyBluePrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Bill amendments, next-month reminders & follow-ups",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onAddNote,
                    modifier = Modifier.testTag("profile_add_note_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add Note",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Add Note")
                }
            }

            if (notes.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onAddNote)
                ) {
                    Text(
                        text = "No notes or narrations yet. Tap \"+ Add Note\" to record monthly bill amendments or next-month actions for this client.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    notes.forEach { note ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditNote(note) }
                                .testTag("profile_note_item_${note.id}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onEditNote(note) },
                                            modifier = Modifier.testTag("profile_edit_note_${note.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Edit Note",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteNote(note) },
                                            modifier = Modifier.testTag("profile_delete_note_${note.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Delete Note",
                                                tint = DangerRed,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                if (note.description.isNotBlank()) {
                                    Text(
                                        text = note.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "Updated ${FinancialYearHelper.formatDateTime(note.updatedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodReturnCard(
    periodTitle: String,
    periodSubtitle: String,
    monthIndex: Int,
    gstr1: GstReturnRecord?,
    gstr3b: GstReturnRecord?,
    onClickGstr1: () -> Unit,
    onClickGstr3b: () -> Unit,
    onQuickFileGstr1: () -> Unit,
    onQuickFileGstr3b: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = periodTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = periodSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleReturnTile(
                    returnType = ReturnType.GSTR_1,
                    record = gstr1,
                    onClick = onClickGstr1,
                    onQuickFile = onQuickFileGstr1,
                    quickFileTag = "quick_file_${monthIndex}_gstr1",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("return_tile_${monthIndex}_gstr1")
                )
                SingleReturnTile(
                    returnType = ReturnType.GSTR_3B,
                    record = gstr3b,
                    onClick = onClickGstr3b,
                    onQuickFile = onQuickFileGstr3b,
                    quickFileTag = "quick_file_${monthIndex}_gstr3b",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("return_tile_${monthIndex}_gstr3b")
                )
            }
        }
    }
}

@Composable
private fun SingleReturnTile(
    returnType: ReturnType,
    record: GstReturnRecord?,
    onClick: () -> Unit,
    onQuickFile: () -> Unit,
    quickFileTag: String,
    modifier: Modifier = Modifier
) {
    val status = record?.filingStatus ?: FilingStatus.PENDING
    val isLocked = record?.isLocked == true

    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(
            width = 1.dp,
            color = when (status) {
                FilingStatus.FILED -> TealSuccess.copy(alpha = 0.45f)
                FilingStatus.PENDING -> PendingAmber.copy(alpha = 0.35f)
                FilingStatus.NOT_APPLICABLE -> MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = returnType.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (isLocked) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Locked",
                        tint = TealSuccess,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            FilingStatusPill(status = status, isLocked = false)

            if (status == FilingStatus.FILED && !record?.actualFilingDate.isNullOrBlank()) {
                Text(
                    text = "Filed: ${FinancialYearHelper.formatDisplayDate(record!!.actualFilingDate)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (status == FilingStatus.PENDING) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TealSoftContainer,
                    border = BorderStroke(1.dp, TealSuccess.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onQuickFile)
                        .testTag(quickFileTag)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Quick Mark Filed",
                            tint = TealSuccess,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Tick Filed",
                            style = MaterialTheme.typography.labelSmall,
                            color = TealSuccess,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Text(
                    text = "Not required",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!record?.remarks.isNullOrBlank()) {
                Text(
                    text = record!!.remarks,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
