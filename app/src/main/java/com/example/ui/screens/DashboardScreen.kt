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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ClientModel
import com.example.domain.model.FinancialYearHelper
import com.example.ui.components.AnvikShieldLogo
import com.example.ui.components.AppActionHelpers
import com.example.ui.components.ClientStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.NeutralSlate
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberSoft
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TealBright
import com.example.ui.theme.TealSoftContainer
import com.example.ui.theme.TealSuccess
import com.example.ui.viewmodel.ClientSearchHelper
import com.example.ui.viewmodel.MainViewModel

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onOpenClientProfile: (String) -> Unit,
    onNavigateToClients: () -> Unit,
    onQuickAddClient: () -> Unit
) {
    val context = LocalContext.current
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val allClients by viewModel.allClients.collectAsStateWithLifecycle()
    val selectedFy by viewModel.selectedDashboardFy.collectAsStateWithLifecycle()
    val selectedMonthIndex by viewModel.selectedDashboardMonthIndex.collectAsStateWithLifecycle()

    var quickSearch by remember { mutableStateOf("") }
    var showFyMenu by remember { mutableStateOf(false) }
    var showMonthMenu by remember { mutableStateOf(false) }

    val displayedClients = remember(quickSearch, allClients, metrics.recentClients) {
        if (quickSearch.isBlank()) {
            metrics.recentClients
        } else {
            ClientSearchHelper.filterAndRank(allClients, quickSearch)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        // Branded Navy Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(NavyDeep, NavyPrimary, NavyContainer)
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            AnvikShieldLogo(size = 46.dp)
                            Column {
                                Text(
                                    text = "GST Client Manager",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Compliance Dashboard",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SkyBlueBright
                                )
                            }
                        }
                        Button(
                            onClick = onQuickAddClient,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TealBright,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("dashboard_quick_add_client")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Quick Add Client",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Add Client", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    // Quick Search Client Input inside hero
                    OutlinedTextField(
                        value = quickSearch,
                        onValueChange = { quickSearch = it },
                        placeholder = {
                            Text(
                                "Search by name, trade name, or mobile...",
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search Client",
                                tint = SkyBlueBright
                            )
                        },
                        trailingIcon = {
                            if (quickSearch.isNotEmpty()) {
                                IconButton(
                                    onClick = { quickSearch = "" },
                                    modifier = Modifier.testTag("dashboard_search_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear Search",
                                        tint = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White.copy(alpha = 0.14f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.10f),
                            focusedBorderColor = SkyBlueBright,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = SkyBlueBright
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_search_input")
                    )
                }
            }
        }

        // Client Summary Section (Total, Active, Inactive)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Client Overview",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactClientStatCard(
                        label = "Total Clients",
                        value = metrics.totalClients.toString(),
                        icon = Icons.Filled.Groups,
                        accentColor = NavyPrimary,
                        containerTint = SkyBlueSoft,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("metric_total_clients")
                    )
                    CompactClientStatCard(
                        label = "Active Clients",
                        value = metrics.activeClients.toString(),
                        icon = Icons.Filled.CheckCircle,
                        accentColor = TealSuccess,
                        containerTint = TealSoftContainer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("metric_active_clients")
                    )
                    CompactClientStatCard(
                        label = "Inactive",
                        value = metrics.inactiveClients.toString(),
                        icon = Icons.Filled.PauseCircle,
                        accentColor = NeutralSlate,
                        containerTint = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("metric_inactive_clients")
                    )
                }
            }
        }

        // Filing Period Selector + GSTR-1 & GSTR-3B Cards
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "GST Return Status",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Financial Year Picker
                        Box {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .clickable { showFyMenu = true }
                                    .testTag("dashboard_fy_selector")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "FY $selectedFy",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        Icons.Filled.ArrowDropDown,
                                        contentDescription = "Select Financial Year",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showFyMenu,
                                onDismissRequest = { showFyMenu = false }
                            ) {
                                FinancialYearHelper.availableFinancialYears.forEach { fy ->
                                    DropdownMenuItem(
                                        text = { Text("FY $fy") },
                                        onClick = {
                                            viewModel.selectDashboardFinancialYear(fy)
                                            showFyMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        // Month Picker
                        Box {
                            val monthLabel = selectedMonthIndex?.let {
                                FinancialYearHelper.fiscalMonths[it].shortName
                            } ?: "All"
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .clickable { showMonthMenu = true }
                                    .testTag("dashboard_month_selector")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = monthLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SkyBluePrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        Icons.Filled.ArrowDropDown,
                                        contentDescription = "Select Month",
                                        modifier = Modifier.size(18.dp),
                                        tint = SkyBluePrimary
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showMonthMenu,
                                onDismissRequest = { showMonthMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All Months (FY)") },
                                    onClick = {
                                        viewModel.selectDashboardMonth(null)
                                        showMonthMenu = false
                                    }
                                )
                                FinancialYearHelper.fiscalMonths.forEach { month ->
                                    DropdownMenuItem(
                                        text = { Text(month.fullName) },
                                        onClick = {
                                            viewModel.selectDashboardMonth(month.index)
                                            showMonthMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // GSTR-1 Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReturnMetricCard(
                        title = "GSTR-1 Filed",
                        count = metrics.gstr1Filed,
                        accentColor = TealSuccess,
                        badgeBg = TealSoftContainer,
                        icon = Icons.Filled.TaskAlt,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("metric_gstr1_filed")
                    )
                    ReturnMetricCard(
                        title = "GSTR-1 Pending",
                        count = metrics.gstr1Pending,
                        accentColor = PendingAmber,
                        badgeBg = PendingAmberSoft,
                        icon = Icons.Filled.PendingActions,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("metric_gstr1_pending")
                    )
                }

                // GSTR-3B Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReturnMetricCard(
                        title = "GSTR-3B Filed",
                        count = metrics.gstr3bFiled,
                        accentColor = TealSuccess,
                        badgeBg = TealSoftContainer,
                        icon = Icons.Filled.TaskAlt,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("metric_gstr3b_filed")
                    )
                    ReturnMetricCard(
                        title = "GSTR-3B Pending",
                        count = metrics.gstr3bPending,
                        accentColor = PendingAmber,
                        badgeBg = PendingAmberSoft,
                        icon = Icons.Filled.PendingActions,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("metric_gstr3b_pending")
                    )
                }
            }
        }

        // Recent Clients / Search Results Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 12.dp, top = 22.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (quickSearch.isBlank()) "Recent Clients" else "Search Results (${displayedClients.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(
                    onClick = onNavigateToClients,
                    modifier = Modifier.testTag("dashboard_view_all_clients")
                ) {
                    Text("View All")
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (displayedClients.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Filled.Business,
                        title = if (quickSearch.isBlank()) "No Clients Added Yet" else "No Matching Clients",
                        subtitle = if (quickSearch.isBlank()) {
                            "Add your first GST client to start tracking Monthly or Quarterly GSTR-1 and GSTR-3B returns, direct calls, and notes."
                        } else {
                            "No clients matched \"$quickSearch\"."
                        },
                        actionLabel = if (quickSearch.isBlank()) "Add First Client" else null,
                        onAction = if (quickSearch.isBlank()) onQuickAddClient else null
                    )
                }
            }
        } else {
            items(displayedClients, key = { it.id }) { client ->
                RecentClientRowCard(
                    client = client,
                    onClick = { onOpenClientProfile(client.id) },
                    onCall = { AppActionHelpers.openDialer(context, client.mobileNumber) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactClientStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    containerTint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(containerTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReturnMetricCard(
    title: String,
    count: Int,
    accentColor: Color,
    badgeBg: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = accentColor
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun RecentClientRowCard(
    client: ClientModel,
    onClick: () -> Unit,
    onCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("recent_client_card_${client.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = client.clientName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = client.clientName,
                        style = MaterialTheme.typography.titleSmall,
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilingFrequencyPill(frequency = client.filingFrequency)
                        if (client.mobileNumber.isNotBlank()) {
                            Text(
                                text = client.mobileNumber,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (client.mobileNumber.isNotBlank()) {
                    IconButton(
                        onClick = onCall,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(TealSoftContainer)
                            .testTag("dashboard_call_client_${client.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Call ${client.clientName}",
                            tint = TealSuccess,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                ClientStatusBadge(status = client.status)
            }
        }
    }
}
