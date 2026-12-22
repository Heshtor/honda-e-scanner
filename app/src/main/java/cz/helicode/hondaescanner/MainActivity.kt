package cz.helicode.hondaescanner

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cz.helicode.hondaescanner.data.prefs.SettingsRepository
import cz.helicode.hondaescanner.data.update.AppUpdateManager
import cz.helicode.hondaescanner.model.AppThemeMode
import cz.helicode.hondaescanner.model.ToastEvent
import cz.helicode.hondaescanner.ui.components.AppUpdateDialog
import cz.helicode.hondaescanner.ui.components.BrandedToastOverlay
import cz.helicode.hondaescanner.ui.screens.DashboardScreen
import cz.helicode.hondaescanner.ui.screens.DeviceSelectionScreen
import cz.helicode.hondaescanner.ui.theme.HondaEScannerTheme
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import cz.helicode.hondaescanner.viewmodel.AppUpdateViewModel
import cz.helicode.hondaescanner.viewmodel.DeviceSelectionViewModel
import cz.helicode.hondaescanner.viewmodel.ScannerViewModel
import kotlinx.coroutines.flow.merge
import java.io.File

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(SettingsRepository.wrapContextWithLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val app = application as HondaEApplication
        val launchStartMs = app.consumeLaunchStartElapsedRealtime()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            when (app.settingsRepository.loadThemeMode()) {
                AppThemeMode.DARK -> setTheme(R.style.Theme_HondaEScanner_Starting_Dark)
                AppThemeMode.LIGHT -> setTheme(R.style.Theme_HondaEScanner_Starting_Light)
                AppThemeMode.SYSTEM -> Unit
            }
        }
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
            val totalSplashDurationMs = 600L
            val elapsedMs = (SystemClock.elapsedRealtime() - launchStartMs).coerceAtLeast(0L)
            val remainingMs = (totalSplashDurationMs - elapsedMs).coerceAtLeast(0L)

            val iconView = runCatching { splashScreenViewProvider.iconView }.getOrNull()
            if (iconView == null || remainingMs == 0L) {
                splashScreenViewProvider.remove()
                return@setOnExitAnimationListener
            }

            var removed = false
            fun finishSplash() {
                if (!removed) {
                    removed = true
                    splashScreenViewProvider.remove()
                }
            }

            AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(iconView, View.SCALE_X, 1f, 1.25f).apply {
                        duration = remainingMs
                        interpolator = DecelerateInterpolator()
                    },
                    ObjectAnimator.ofFloat(iconView, View.SCALE_Y, 1f, 1.25f).apply {
                        duration = remainingMs
                        interpolator = DecelerateInterpolator()
                    }
                )
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) = finishSplash()
                    override fun onAnimationCancel(animation: Animator) = finishSplash()
                })
                start()
            }
        }

        setContent {
            val themeMode by app.settingsRepository.themeMode.collectAsStateWithLifecycle()

            val isDark = when (themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            // Sync system status/navigation bar icon colors with active theme
            LaunchedEffect(isDark) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }

            HondaEScannerTheme(themeMode = themeMode) {
                HondaEScannerApp(
                    themeMode = themeMode,
                    onShareLogUri = { uri -> shareDiagnosticLog(uri) }
                )
            }
        }
    }

    private fun shareDiagnosticLog(uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share_chooser_title)))
    }

    private fun requiredPermissions(): Array<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_SCAN)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.filter {
        ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
    }.toTypedArray()

    @Composable
    private fun HondaEScannerApp(
        themeMode: AppThemeMode,
        onShareLogUri: (Uri) -> Unit
    ) {
        val navController = rememberNavController()
        val deviceVm: DeviceSelectionViewModel = viewModel()
        val scannerVm: ScannerViewModel = viewModel()
        val updateVm: AppUpdateViewModel = viewModel()
        val updateState by updateVm.uiState.collectAsStateWithLifecycle()

        var activeToast by remember { mutableStateOf<ToastEvent?>(null) }
        var pendingInstallApk by remember { mutableStateOf<File?>(null) }

        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) {
            deviceVm.refreshPairedDevices()
        }

        val unknownSourcesLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) {
            val pending = pendingInstallApk
            if (pending != null && packageManager.canRequestPackageInstalls()) {
                pendingInstallApk = null
                updateVm.setNeedsInstallPermissionHint(false)
                runCatching {
                    startActivity(AppUpdateManager.buildInstallIntent(this@MainActivity, pending))
                }.onFailure {
                    activeToast = ToastEvent(
                        message = getString(R.string.update_install_failed_toast),
                        isLong = true
                    )
                }
            }
        }

        val launchApkInstaller: (File) -> Unit = { apkFile ->
            if (packageManager.canRequestPackageInstalls()) {
                pendingInstallApk = null
                updateVm.setNeedsInstallPermissionHint(false)
                runCatching {
                    startActivity(AppUpdateManager.buildInstallIntent(this@MainActivity, apkFile))
                }.onFailure {
                    activeToast = ToastEvent(
                        message = getString(R.string.update_install_failed_toast),
                        isLong = true
                    )
                }
            } else {
                pendingInstallApk = apkFile
                updateVm.setNeedsInstallPermissionHint(true)
                activeToast = ToastEvent(
                    message = getString(R.string.update_permission_required_toast),
                    isLong = true
                )
                runCatching {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        "package:$packageName".toUri()
                    )
                    unknownSourcesLauncher.launch(intent)
                }.onFailure {
                    activeToast = ToastEvent(
                        message = getString(R.string.update_install_failed_toast),
                        isLong = true
                    )
                }
            }
        }

        LaunchedEffect(Unit) {
            val missing = requiredPermissions()
            if (missing.isNotEmpty()) {
                permissionLauncher.launch(missing)
            }
            updateVm.checkOnStartupOnce()
        }

        LaunchedEffect(deviceVm, scannerVm, updateVm) {
            merge(deviceVm.toastEvents, scannerVm.toastEvents, updateVm.toastEvents).collect { event ->
                activeToast = event
            }
        }

        val navigateToDashboard: (String, String, Boolean) -> Unit = { name, mac, isDemo ->
            val encName = Uri.encode(name)
            val encMac = Uri.encode(mac)
            navController.navigate("dashboard/$encName/$encMac/$isDemo") {
                launchSingleTop = true
            }
        }

        LaunchedEffect(deviceVm) {
            deviceVm.autoConnectEvent.collect { lastDevice ->
                if (navController.currentDestination?.route == "devices") {
                    navigateToDashboard(lastDevice.name, lastDevice.macAddress, false)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HondaTheme.colors.background)
        ) {
            NavHost(
                navController = navController,
                startDestination = "devices"
            ) {
                composable("devices") {
                    val uiState by deviceVm.uiState.collectAsStateWithLifecycle()

                    DeviceSelectionScreen(
                        uiState = uiState,
                        onRefresh = {
                            val missing = requiredPermissions()
                            if (missing.isNotEmpty()) {
                                permissionLauncher.launch(missing)
                            }
                            deviceVm.refreshPairedDevices()
                        },
                        onDeviceClick = { device ->
                            deviceVm.onDeviceSelected(device)
                            navigateToDashboard(device.name, device.macAddress, false)
                        },
                        onStartDemoClick = {
                            navigateToDashboard("Honda e (Demo)", "DEMO_MODE", true)
                        }
                    )
                }

                composable(
                    route = "dashboard/{name}/{mac}/{isDemo}",
                    arguments = listOf(
                        navArgument("name") { type = NavType.StringType },
                        navArgument("mac") { type = NavType.StringType },
                        navArgument("isDemo") { type = NavType.BoolType }
                    )
                ) { backStackEntry ->
                    val name = backStackEntry.arguments?.getString("name").orEmpty()
                    val mac = backStackEntry.arguments?.getString("mac").orEmpty()
                    val isDemo = backStackEntry.arguments?.getBoolean("isDemo") ?: false

                    LaunchedEffect(name, mac, isDemo) {
                        scannerVm.initSession(deviceName = name, deviceMac = mac, startInDemo = isDemo)
                    }

                    val uiState by scannerVm.uiState.collectAsStateWithLifecycle()

                    DashboardScreen(
                        uiState = uiState,
                        themeMode = themeMode,
                        onNavigateBack = {
                            if (backStackEntry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                                navController.currentDestination?.route?.startsWith("dashboard/") == true
                            ) {
                                scannerVm.cleanupSession()
                                navController.popBackStack(route = "devices", inclusive = false)
                            }
                        },
                        onSohTestBackBlocked = scannerVm::notifySohTestBackBlocked,
                        onConnectActionClick = scannerVm::onConnectActionClicked,
                        onSelectTab = scannerVm::selectTab,
                        onShowCellsClick = scannerVm::onShowCellsClicked,
                        onDismissCellsDialog = scannerVm::dismissCellsDialog,
                        onShowModuleTempsClick = scannerVm::onShowModuleTempsClicked,
                        onDismissModuleTempsDialog = scannerVm::dismissModuleTempsDialog,
                        onReadDtcClick = scannerVm::onReadDtcClicked,
                        onDismissDtcDialog = scannerVm::dismissDtcDialog,
                        onToggleSohTest = scannerVm::onToggleSohTestClicked,
                        onRunDiscoveryScan = scannerVm::onRunDiscoveryScanClicked,
                        onAppVersionTapped = scannerVm::onAppVersionTapped,
                        onToggleDemo = scannerVm::toggleDemoMode,
                        onShareLog = {
                            try {
                                val uri = scannerVm.prepareShareLogUri()
                                if (uri != null) {
                                    onShareLogUri(uri)
                                }
                            } catch (e: Exception) {
                                scannerVm.notifyShareLogError(e.message ?: "")
                            }
                        },
                        onSelectLanguage = { lang -> scannerVm.onLanguageSelected(lang, this@MainActivity) },
                        onSelectTheme = scannerVm::onThemeModeSelected,
                        isCheckingUpdate = updateState.isChecking,
                        onCheckForUpdates = { updateVm.checkForUpdates(isManual = true) }
                    )
                }
            }

            if (updateState.showDialog && updateState.availableUpdate != null) {
                AppUpdateDialog(
                    updateState = updateState,
                    onUpdateClick = {
                        updateVm.startDownloadAndInstall(onReadyToInstall = launchApkInstaller)
                    },
                    onCancelDownload = updateVm::cancelDownload,
                    onOpenReleasePage = { url ->
                        runCatching {
                            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                        }
                    },
                    onDismiss = updateVm::dismissDialog
                )
            }

            BrandedToastOverlay(
                toastEvent = activeToast
            )
        }
    }
}
