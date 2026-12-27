package cz.helicode.hondaescanner.ui.dashboard

import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.model.AppLanguage
import cz.helicode.hondaescanner.model.AppThemeMode
import cz.helicode.hondaescanner.model.BluetoothDeviceItem
import cz.helicode.hondaescanner.model.ConnectionStatus
import cz.helicode.hondaescanner.model.StatusMessage
import cz.helicode.hondaescanner.ui.components.CellVoltagesDialog
import cz.helicode.hondaescanner.ui.components.DtcDialog
import cz.helicode.hondaescanner.ui.components.ModuleTempsDialog
import cz.helicode.hondaescanner.ui.dashboard.tabs.BatteryTab
import cz.helicode.hondaescanner.ui.dashboard.tabs.OverviewSummaryTab
import cz.helicode.hondaescanner.ui.dashboard.tabs.PowerTab
import cz.helicode.hondaescanner.ui.dashboard.tabs.TemperaturesTab
import cz.helicode.hondaescanner.ui.dashboard.tabs.VehicleTab
import cz.helicode.hondaescanner.ui.settings.SettingsTab
import cz.helicode.hondaescanner.ui.settings.SettingsUiState
import cz.helicode.hondaescanner.ui.sohtest.SohTestTab
import cz.helicode.hondaescanner.ui.sohtest.SohTestUiState
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

