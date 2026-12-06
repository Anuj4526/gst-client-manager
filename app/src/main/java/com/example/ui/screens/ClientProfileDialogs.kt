package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.FilingFrequency
import com.example.domain.model.FilingStatus
import com.example.domain.model.FinancialYearHelper
import com.example.domain.model.GstReturnRecord
import com.example.domain.model.NoteModel
import com.example.domain.model.ReturnType
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.TealSoftContainer
import com.example.ui.theme.TealSuccess

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReturnEditorDialog(
    financialYear: String,
    monthIndex: Int,
    returnType: ReturnType,
    filingFrequency: FilingFrequency = FilingFrequency.MONTHLY,
    existingRecord: GstReturnRecord?,
    wasUnlockedViaPin: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        status: FilingStatus,
        actualFilingDate: String,
        remarks: String
    ) -> Unit
) {
    val taxPeriod = FinancialYearHelper.taxPeriodLabel(financialYear, monthIndex, filingFrequency)
    var selectedStatus by remember {
        mutableStateOf(existingRecord?.filingStatus ?: FilingStatus.PENDING)
    }
    var actualFilingDate by remember {
        mutableStateOf(existingRecord?.actualFilingDate ?: "")
    }
    var remarks by remember {
        mutableStateOf(existingRecord?.remarks ?: "")
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "${returnType.displayName}  •  $taxPeriod",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "FY $financialYear  •  ${filingFrequency.label} Return Record",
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (wasUnlockedViaPin) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.LockOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Authorized unlock active. You can now edit this return.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                // Tax Period display (read-only)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Tax Period",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = taxPeriod,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Filing Status chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Filing Status",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilingStatus.entries.forEach { status ->
                            FilterChip(
                                selected = selectedStatus == status,
                                onClick = {
                                    selectedStatus = status
                                    errorMessage = null
                                    if (status == FilingStatus.FILED && actualFilingDate.isBlank()) {
                                        actualFilingDate = FinancialYearHelper.formatIsoDate(System.currentTimeMillis())
                                    }
                                },
                                label = {
                                    Text(
                                        text = if (status == FilingStatus.NOT_APPLICABLE) "N/A" else status.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                modifier = Modifier.testTag("return_status_chip_${status.name.lowercase()}")
                            )
                        }
                    }
                }

                // Actual Filing Date (mandatory when Filed)
                if (selectedStatus == FilingStatus.FILED) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Actual Filing Date *",
                            style = MaterialTheme.typography.labelLarge
                        )
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("return_filing_date_picker_btn")
                        ) {
                            Icon(
                                Icons.Filled.CalendarMonth,
                                contentDescription = "Select Actual Filing Date",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (actualFilingDate.isBlank()) {
                                    "Select Actual Filing Date"
                                } else {
                                    "${FinancialYearHelper.formatDisplayDate(actualFilingDate)} ($actualFilingDate)"
                                }
                            )
                        }
                        Text(
                            text = "Marking this return as Filed will automatically lock it against accidental edits.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TealSuccess
                        )
                    }
                }

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks (Optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("return_remarks_input")
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerRed
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedStatus == FilingStatus.FILED && actualFilingDate.isBlank()) {
                        errorMessage = "Actual Filing Date is mandatory when marking as Filed."
                        return@Button
                    }
                    onSave(selectedStatus, actualFilingDate, remarks)
                },
                modifier = Modifier.testTag("return_save_button")
            ) {
                Text(if (selectedStatus == FilingStatus.FILED) "Save & Lock" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            actualFilingDate = FinancialYearHelper.formatIsoDate(millis)
                            errorMessage = null
                        }
                        showDatePicker = false
                    }
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BulkFilingStatusDialog(
    clientName: String,
    financialYear: String,
    filingFrequency: FilingFrequency = FilingFrequency.MONTHLY,
    onDismiss: () -> Unit,
    onApply: (
        monthIndices: List<Int>,
        returnTypes: List<ReturnType>,
        status: FilingStatus,
        filingDate: String,
        remarks: String,
        overwriteLocked: Boolean
    ) -> Unit
) {
    val isQuarterly = filingFrequency == FilingFrequency.QUARTERLY

    val prevPeriodIndices = remember(financialYear, filingFrequency) {
        if (isQuarterly) {
            FinancialYearHelper.previousQuarterEndIndicesFor(financialYear)
        } else {
            FinancialYearHelper.previousMonthsIndicesFor(financialYear)
        }
    }
    val prevRangeLabel = remember(prevPeriodIndices, isQuarterly) {
        if (isQuarterly) {
            val firstQ = FinancialYearHelper.quarterForEndMonthIndex(prevPeriodIndices.first())?.code ?: "Q1"
            val lastQ = FinancialYearHelper.quarterForEndMonthIndex(prevPeriodIndices.last())?.code ?: "Q1"
            if (firstQ == lastQ) firstQ else "$firstQ – $lastQ"
        } else {
            val first = FinancialYearHelper.fiscalMonths[prevPeriodIndices.first()].shortName
            val last = FinancialYearHelper.fiscalMonths[prevPeriodIndices.last()].shortName
            if (first == last) first else "$first – $last"
        }
    }

    var selectedMonths by remember(financialYear, filingFrequency) {
        mutableStateOf(prevPeriodIndices.toSet())
    }
    // 0 = Both, 1 = GSTR-1 Only, 2 = GSTR-3B Only
    var returnTypeSelection by remember { mutableStateOf(0) }
    var selectedStatus by remember { mutableStateOf(FilingStatus.FILED) }
    var filingDate by remember {
        mutableStateOf(FinancialYearHelper.formatIsoDate(System.currentTimeMillis()))
    }
    var remarks by remember { mutableStateOf("") }
    var overwriteLocked by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val selectedReturnTypes = when (returnTypeSelection) {
        1 -> listOf(ReturnType.GSTR_1)
        2 -> listOf(ReturnType.GSTR_3B)
        else -> listOf(ReturnType.GSTR_1, ReturnType.GSTR_3B)
    }
    val totalUpdates = selectedMonths.size * selectedReturnTypes.size

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.DoneAll,
                contentDescription = "Bulk Tick",
                tint = TealSuccess
            )
        },
        title = {
            Column {
                Text(
                    text = if (isQuarterly) "Bulk Tick Quarterly Returns" else "Bulk Tick Filing Status",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "$clientName  •  FY $financialYear  •  ${filingFrequency.label}",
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Return Type selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "1. Select Return Type",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val typeOptions = listOf(
                            0 to "Both (1 & 3B)",
                            1 to "GSTR-1 Only",
                            2 to "GSTR-3B Only"
                        )
                        typeOptions.forEach { (idx, label) ->
                            FilterChip(
                                selected = returnTypeSelection == idx,
                                onClick = { returnTypeSelection = idx },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("bulk_return_type_$idx")
                            )
                        }
                    }
                }

                // Filing Status selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "2. Set Filing Status",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilingStatus.entries.forEach { status ->
                            FilterChip(
                                selected = selectedStatus == status,
                                onClick = {
                                    selectedStatus = status
                                    errorMessage = null
                                },
                                label = {
                                    Text(
                                        text = if (status == FilingStatus.NOT_APPLICABLE) "N/A" else status.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                modifier = Modifier.testTag("bulk_status_${status.name.lowercase()}")
                            )
                        }
                    }
                }

                // Filing Date (only when Filed)
                if (selectedStatus == FilingStatus.FILED) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bulk_filing_date_btn")
                    ) {
                        Icon(
                            Icons.Filled.CalendarMonth,
                            contentDescription = "Select Filing Date",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Filing Date: ${FinancialYearHelper.formatDisplayDate(filingDate)}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Quick Period Presets & Grid
                if (isQuarterly) {
                    val allQuarterIndices = FinancialYearHelper.quarterEndMonthIndices.toSet()
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "3. Select Quarters (${selectedMonths.size}/4)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            QuickSelectPill(
                                label = "Prev ($prevRangeLabel)",
                                selected = selectedMonths == prevPeriodIndices.toSet(),
                                onClick = {
                                    selectedMonths = prevPeriodIndices.toSet()
                                    errorMessage = null
                                },
                                tag = "bulk_preset_prev"
                            )
                            QuickSelectPill(
                                label = "All 4 Quarters",
                                selected = selectedMonths == allQuarterIndices,
                                onClick = {
                                    selectedMonths = allQuarterIndices
                                    errorMessage = null
                                },
                                tag = "bulk_preset_all"
                            )
                            QuickSelectPill(
                                label = "Clear",
                                selected = selectedMonths.isEmpty(),
                                onClick = { selectedMonths = emptySet() },
                                tag = "bulk_preset_clear"
                            )
                        }

                        // 2x2 Quarter Grid
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FinancialYearHelper.fiscalQuarters.chunked(2).forEach { rowQuarters ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowQuarters.forEach { quarter ->
                                        val isSelected = quarter.endMonthIndex in selectedMonths
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) TealSoftContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = if (isSelected) TealSuccess else MaterialTheme.colorScheme.outline
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    selectedMonths = if (isSelected) {
                                                        selectedMonths - quarter.endMonthIndex
                                                    } else {
                                                        selectedMonths + quarter.endMonthIndex
                                                    }
                                                    errorMessage = null
                                                }
                                                .testTag("bulk_quarter_${quarter.quarterNumber}")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    if (isSelected) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Check,
                                                            contentDescription = null,
                                                            tint = TealSuccess,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                    }
                                                    Text(
                                                        text = quarter.code,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = if (isSelected) TealSuccess else MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Text(
                                                    text = quarter.shortRange,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSelected) TealSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "3. Select Months (${selectedMonths.size}/12)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            QuickSelectPill(
                                label = "Prev ($prevRangeLabel)",
                                selected = selectedMonths == prevPeriodIndices.toSet(),
                                onClick = {
                                    selectedMonths = prevPeriodIndices.toSet()
                                    errorMessage = null
                                },
                                tag = "bulk_preset_prev"
                            )
                            QuickSelectPill(
                                label = "All 12",
                                selected = selectedMonths.size == 12,
                                onClick = {
                                    selectedMonths = (0..11).toSet()
                                    errorMessage = null
                                },
                                tag = "bulk_preset_all"
                            )
                            QuickSelectPill(
                                label = "Q1 (Apr-Jun)",
                                selected = selectedMonths == setOf(0, 1, 2),
                                onClick = {
                                    selectedMonths = setOf(0, 1, 2)
                                    errorMessage = null
                                },
                                tag = "bulk_preset_q1"
                            )
                            QuickSelectPill(
                                label = "Q2 (Jul-Sep)",
                                selected = selectedMonths == setOf(3, 4, 5),
                                onClick = {
                                    selectedMonths = setOf(3, 4, 5)
                                    errorMessage = null
                                },
                                tag = "bulk_preset_q2"
                            )
                            QuickSelectPill(
                                label = "Q3 (Oct-Dec)",
                                selected = selectedMonths == setOf(6, 7, 8),
                                onClick = {
                                    selectedMonths = setOf(6, 7, 8)
                                    errorMessage = null
                                },
                                tag = "bulk_preset_q3"
                            )
                            QuickSelectPill(
                                label = "Clear",
                                selected = selectedMonths.isEmpty(),
                                onClick = { selectedMonths = emptySet() },
                                tag = "bulk_preset_clear"
                            )
                        }

                        // 4x3 Month Grid
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FinancialYearHelper.fiscalMonths.chunked(3).forEach { rowMonths ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowMonths.forEach { month ->
                                        val isSelected = month.index in selectedMonths
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) TealSoftContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = if (isSelected) TealSuccess else MaterialTheme.colorScheme.outline
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    selectedMonths = if (isSelected) {
                                                        selectedMonths - month.index
                                                    } else {
                                                        selectedMonths + month.index
                                                    }
                                                    errorMessage = null
                                                }
                                                .testTag("bulk_month_${month.index}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Check,
                                                        contentDescription = null,
                                                        tint = TealSuccess,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = month.shortName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (isSelected) TealSuccess else MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Remarks (optional)
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks (Optional)") },
                    placeholder = {
                        Text(if (isQuarterly) "e.g., Previous quarters updated" else "e.g., Previous months updated")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bulk_remarks_input")
                )

                // Overwrite locked toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { overwriteLocked = !overwriteLocked },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = overwriteLocked,
                        onCheckedChange = { overwriteLocked = it },
                        modifier = Modifier.testTag("bulk_overwrite_checkbox")
                    )
                    Text(
                        text = "Also overwrite already Filed (locked) returns",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerRed
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedMonths.isEmpty()) {
                        errorMessage = if (isQuarterly) {
                            "Please select at least one quarter."
                        } else {
                            "Please select at least one month."
                        }
                        return@Button
                    }
                    onApply(
                        selectedMonths.sorted(),
                        selectedReturnTypes,
                        selectedStatus,
                        filingDate,
                        remarks,
                        overwriteLocked
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TealSuccess,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("bulk_apply_button")
            ) {
                Text(
                    if (totalUpdates > 0) {
                        "Apply ($totalUpdates)"
                    } else {
                        "Apply"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            filingDate = FinancialYearHelper.formatIsoDate(millis)
                        }
                        showDatePicker = false
                    }
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun QuickSelectPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = SkyBluePrimary.copy(alpha = 0.16f),
            selectedLabelColor = SkyBluePrimary
        ),
        modifier = Modifier.testTag(tag)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClientNoteEditorDialog(
    clientName: String,
    initialNote: NoteModel?,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String) -> Unit
) {
    var title by remember { mutableStateOf(initialNote?.title ?: "") }
    var description by remember { mutableStateOf(initialNote?.description ?: "") }
    var titleError by remember { mutableStateOf<String?>(null) }

    val quickTags = listOf(
        "Bill Amendment",
        "Next Month Action",
        "ITC / Mismatch",
        "Follow-up"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (initialNote == null) "Add Note / Narration" else "Edit Note / Narration",
                    style = MaterialTheme.typography.titleLarge
                )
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
                    text = "Quick Topic",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickTags.forEach { tag ->
                        FilterChip(
                            selected = title.equals(tag, ignoreCase = true),
                            onClick = {
                                title = tag
                                titleError = null
                            },
                            label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("client_note_tag_${tag.lowercase().replace(" ", "_")}")
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        titleError = null
                    },
                    label = { Text("Note / Narration Title *") },
                    placeholder = { Text("e.g., Nov Bill Amendment / Next Month Reminder") },
                    singleLine = true,
                    isError = titleError != null,
                    supportingText = titleError?.let { { Text(it, color = DangerRed) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_note_title_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Narration / Details") },
                    placeholder = { Text("Write bill amendment details, invoice number, or next-month action to remember...") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_note_description_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalTitle = title.trim().ifBlank {
                        if (description.isNotBlank()) "Client Narration" else ""
                    }
                    if (finalTitle.isBlank()) {
                        titleError = "Enter a title or narration details."
                        return@Button
                    }
                    onSave(finalTitle, description.trim())
                },
                modifier = Modifier.testTag("client_note_save_button")
            ) {
                Text(if (initialNote == null) "Save Note" else "Update Note")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
