package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.SmartToy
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.SecurityToolType
import com.example.security.configureAppCheck
import com.example.ui.HackerGptViewModel
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.SplashOverlay
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.HackerGptTheme

object AppRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_CHAT = "chat"
    const val ROUTE_TOOLS = "tools"
    const val ROUTE_SCAN = "scan"
}

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val NAV_ITEMS = listOf(
    NavDestinationItem(
        route = AppRoutes.ROUTE_DASHBOARD,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        tag = "bottom_nav_home"
    ),
    NavDestinationItem(
        route = AppRoutes.ROUTE_CHAT,
        labelRes = R.string.nav_chat,
        selectedIcon = Icons.Rounded.SmartToy,
        unselectedIcon = Icons.Outlined.SmartToy,
        tag = "bottom_nav_chat"
    ),
    NavDestinationItem(
        route = AppRoutes.ROUTE_TOOLS,
        labelRes = R.string.nav_tools,
        selectedIcon = Icons.Rounded.Build,
        unselectedIcon = Icons.Outlined.Build,
        tag = "bottom_nav_tools"
    ),
    NavDestinationItem(
        route = AppRoutes.ROUTE_SCAN,
        labelRes = R.string.nav_scan,
        selectedIcon = Icons.Rounded.Radar,
        unselectedIcon = Icons.Outlined.Radar,
        tag = "bottom_nav_scan"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            HackerGptTheme {
                HackerGptApp()
            }
        }
    }
}

@Composable
private fun HackerGptApp(viewModel: HackerGptViewModel = viewModel()) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val showSplash by viewModel.showSplash.collectAsStateWithLifecycle()
    val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()
    val tips by viewModel.tips.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatUiState by viewModel.chatUiState.collectAsStateWithLifecycle()
    val selectedTool by viewModel.selectedTool.collectAsStateWithLifecycle()
    val passwordOptions by viewModel.passwordOptions.collectAsStateWithLifecycle()
    val passwordResult by viewModel.passwordResult.collectAsStateWithLifecycle()
    val hashInput by viewModel.hashInput.collectAsStateWithLifecycle()
    val hashResult by viewModel.hashResult.collectAsStateWithLifecycle()
    val portScanState by viewModel.portScanState.collectAsStateWithLifecycle()
    val whoisState by viewModel.whoisState.collectAsStateWithLifecycle()
    val tlsState by viewModel.tlsState.collectAsStateWithLifecycle()
    val networkScanState by viewModel.networkScanState.collectAsStateWithLifecycle()

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val selected = currentDestination?.hierarchy?.any {
                                    it.route == item.route
                                } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(item.tag)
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
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val selected = currentDestination?.hierarchy?.any {
                                    it.route == item.route
                                } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(item.tag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.ROUTE_DASHBOARD,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(AppRoutes.ROUTE_DASHBOARD) {
                            DashboardScreen(
                                status = systemStatus,
                                tips = tips,
                                onNavigateToChat = { navigateTopLevel(AppRoutes.ROUTE_CHAT) },
                                onNavigateToTools = { navigateTopLevel(AppRoutes.ROUTE_TOOLS) },
                                onNavigateToScan = { navigateTopLevel(AppRoutes.ROUTE_SCAN) },
                                onToggleTip = viewModel::toggleTip
                            )
                        }
                        composable(AppRoutes.ROUTE_CHAT) {
                            ChatScreen(
                                messages = chatMessages,
                                uiState = chatUiState,
                                aiConfigured = systemStatus.aiConfigured,
                                onSendMessage = viewModel::sendChatMessage,
                                onRetryLast = viewModel::retryLastChatMessage,
                                onClearChat = viewModel::clearChat
                            )
                        }
                        composable(AppRoutes.ROUTE_TOOLS) {
                            ToolsScreen(
                                selectedTool = selectedTool,
                                passwordOptions = passwordOptions,
                                passwordResult = passwordResult,
                                hashInput = hashInput,
                                hashResult = hashResult,
                                portScanState = portScanState,
                                whoisState = whoisState,
                                tlsState = tlsState,
                                onSelectTool = viewModel::selectTool,
                                onUpdatePasswordOptions = viewModel::updatePasswordOptions,
                                onRegeneratePassword = viewModel::regeneratePassword,
                                onUpdateHashInput = viewModel::updateHashInput,
                                onComputeHashes = viewModel::computeHashesExplicit,
                                onUpdatePortHost = viewModel::updatePortHost,
                                onRunPortScan = { viewModel.runPortScan() },
                                onStopPortScan = viewModel::stopPortScan,
                                onUpdateWhoisDomain = viewModel::updateWhoisDomain,
                                onRunWhoisLookup = viewModel::runWhoisLookup,
                                onUpdateTlsHost = viewModel::updateTlsHost,
                                onRunTlsCheck = viewModel::runTlsCheck
                            )
                        }
                        composable(AppRoutes.ROUTE_SCAN) {
                            ScanScreen(
                                state = networkScanState,
                                onStartScan = viewModel::startNetworkScan,
                                onStopScan = viewModel::stopNetworkScan,
                                onInspectPorts = { ip ->
                                    viewModel.selectTool(SecurityToolType.PORTS)
                                    viewModel.updatePortHost(ip)
                                    navigateTopLevel(AppRoutes.ROUTE_TOOLS)
                                    viewModel.runPortScan(ip)
                                }
                            )
                        }
                    }
                }
            }
        }

        SplashOverlay(
            visible = showSplash,
            onDismiss = viewModel::dismissSplash
        )
    }
}