private val TELEMETRY_TABS = listOf(
    DashboardTab.OVERVIEW,
    DashboardTab.BATTERY,
    DashboardTab.TEMPERATURES,
    DashboardTab.POWER,
    DashboardTab.VEHICLE
)

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    sohTestState: SohTestUiState,
    settingsState: SettingsUiState,
    onSelectDevice: (BluetoothDeviceItem) -> Unit,
    onRefreshDevices: (Boolean) -> Unit,
    onSohTestBackBlocked: () -> Unit,
    onSohTestDeviceSwitchBlocked: () -> Unit,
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
    onShareLog: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (AppThemeMode) -> Unit,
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

    val isSohRunning = sohTestState.sohTest.isRunning

    BackHandler(enabled = !isTelemetryTab || isSohRunning) {
        if (!isTelemetryTab) {
            onSelectTab(lastTelemetryTab)
        } else {
            onSohTestBackBlocked()
        }
    }

    val safeSystemAndCutout = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    var deviceMenuExpanded by remember { mutableStateOf(false) }
    var comboBottomPx by remember { mutableFloatStateOf(0f) }

    BackHandler(enabled = deviceMenuExpanded) {
        deviceMenuExpanded = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = colors.background,
            contentWindowInsets = safeSystemAndCutout,
            topBar = {
                Surface(color = colors.navBg) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(
                                safeSystemAndCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                            )
                            .padding(horizontal = 10.dp)
                            .height(64.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .onGloballyPositioned { coords ->
                                    comboBottomPx = coords.positionInRoot().y + coords.size.height
                                }
                        ) {
                            DeviceSelectorTrigger(
                                uiState = uiState,
                                isSohRunning = isSohRunning,
                                expanded = deviceMenuExpanded,
                                onToggle = {
                                    if (isSohRunning) {
                                        onSohTestDeviceSwitchBlocked()
                                    } else if (deviceMenuExpanded) {
                                        deviceMenuExpanded = false
                                    } else {
                                        onRefreshDevices(false)
                                        deviceMenuExpanded = true
                                    }
                                }
                            )
                        }

                    val isSohSelected = uiState.selectedTab == DashboardTab.SOH_TEST
                    val isSettingsSelected = uiState.selectedTab == DashboardTab.SETTINGS

                    Row(
                        modifier = Modifier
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
                }
            }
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
                        uiState = sohTestState,
                        scrollState = sohTestScrollState,
                        onToggleSohTest = onToggleSohTest
                    )
                    DashboardTab.SETTINGS -> SettingsTab(
                        uiState = settingsState,
                        scrollState = settingsScrollState,
                        onRunDiscoveryScan = onRunDiscoveryScan,
                        onAppVersionTapped = onAppVersionTapped,
                        onShareLog = onShareLog,
                        onSelectLanguage = onSelectLanguage,
                        onSelectTheme = onSelectTheme,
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

        DeviceSelectorDropdownOverlay(
            expanded = deviceMenuExpanded,
            comboBottomPx = comboBottomPx,
            safeInsets = safeSystemAndCutout,
            uiState = uiState,
            onDismiss = { deviceMenuExpanded = false },
            onSelectDevice = { device ->
                deviceMenuExpanded = false
                onSelectDevice(device)
            },
            onRefreshDevices = { onRefreshDevices(true) }
        )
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
private fun DeviceSelectorTrigger(
    uiState: DashboardUiState,
    isSohRunning: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val colors = HondaTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.highlight)
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.device_label),
                color = colors.textSecondary,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                maxLines = 1
            )
            Text(
                text = uiState.deviceName,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = stringResource(R.string.device_selector_cd),
            tint = if (isSohRunning) colors.textSecondary.copy(alpha = 0.5f) else colors.accent,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DeviceSelectorDropdownOverlay(
    expanded: Boolean,
    comboBottomPx: Float,
    safeInsets: WindowInsets,
    uiState: DashboardUiState,
    onDismiss: () -> Unit,
    onSelectDevice: (BluetoothDeviceItem) -> Unit,
    onRefreshDevices: () -> Unit
) {
    val colors = HondaTheme.colors
    val density = LocalDensity.current
    val topOffsetDp = with(density) { comboBottomPx.toDp() } + 4.dp
    val menuBorder = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f))

    if (expanded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topOffsetDp)
            .windowInsetsPadding(
                safeInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            )
            .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = scaleIn(
                initialScale = 0.88f,
                transformOrigin = TransformOrigin(0.25f, 0f),
                animationSpec = tween(durationMillis = 150, easing = LinearOutSlowInEasing)
            ) + fadeIn(
                animationSpec = tween(durationMillis = 90, easing = LinearEasing)
            ),
            exit = scaleOut(
                targetScale = 0.92f,
                transformOrigin = TransformOrigin(0.25f, 0f),
                animationSpec = tween(durationMillis = 100, easing = FastOutLinearInEasing)
            ) + fadeOut(
                animationSpec = tween(durationMillis = 90, easing = LinearEasing)
            )
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(12.dp),
                color = colors.card,
                border = menuBorder,
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 6.dp)
                ) {
                    // Section header: Paired Bluetooth adapters + Refresh action
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 8.dp, top = 2.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.paired_devices),
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onRefreshDevices)
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.device_refresh_action),
                                tint = colors.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.device_refresh_action),
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }

                    if (uiState.pairedDevices.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BluetoothDisabled,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = stringResource(R.string.device_no_paired_title),
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = stringResource(R.string.device_no_paired_hint),
                                    color = colors.textSecondary.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    } else {
                        uiState.pairedDevices.forEach { device ->
                            val isSelected = !uiState.isSelectedDeviceDemo && device.macAddress == uiState.deviceMac
                            DeviceDropdownRow(
                                icon = Icons.Rounded.Bluetooth,
                                title = device.name,
                                subtitle = device.macAddress,
                                subtitleMonospace = true,
                                selected = isSelected,
                                onClick = { onSelectDevice(device) }
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = colors.navDivider,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )

                    // Demo device item
                    DeviceDropdownRow(
                        icon = Icons.Rounded.SportsEsports,
                        title = BluetoothDeviceItem.DEMO_NAME,
                        subtitle = stringResource(R.string.device_demo_subtitle),
                        subtitleMonospace = false,
                        selected = uiState.isSelectedDeviceDemo,
                        onClick = { onSelectDevice(BluetoothDeviceItem.demoDevice()) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceDropdownRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    subtitleMonospace: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = HondaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) colors.accent.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.accent else colors.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (selected) colors.accent else colors.textPrimary,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 11.sp,
                fontFamily = if (subtitleMonospace) FontFamily.Monospace else FontFamily.Default,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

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
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.systemBars
                .union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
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
    uiState: DashboardUiState,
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
