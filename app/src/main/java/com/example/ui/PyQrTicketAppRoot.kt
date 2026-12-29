package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.ServerSettingsSheet
import com.example.ui.components.TeachingGuideSheet
import com.example.ui.screens.PassengerScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.StationsScreen

object AppRoutes {
    const val PASSENGER = "passenger"
    const val SCANNER = "scanner"
    const val STATIONS = "stations"
}

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TopLevelDestinations = listOf(
    NavDestinationItem(
        route = AppRoutes.PASSENGER,
        labelRes = R.string.nav_passenger,
        selectedIcon = Icons.Rounded.ConfirmationNumber,
        unselectedIcon = Icons.Outlined.ConfirmationNumber,
        testTag = "nav_passenger",
    ),
    NavDestinationItem(
        route = AppRoutes.SCANNER,
        labelRes = R.string.nav_scanner,
        selectedIcon = Icons.Rounded.QrCodeScanner,
        unselectedIcon = Icons.Outlined.QrCodeScanner,
        testTag = "nav_scanner",
    ),
    NavDestinationItem(
        route = AppRoutes.STATIONS,
        labelRes = R.string.nav_stations,
        selectedIcon = Icons.Rounded.Route,
        unselectedIcon = Icons.Outlined.Route,
        testTag = "nav_stations",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PyQrTicketAppRoot(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val passengerState by viewModel.passengerState.collectAsStateWithLifecycle()
    val scannerState by viewModel.scannerState.collectAsStateWithLifecycle()
    val scanLogs by viewModel.scanLogs.collectAsStateWithLifecycle()
    val usedTickets by viewModel.usedTickets.collectAsStateWithLifecycle()
    val issuedTickets by viewModel.issuedTickets.collectAsStateWithLifecycle()
    val serverStatus by viewModel.serverStatus.collectAsStateWithLifecycle()
    val keyStatus by viewModel.keyStatus.collectAsStateWithLifecycle()

    var showServerSheet by remember { mutableStateOf(false) }
    var showGuideSheet by remember { mutableStateOf(false) }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { showGuideSheet = true },
                            modifier = Modifier.testTag("open_guide_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MenuBook,
                                contentDescription = stringResource(R.string.cd_teaching_guide),
                            )
                        }
                        IconButton(
                            onClick = { showServerSheet = true },
                            modifier = Modifier.testTag("open_server_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.cd_server_settings),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        actionIconContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = null,
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = null,
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.PASSENGER,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    composable(AppRoutes.PASSENGER) {
                        PassengerScreen(
                            directory = viewModel.stationDirectory,
                            state = passengerState,
                            settings = settings,
                            recentTickets = issuedTickets,
                            onSelectOrigin = viewModel::selectOrigin,
                            onSelectDestination = viewModel::selectDestination,
                            onSwapStations = viewModel::swapStations,
                            onIssueTicket = viewModel::issueTicket,
                            onSelectRecentTicket = viewModel::selectActiveTicket,
                            onClearActiveTicket = viewModel::clearActiveTicket,
                            onDismissIssueError = viewModel::dismissIssueError,
                            onSwitchToDemoMode = { viewModel.setUseDemoMode(true) },
                            onOpenServerSettings = { showServerSheet = true },
                        )
                    }
                    composable(AppRoutes.SCANNER) {
                        ScannerScreen(
                            directory = viewModel.stationDirectory,
                            settings = settings,
                            state = scannerState,
                            scanLogs = scanLogs,
                            usedTickets = usedTickets,
                            onSelectStation = viewModel::setScannerStation,
                            onSelectDirection = viewModel::setScannerDirection,
                            onQrScanned = { viewModel.processScannedQr(it) },
                            onManualVerify = { viewModel.processScannedQr(it, forceEvenIfPaused = true) },
                            onResumeScanning = viewModel::resumeScanning,
                            onToggleTorch = viewModel::toggleTorch,
                            onFilterChange = viewModel::setLogFilter,
                            onClearLogs = viewModel::clearScanLogsAndUsedTickets,
                            onOpenServerSettings = { showServerSheet = true },
                        )
                    }
                    composable(AppRoutes.STATIONS) {
                        StationsScreen(
                            directory = viewModel.stationDirectory,
                            onSetAsOrigin = { code ->
                                viewModel.selectOrigin(code)
                                navigateTo(AppRoutes.PASSENGER)
                            },
                            onSetAsDestination = { code ->
                                viewModel.selectDestination(code)
                                navigateTo(AppRoutes.PASSENGER)
                            },
                            onSetAsGateStation = { code ->
                                viewModel.setScannerStation(code)
                                navigateTo(AppRoutes.SCANNER)
                            },
                        )
                    }
                }
            }
        }
    }

    if (showServerSheet) {
        ServerSettingsSheet(
            settings = settings,
            serverStatus = serverStatus,
            keyStatus = keyStatus,
            onSetDemoMode = { viewModel.setUseDemoMode(it) },
            onRotateDemoKey = { viewModel.rotateDemoKey() },
            onTestServer = { viewModel.testServerConnection(it) },
            onSaveUrl = { viewModel.saveServerUrl(it) },
            onFetchPublicKey = { viewModel.fetchPublicKeyFromServer(it) },
            onSaveManualKey = { viewModel.saveManualPublicKey(it) },
            onClearPublicKey = { viewModel.clearPublicKey() },
            onDismiss = { showServerSheet = false },
        )
    }

    if (showGuideSheet) {
        TeachingGuideSheet(onDismiss = { showGuideSheet = false })
    }
}
