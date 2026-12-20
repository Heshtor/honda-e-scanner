package cz.helicode.hondaescanner.ui.screens

import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.model.AppIconColor
import cz.helicode.hondaescanner.model.AppLanguage
import cz.helicode.hondaescanner.model.AppThemeMode
import cz.helicode.hondaescanner.model.ConnectionStatus
import cz.helicode.hondaescanner.model.StatusMessage
import cz.helicode.hondaescanner.ui.components.CellVoltagesDialog
import cz.helicode.hondaescanner.ui.components.DtcDialog
import cz.helicode.hondaescanner.ui.components.ModuleTempsDialog
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import cz.helicode.hondaescanner.viewmodel.DashboardTab
import cz.helicode.hondaescanner.viewmodel.ScannerUiState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

private val TELEMETRY_TABS = listOf(
    DashboardTab.OVERVIEW,
    DashboardTab.BATTERY,
    DashboardTab.TEMPERATURES,
    DashboardTab.POWER,
    DashboardTab.VEHICLE
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: ScannerUiState,
    themeMode: AppThemeMode,
    selectedIcon: AppIconColor,
    onNavigateBack: () -> Unit,
    onSohTestBackBlocked: () -> Unit,
    onConnectActionClick: () -> Unit,
    onSelectTab: (DashboardTab) -> Unit,
    onShowCellsClick: () -> Unit,
    onDismissCellsDialog: () -> Unit,
    onShowModuleTempsClick: () -> Unit,
    onDismissModuleTempsDialog: () -> Unit,
    onReadDtcClick: () -> Unit,
    onDismissDtcDialog: () -> Unit,
    onToggleSohTest: () -> Unit,
    onRunDiscoveryScan: () -> Unit,
    onAppVersionTapped: () -> Unit,
    onToggleDemo: () -> Unit,
    onShareLog: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (AppThemeMode) -> Unit,
    onSelectAppIcon: (AppIconColor) -> Unit,
    isCheckingUpdate: Boolean = false,
    onCheckForUpdates: () -> Unit = {}
) {
    val colors = HondaTheme.colors
    val context = LocalContext.current
    val overviewScrollState = rememberScrollState()
    val batteryScrollState = rememberScrollState()
    val temperaturesScrollState = rememberScrollState()
    val powerScrollState = rememberScrollState()
    val vehicleScrollState = rememberScrollState()
    val sohTestScrollState = rememberScrollState()
    val settingsScrollState = rememberScrollState()

    val isTelemetryTab = uiState.selectedTab in TELEMETRY_TABS
    var lastTelemetryTab by remember { mutableStateOf(DashboardTab.OVERVIEW) }
    LaunchedEffect(uiState.selectedTab) {
        if (uiState.selectedTab in TELEMETRY_TABS) {
            lastTelemetryTab = uiState.selectedTab
        }
    }

    // Keep screen awake while monitoring vehicle telemetry
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val handleBack: () -> Unit = {
        if (!isTelemetryTab) {
            onSelectTab(lastTelemetryTab)
        } else if (uiState.sohTest.isRunning) {
            onSohTestBackBlocked()
        } else {
            onNavigateBack()
        }
    }

    BackHandler(onBack = handleBack)

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = stringResource(R.string.device_label),
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            maxLines = 1
                        )
                        Text(
                            text = uiState.deviceName,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            lineHeight = 19.sp,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = handleBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = colors.textPrimary
                        )
                    }
                },
                actions = {
                    val isSohSelected = uiState.selectedTab == DashboardTab.SOH_TEST
                    val isSohRunning = uiState.sohTest.isRunning
                    val isSettingsSelected = uiState.selectedTab == DashboardTab.SETTINGS

                    Row(
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(
                                when {
                                    isSohSelected -> colors.highlight
                                    isSohRunning -> colors.warning.copy(alpha = 0.18f)
                                    else -> Color.Transparent
                                }
                            )
                            .clickable { onSelectTab(DashboardTab.SOH_TEST) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonitorHeart,
                            contentDescription = stringResource(R.string.tab_soh_test),
                            tint = when {
                                isSohSelected -> colors.accent
                                isSohRunning -> colors.warning
                                else -> colors.textSecondary
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.top_action_soh),
                            color = when {
                                isSohSelected -> colors.accent
                                isSohRunning -> colors.warning
                                else -> colors.textSecondary
                            },
                            fontSize = 12.sp,
                            fontWeight = if (isSohSelected || isSohRunning) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }

                    Box(
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isSettingsSelected) colors.highlight else Color.Transparent)
                            .clickable { onSelectTab(DashboardTab.SETTINGS) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.tab_settings),
                            tint = if (isSettingsSelected) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.navBg
                )
            )
        },
        bottomBar = {
            TelemetryBottomNavBar(
                selectedTab = uiState.selectedTab,
                onSelectTab = onSelectTab
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Sticky Connection Header Card
            ConnectionStatusHeader(
                uiState = uiState,
                onConnectActionClick = onConnectActionClick
            )

            // Active Tab Content
            Box(modifier = Modifier.weight(1f)) {
                if (isTelemetryTab) {
                    val currentSelectedTab by rememberUpdatedState(uiState.selectedTab)
                    val pagerState = rememberPagerState(
                        initialPage = TELEMETRY_TABS.indexOf(uiState.selectedTab).coerceAtLeast(0),
                        pageCount = { TELEMETRY_TABS.size }
                    )

                    // Sync bottom-bar taps -> instant pager snap
                    LaunchedEffect(uiState.selectedTab) {
                        val targetPage = TELEMETRY_TABS.indexOf(uiState.selectedTab)
                        if (targetPage >= 0 && pagerState.currentPage != targetPage) {
                            pagerState.scrollToPage(targetPage)
                        }
                    }

                    // Sync horizontal swipe (> 50% threshold via currentPage) -> ViewModel selectedTab
                    LaunchedEffect(pagerState) {
                        snapshotFlow { pagerState.currentPage }
                            .distinctUntilChanged()
                            .drop(1)
                            .collect { page ->
                                val swipedTab = TELEMETRY_TABS[page]
                                if (currentSelectedTab != swipedTab) {
                                    onSelectTab(swipedTab)
                                }
                            }
                    }

                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = TELEMETRY_TABS.size - 1,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (TELEMETRY_TABS[page]) {
                            DashboardTab.OVERVIEW -> OverviewSummaryTab(
                                uiState = uiState,
                                scrollState = overviewScrollState
                            )
                            DashboardTab.BATTERY -> BatteryTab(
                                uiState = uiState,
                                scrollState = batteryScrollState,
                                onShowCellsClick = onShowCellsClick
                            )
                            DashboardTab.TEMPERATURES -> TemperaturesTab(
                                uiState = uiState,
                                scrollState = temperaturesScrollState,
                                onShowModuleTempsClick = onShowModuleTempsClick
                            )
                            DashboardTab.POWER -> PowerTab(
                                uiState = uiState,
                                scrollState = powerScrollState
                            )
                            DashboardTab.VEHICLE -> VehicleTab(
                                uiState = uiState,
                                scrollState = vehicleScrollState,
                                onReadDtcClick = onReadDtcClick
                            )
                            else -> Unit
                        }
                    }
                } else when (uiState.selectedTab) {
                    DashboardTab.SOH_TEST -> SohTestTab(
                        uiState = uiState,
                        scrollState = sohTestScrollState,
                        onToggleSohTest = onToggleSohTest
                    )
                    DashboardTab.SETTINGS -> SettingsTab(
                        uiState = uiState,
                        themeMode = themeMode,
                        selectedIcon = selectedIcon,
                        scrollState = settingsScrollState,
                        onRunDiscoveryScan = onRunDiscoveryScan,
                        onAppVersionTapped = onAppVersionTapped,
                        onToggleDemo = onToggleDemo,
                        onShareLog = onShareLog,
                        onSelectLanguage = onSelectLanguage,
                        onSelectTheme = onSelectTheme,
                        onSelectAppIcon = onSelectAppIcon,
                        isCheckingUpdate = isCheckingUpdate,
                        onCheckForUpdates = onCheckForUpdates,
                        onOpenWebsite = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, "https://helicode.cz".toUri()))
                            }
                        },
                        onOpenGitHub = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, "https://github.com/Heshtor/honda-e-scanner".toUri())
                                )
                            }
                        }
                    )
                    else -> Unit
                }
            }
        }
    }

    if (uiState.showCellsDialog) {
        CellVoltagesDialog(
            telemetry = uiState.telemetry,
            onDismiss = onDismissCellsDialog
        )
    }

    if (uiState.showModuleTempsDialog) {
        ModuleTempsDialog(
            telemetry = uiState.telemetry,
            onDismiss = onDismissModuleTempsDialog
        )
    }

    if (uiState.dtcScan.showDialog) {
        DtcDialog(
            results = uiState.dtcScan.results,
            onDismiss = onDismissDtcDialog
        )
    }
}

