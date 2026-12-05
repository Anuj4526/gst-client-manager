package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.AppContainer
import com.example.domain.model.PortalType
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.ClientProfileScreen
import com.example.ui.screens.ClientsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.PortalBrowserScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.BackupViewModel
import com.example.ui.viewmodel.ClientProfileViewModel
import com.example.ui.viewmodel.MainViewModel

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val CLIENTS = "clients"
    const val NOTES = "notes"
    const val BACKUP = "backup"
    const val SETTINGS = "settings"
    const val CLIENT_PROFILE = "client_profile/{clientId}"
    const val PORTAL_BROWSER = "portal_browser/{clientId}/{portalType}"
    const val ABOUT = "about"
    const val PRIVACY_POLICY = "privacy_policy"

    fun clientProfile(clientId: String): String = "client_profile/$clientId"
    fun portalBrowser(clientId: String, portalType: PortalType): String =
        "portal_browser/$clientId/${portalType.name}"
}

private data class MainNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    MainNavTab(AppRoutes.DASHBOARD, "Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    MainNavTab(AppRoutes.CLIENTS, "Clients", Icons.Filled.Groups, Icons.Outlined.Groups),
    MainNavTab(AppRoutes.NOTES, "Notes", Icons.Filled.Description, Icons.Outlined.Description),
    MainNavTab(AppRoutes.BACKUP, "Backup", Icons.Filled.SaveAlt, Icons.Outlined.SaveAlt),
    MainNavTab(AppRoutes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun GstManagerNavRoot(
    appContainer: AppContainer,
    mainViewModel: MainViewModel,
    userUid: String,
    userDisplayName: String,
    userEmail: String,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val backupViewModel: BackupViewModel = viewModel(
        key = "backup_$userUid",
        factory = BackupViewModel.Factory(appContainer)
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showMainChrome = currentRoute in mainTabs.map { it.route }

    var pendingOpenAddClient by remember { mutableStateOf(false) }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showMainChrome && !useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showMainChrome && useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.DASHBOARD
                    ) {
                        composable(AppRoutes.DASHBOARD) {
                            DashboardScreen(
                                viewModel = mainViewModel,
                                onOpenClientProfile = { clientId ->
                                    navController.navigate(AppRoutes.clientProfile(clientId))
                                },
                                onNavigateToClients = { navigateTopTab(AppRoutes.CLIENTS) },
                                onQuickAddClient = {
                                    pendingOpenAddClient = true
                                    navigateTopTab(AppRoutes.CLIENTS)
                                }
                            )
                        }

                        composable(AppRoutes.CLIENTS) {
                            ClientsScreen(
                                viewModel = mainViewModel,
                                openAddDialogImmediately = pendingOpenAddClient,
                                onConsumeAddDialogTrigger = { pendingOpenAddClient = false },
                                onOpenClientProfile = { clientId ->
                                    navController.navigate(AppRoutes.clientProfile(clientId))
                                }
                            )
                        }

                        composable(AppRoutes.NOTES) {
                            NotesScreen(viewModel = mainViewModel)
                        }

                        composable(AppRoutes.BACKUP) {
                            BackupScreen(viewModel = backupViewModel)
                        }

                        composable(AppRoutes.SETTINGS) {
                            SettingsScreen(
                                viewModel = mainViewModel,
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                onSignOut = onSignOut,
                                onNavigateToBackup = { navigateTopTab(AppRoutes.BACKUP) },
                                onNavigateToAbout = { navController.navigate(AppRoutes.ABOUT) },
                                onNavigateToPrivacyPolicy = { navController.navigate(AppRoutes.PRIVACY_POLICY) }
                            )
                        }

                        composable(
                            route = AppRoutes.CLIENT_PROFILE,
                            arguments = listOf(navArgument("clientId") { type = NavType.StringType })
                        ) { entry ->
                            val clientId = entry.arguments?.getString("clientId").orEmpty()
                            val profileVm: ClientProfileViewModel = viewModel(
                                key = "client_profile_${userUid}_$clientId",
                                factory = ClientProfileViewModel.Factory(clientId, appContainer)
                            )
                            ClientProfileScreen(
                                viewModel = profileVm,
                                onOpenPortalBrowser = { portalType ->
                                    navController.navigate(AppRoutes.portalBrowser(clientId, portalType))
                                },
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = AppRoutes.PORTAL_BROWSER,
                            arguments = listOf(
                                navArgument("clientId") { type = NavType.StringType },
                                navArgument("portalType") { type = NavType.StringType }
                            )
                        ) { entry ->
                            val clientId = entry.arguments?.getString("clientId").orEmpty()
                            val portalName = entry.arguments?.getString("portalType").orEmpty()
                            val portalType = PortalType.entries.firstOrNull { it.name == portalName }
                                ?: PortalType.GST_PORTAL
                            val allClients by mainViewModel.allClients.collectAsStateWithLifecycle()
                            val client = remember(allClients, clientId) {
                                allClients.firstOrNull { it.id == clientId }
                            }
                            val (username, password) = when (portalType) {
                                PortalType.GST_PORTAL -> (client?.gstUsername.orEmpty()) to (client?.gstPassword.orEmpty())
                                PortalType.EWAY_BILL -> (client?.ewayBillId.orEmpty()) to (client?.ewayBillPassword.orEmpty())
                            }
                            PortalBrowserScreen(
                                clientName = client?.clientName ?: "Client",
                                portalType = portalType,
                                username = username,
                                password = password,
                                onClose = { navController.popBackStack() }
                            )
                        }

                        composable(AppRoutes.ABOUT) {
                            AboutScreen(onNavigateBack = { navController.popBackStack() })
                        }

                        composable(AppRoutes.PRIVACY_POLICY) {
                            PrivacyPolicyScreen(onNavigateBack = { navController.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}