private data class BottomNavItem(
    val tab: DashboardTab,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector
)

@Composable
private fun TelemetryBottomNavBar(
    selectedTab: DashboardTab,
    onSelectTab: (DashboardTab) -> Unit
) {
    val colors = HondaTheme.colors
    val items = listOf(
        BottomNavItem(DashboardTab.OVERVIEW, R.string.tab_overview, Icons.Rounded.Dashboard),
        BottomNavItem(DashboardTab.BATTERY, R.string.tab_battery, Icons.Rounded.BatteryChargingFull),
        BottomNavItem(DashboardTab.TEMPERATURES, R.string.tab_temperatures, Icons.Rounded.Thermostat),
        BottomNavItem(DashboardTab.POWER, R.string.tab_power, Icons.Rounded.Bolt),
        BottomNavItem(DashboardTab.VEHICLE, R.string.tab_vehicle, Icons.Rounded.DirectionsCar)
    )

    Column {
        HorizontalDivider(thickness = 0.5.dp, color = colors.navDivider)
        NavigationBar(
            containerColor = colors.navBg,
            tonalElevation = 0.dp
        ) {
            val itemColors = NavigationBarItemDefaults.colors(
                selectedIconColor = colors.accent,
                selectedTextColor = colors.accent,
                indicatorColor = colors.highlight,
                unselectedIconColor = colors.textSecondary,
                unselectedTextColor = colors.textSecondary
            )

            items.forEach { item ->
                val label = stringResource(item.labelRes)
                NavigationBarItem(
                    selected = selectedTab == item.tab,
                    onClick = { onSelectTab(item.tab) },
                    icon = { Icon(item.icon, contentDescription = label) },
                    label = {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = itemColors
                )
            }
        }
    }
}

@Composable
private fun ConnectionStatusHeader(
    uiState: ScannerUiState,
    onConnectActionClick: () -> Unit
) {
    val colors = HondaTheme.colors
    val statusText = when {
        uiState.isDemoMode -> stringResource(R.string.status_demo)
        uiState.connectionStatus == ConnectionStatus.CONNECTED -> stringResource(R.string.status_connected)
        uiState.connectionStatus == ConnectionStatus.CONNECTING -> stringResource(R.string.status_connecting)
        else -> stringResource(R.string.status_disconnected)
    }

    val isError = uiState.statusMessage is StatusMessage.CanError
    val statusDotColor = when {
        isError -> colors.warning
        uiState.carConnected -> colors.regen
        uiState.isDemoMode || uiState.connectionStatus != ConnectionStatus.DISCONNECTED -> colors.accent
        else -> colors.textSecondary.copy(alpha = 0.5f)
    }

    val buttonText = when (uiState.connectionStatus) {
        ConnectionStatus.CONNECTED -> stringResource(R.string.disconnect)
        ConnectionStatus.CONNECTING -> stringResource(R.string.stop)
        ConnectionStatus.DISCONNECTED -> stringResource(R.string.connect)
    }

    val (buttonBg, buttonFg) = when (uiState.connectionStatus) {
        ConnectionStatus.DISCONNECTED -> colors.accent to colors.onAccent
        ConnectionStatus.CONNECTED -> colors.highlight to colors.accent
        ConnectionStatus.CONNECTING -> colors.warning.copy(alpha = 0.18f) to colors.warning
    }

    val messageText = when (val msg = uiState.statusMessage) {
        StatusMessage.Idle -> stringResource(R.string.messages)
        StatusMessage.CanConnecting -> stringResource(R.string.can_connecting)
        is StatusMessage.CanWaiting -> stringResource(R.string.can_waiting, msg.intervalMs)
        is StatusMessage.Updated -> stringResource(R.string.update_time_format, msg.timeStr)
        is StatusMessage.UpdatedDemo -> stringResource(R.string.update_time_demo_format, msg.timeStr)
        is StatusMessage.CanError -> stringResource(
            R.string.can_error,
            msg.errorDetail ?: stringResource(R.string.unknown_error)
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 2.dp),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    Text(
                        text = statusText,
                        color = if (uiState.carConnected || uiState.isDemoMode) colors.accent else colors.textPrimary,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = messageText,
                    color = if (isError) colors.warning else colors.textSecondary,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(buttonBg)
                    .clickable(onClick = onConnectActionClick)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = buttonText,
                    color = buttonFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}
