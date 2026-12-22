package cz.helicode.hondaescanner.viewmodel

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.helicode.hondaescanner.HondaEApplication
import cz.helicode.hondaescanner.MainActivity
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.data.can.CanMessageParser
import cz.helicode.hondaescanner.data.can.CanProtocol
import cz.helicode.hondaescanner.data.can.CanTrafficLogger
import cz.helicode.hondaescanner.data.demo.DemoSimulator
import cz.helicode.hondaescanner.model.AppLanguage
import cz.helicode.hondaescanner.model.AppThemeMode
import cz.helicode.hondaescanner.model.BluetoothDeviceItem
import cz.helicode.hondaescanner.model.CanLogInfo
import cz.helicode.hondaescanner.model.ConnectionStatus
import cz.helicode.hondaescanner.model.DiscoveryScanState
import cz.helicode.hondaescanner.model.DtcScanState
import cz.helicode.hondaescanner.model.EcuDtcResult
import cz.helicode.hondaescanner.model.SohTestResult
import cz.helicode.hondaescanner.model.SohTestState
import cz.helicode.hondaescanner.model.StatusMessage
import cz.helicode.hondaescanner.model.ToastEvent
import cz.helicode.hondaescanner.model.VehicleTelemetry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class DashboardTab {
    OVERVIEW,
    BATTERY,
    TEMPERATURES,
    POWER,
    VEHICLE,
    SOH_TEST,
    SETTINGS
}

data class ScannerUiState(
    val deviceName: String = BluetoothDeviceItem.DEMO_NAME,
    val deviceMac: String = BluetoothDeviceItem.DEMO_MAC,
    val isSelectedDeviceDemo: Boolean = true,
    val pairedDevices: List<BluetoothDeviceItem> = emptyList(),
    val isBluetoothAvailable: Boolean = true,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val carConnected: Boolean = false,
    val isDemoMode: Boolean = false,
    val statusMessage: StatusMessage = StatusMessage.Idle,
    val selectedTab: DashboardTab = DashboardTab.OVERVIEW,
    val telemetry: VehicleTelemetry = VehicleTelemetry(),
    val sohTest: SohTestState = SohTestState(),
    val dtcScan: DtcScanState = DtcScanState(),
    val discoveryScan: DiscoveryScanState = DiscoveryScanState(),
    val isDebugDiscoveryUnlocked: Boolean = false,
    val logInfo: CanLogInfo = CanLogInfo(),
    val currentLanguage: AppLanguage = AppLanguage.CZECH,
    val showCellsDialog: Boolean = false,
    val showModuleTempsDialog: Boolean = false
)

class ScannerViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "ScannerViewModel"
        private const val NOTIFICATION_CHANNEL_ID = "SoC"
        private const val NOTIFICATION_ID = 23
        private const val NOTIFICATION_ACCENT_COLOR = 0xFF00838F.toInt()
    }

    private val app = application as HondaEApplication
    private val bluetoothClient = app.bluetoothClient
    private val settingsRepository = app.settingsRepository
    private val demoSimulator = DemoSimulator()

    private val _uiState = MutableStateFlow(
        ScannerUiState(
            currentLanguage = settingsRepository.getCurrentLanguage(),
            logInfo = CanTrafficLogger.getLogInfo(app)
        )
    )
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    val themeMode: StateFlow<AppThemeMode> = settingsRepository.themeMode

    private val _toastEvents = MutableSharedFlow<ToastEvent>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<ToastEvent> = _toastEvents.asSharedFlow()

    private var connectionJob: Job? = null
    private var disconnectJob: Job? = null
    private var demoJob: Job? = null
    private var retryEnabled = true

    private var sohTestStartSysTimeMs: Long = 0L
    private var sohTestLastElapsedRealtimeMs: Long = 0L
    private var sohTestCycleCounter: Int = 0
    private var isEcu15Configured: Boolean = false
    @Volatile
    private var dtcScanRequested: Boolean = false
    @Volatile
    private var discoveryScanRequested: Boolean = false
    private var versionTapCount: Int = 0
    private var lastEpochNotification: Long = 0L
    private var wakeLock: PowerManager.WakeLock? = null

    private val notificationManagerCompat = NotificationManagerCompat.from(app)

    init {
        createNotificationChannel()
        initializeDeviceSelection()
    }

    private fun initializeDeviceSelection() {
        val savedLast = settingsRepository.getLastConnectedDevice()
        val initialDevice = savedLast ?: BluetoothDeviceItem.demoDevice()
        val savedVin = if (initialDevice.isDemo) "" else settingsRepository.getSavedVin().orEmpty()

        _uiState.update {
            it.copy(
                deviceName = initialDevice.name,
                deviceMac = initialDevice.macAddress,
                isSelectedDeviceDemo = initialDevice.isDemo,
                isBluetoothAvailable = bluetoothClient.isBluetoothAvailable,
                telemetry = if (savedVin.isNotEmpty()) it.telemetry.copy(vin = savedVin) else it.telemetry,
                logInfo = CanTrafficLogger.getLogInfo(app),
                currentLanguage = settingsRepository.getCurrentLanguage()
            )
        }
        refreshPairedDevices()
    }

    fun refreshPairedDevices(notifyIfUnavailable: Boolean = false) {
        val available = bluetoothClient.isBluetoothAvailable
        if (!available && notifyIfUnavailable) {
            emitToast(R.string.no_bluetooth, isLong = true)
        }
        val defaultName = app.getString(R.string.default_adapter_name)
        viewModelScope.launch {
            val paired = withContext(Dispatchers.IO) {
                bluetoothClient.getPairedDevices(defaultName)
            }
            val currentState = _uiState.value
            val matchedSelected = if (!currentState.isSelectedDeviceDemo) {
                paired.firstOrNull { it.macAddress == currentState.deviceMac }
            } else null
            if (matchedSelected != null && matchedSelected.name != currentState.deviceName) {
                settingsRepository.saveLastConnectedDevice(matchedSelected)
            }
            _uiState.update { state ->
                state.copy(
                    deviceName = matchedSelected?.name ?: state.deviceName,
                    pairedDevices = paired,
                    isBluetoothAvailable = available
                )
            }
        }
    }

    fun selectDevice(device: BluetoothDeviceItem) {
        val current = _uiState.value
        if (device.macAddress == current.deviceMac) return

        if (current.sohTest.isRunning) {
            emitToast(R.string.soh_test_switch_device_locked_toast, isLong = false)
            return
        }

        val wasActiveBt = !current.isDemoMode && current.connectionStatus != ConnectionStatus.DISCONNECTED

        // Cancel any active Bluetooth or Demo session before switching devices
        retryEnabled = false
        connectionJob?.cancel()
        connectionJob = null
        demoJob?.cancel()
        demoJob = null
        dtcScanRequested = false
        discoveryScanRequested = false
        releaseWakeLock()
        CanTrafficLogger.stopLogging()
        runCatching { notificationManagerCompat.cancel(NOTIFICATION_ID) }

        if (wasActiveBt) {
            disconnectJob?.cancel()
            disconnectJob = viewModelScope.launch {
                bluetoothClient.disconnect()
            }
        }

        if (!device.isDemo) {
            settingsRepository.saveLastConnectedDevice(device)
        }

        val savedVin = if (device.isDemo) "" else settingsRepository.getSavedVin().orEmpty()
        _uiState.update { state ->
            state.copy(
                deviceName = device.name,
                deviceMac = device.macAddress,
                isSelectedDeviceDemo = device.isDemo,
                connectionStatus = ConnectionStatus.DISCONNECTED,
                carConnected = false,
                isDemoMode = false,
                statusMessage = StatusMessage.Idle,
                telemetry = VehicleTelemetry(vin = savedVin),
                sohTest = SohTestState(),
                dtcScan = DtcScanState(),
                discoveryScan = DiscoveryScanState(),
                showCellsDialog = false,
                showModuleTempsDialog = false,
                logInfo = CanTrafficLogger.getLogInfo(app)
            )
        }
    }

    fun selectTab(tab: DashboardTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == DashboardTab.SETTINGS) {
            refreshLogInfo()
        }
    }

    fun onAppVersionTapped() {
        if (_uiState.value.isDebugDiscoveryUnlocked) return
        versionTapCount++
        val remaining = 10 - versionTapCount
        when {
            remaining <= 0 -> {
                _uiState.update { it.copy(isDebugDiscoveryUnlocked = true) }
                emitToast(R.string.debug_discovery_unlocked_toast, isLong = true)
            }
            remaining in 1..3 -> {
                emitToast(app.getString(R.string.debug_discovery_countdown_toast, remaining), isLong = false)
            }
        }
    }

    fun refreshLogInfo() {
        _uiState.update {
            it.copy(
                logInfo = CanTrafficLogger.getLogInfo(app),
                currentLanguage = settingsRepository.getCurrentLanguage()
            )
        }
    }

    // region Bluetooth & CAN Loop

    fun onConnectActionClicked() {
        val state = _uiState.value
        if (state.isSelectedDeviceDemo) {
            if (state.isDemoMode) {
                disableDemoMode()
            } else {
                enableDemoMode()
            }
            return
        }

        when (state.connectionStatus) {
            ConnectionStatus.CONNECTED -> disconnect()
            ConnectionStatus.CONNECTING -> {
                retryEnabled = false
                disconnect()
            }
            ConnectionStatus.DISCONNECTED -> {
                if (state.isDemoMode) {
                    disableDemoMode(silent = true)
                }
                connect()
            }
        }
    }

    fun connect() {
        val mac = _uiState.value.deviceMac
        if (mac.isBlank() || mac == BluetoothDeviceItem.DEMO_MAC) return
        if (!bluetoothClient.isBluetoothAvailable) {
            emitToast(R.string.bluetooth_unavailable, isLong = true)
            return
        }

        connectionJob?.cancel()
        retryEnabled = true

        connectionJob = viewModelScope.launch {
            disconnectJob?.join()
            var attempt = 0
            while (isActive && retryEnabled && attempt < CanProtocol.MAX_RETRY) {
                attempt++
                _uiState.update { it.copy(connectionStatus = ConnectionStatus.CONNECTING) }

                val result = bluetoothClient.connect(mac)
                if (result.isSuccess) {
                    _uiState.update { it.copy(connectionStatus = ConnectionStatus.CONNECTED) }
                    emitToast(R.string.connected, isLong = false)
                    runCanSessionLoop()
                    return@launch
                } else {
                    emitToast(R.string.connection_failed, isLong = true)
                    if (!retryEnabled || attempt >= CanProtocol.MAX_RETRY) {
                        break
                    }
                    delay(500L)
                }
            }
            disconnectInternal()
        }
    }

    fun disconnect() {
        retryEnabled = false
        connectionJob?.cancel()
        connectionJob = null
        disconnectJob?.cancel()
        disconnectJob = viewModelScope.launch {
            disconnectInternal()
        }
    }

    private suspend fun disconnectInternal() {
        dtcScanRequested = false
        discoveryScanRequested = false
        bluetoothClient.disconnect()
        CanTrafficLogger.stopLogging()
        runCatching { notificationManagerCompat.cancel(NOTIFICATION_ID) }
        _uiState.update {
            it.copy(
                connectionStatus = ConnectionStatus.DISCONNECTED,
                carConnected = false,
                dtcScan = it.dtcScan.copy(isScanning = false),
                discoveryScan = it.discoveryScan.copy(isRunning = false),
                logInfo = CanTrafficLogger.getLogInfo(app)
            )
        }
    }

    private suspend fun runCanSessionLoop() = withContext(Dispatchers.IO) {
        try {
            CanTrafficLogger.startLogging(app, _uiState.value.telemetry.vin)
            refreshLogInfo()
            updateStatusMessage(StatusMessage.CanConnecting)

            for (command in CanProtocol.CONNECTION_COMMANDS) {
                if (!isActive) return@withContext
                sendAndParseCanCommand(command)
                if (command.length <= 6) {
                    delay(CanProtocol.COMMAND_DELAY_MS)
                }
            }

            _uiState.update { state ->
                val displayVin = state.telemetry.vin.ifBlank { "HONDA_E" }
                state.copy(
                    carConnected = true,
                    telemetry = state.telemetry.copy(vin = displayVin)
                )
            }

            delay(250L)

            while (isActive) {
                if (_uiState.value.sohTest.isRunning) {
                    runSohTestStep()
                } else if (dtcScanRequested) {
                    runDtcScan()
                } else if (discoveryScanRequested) {
                    runDiscoveryScan()
                } else {
                    isEcu15Configured = false
                    var parsedCount = 0
                    for (command in CanProtocol.LOOP_COMMANDS) {
                        if (!isActive) return@withContext
                        if (sendAndParseCanCommand(command)) {
                            parsedCount++
                        }
                        if (command.length <= 7) {
                            delay(CanProtocol.COMMAND_DELAY_MS)
                        }
                        // Retry Maintenance Minder once while still on ECU 60 if car was asleep at connect
                        if (command == "22702A" && !_uiState.value.telemetry.hasServiceIntervalData) {
                            if (sendAndParseCanCommand("227060")) {
                                parsedCount++
                            }
                            delay(CanProtocol.COMMAND_DELAY_MS)
                        }
                    }

                    val t = _uiState.value.telemetry
                    val gearName = gearString(t.computeGear(isActiveSession = true))
                    CanTrafficLogger.logInfo(
                        String.format(
                            Locale.ENGLISH,
                            "ODO=%dkm, SoC=%.1f%% (BMS=%s%%), kW=%.2f (MaxDis/Reg=%s/%skW), Volt=%.2fV, DC-Link=%sV, AC-In=%sV, Amp=%.2fA, Range=%dkm, Speed=%skm/h, RPM=%s, Torque=%sNm, Gear=%s, BatCoolant=%s°C, Cabin=%s°C, Motor=%s°C, Inv=%s°C, OBC=%s/%s°C, Pin(DC/AC)=%s/%s°C, 12V=%.2fV (%s%%, %sA)",
                            t.odo, t.soc,
                            t.socBms?.let { String.format(Locale.ENGLISH, "%.2f", it) } ?: "-",
                            t.powerKw,
                            t.maxDischargeKw?.let { String.format(Locale.ENGLISH, "%.1f", it) } ?: "-",
                            t.maxRegenKw?.let { String.format(Locale.ENGLISH, "%.1f", it) } ?: "-",
                            t.volt,
                            t.dcLinkVolt?.let { String.format(Locale.ENGLISH, "%.1f", it) } ?: "-",
                            t.obcAcVolt?.let { String.format(Locale.ENGLISH, "%.1f", it) } ?: "-",
                            t.amp, t.rangeFromDash,
                            t.speedCan?.let { String.format(Locale.ENGLISH, "%.1f", it) } ?: "-",
                            t.motorRpm?.toString() ?: "-",
                            t.motorTorqueNm?.let { String.format(Locale.ENGLISH, "%.1f", it) } ?: "-",
                            gearName,
                            t.batCoolantTemp?.let { String.format(Locale.ENGLISH, "%.1f", it) } ?: "-",
                            t.cabinTemp?.toString() ?: "-",
                            t.motorTemp?.toString() ?: "-",
                            t.invTemp?.toString() ?: "-",
                            t.obcTempA?.toString() ?: "-",
                            t.obcTempB?.toString() ?: "-",
                            t.dcPinTemp?.toString() ?: "-",
                            t.acPinTemp?.toString() ?: "-",
                            t.auxBat,
                            t.auxBatSoc?.toString() ?: "-",
                            t.auxBatAmp?.let { String.format(Locale.ENGLISH, "%.2f", it) } ?: "-"
                        )
                    )

                    if (parsedCount > 2) {
                        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                        updateStatusMessage(StatusMessage.Updated(timeStr))
                        val epoch = System.currentTimeMillis() / 1000L
                        if (lastEpochNotification + 10L < epoch) {
                            postStatusNotification()
                        }
                    } else {
                        updateStatusMessage(
                            StatusMessage.CanWaiting(CanProtocol.CAN_BUS_SCAN_INTERVAL_MS.toInt())
                        )
                        delay(CanProtocol.CAN_BUS_SCAN_INTERVAL_MS)
                    }
                }
            }
        } catch (_: CancellationException) {
            Log.d(TAG, "CAN loop cancelled")
        } catch (e: Exception) {
            Log.e(TAG, "Exception in CAN loop", e)
            updateStatusMessage(StatusMessage.CanError(e.message))
            emitToast(R.string.message_send_error, isLong = true)
            disconnectInternal()
        }
    }

    private suspend fun sendAndParseCanCommand(command: String): Boolean {
        val rawLines = bluetoothClient.sendCommandAndReadLines(
            command = command,
            timeoutMs = CanProtocol.COMMAND_RESPONSE_TIMEOUT_MS
        )
        if (rawLines.isEmpty()) return false

        val payload = CanMessageParser.reassembleResponse(rawLines)
        val sourceEcu = CanMessageParser.extractSourceEcu(rawLines)
        val result = CanMessageParser.parsePayload(_uiState.value.telemetry, payload, sourceEcu)

        if (result.detectedVin != null) {
            settingsRepository.saveVin(result.detectedVin)
            CanTrafficLogger.updateVin(result.detectedVin)
        }

        if (result.parsedValidMetric) {
            _uiState.update { state ->
                val updatedTelemetry = result.telemetry.let { t ->
                    val spd = t.effectiveSpeed
                    val cons = if (spd > 2.0) (t.powerKw / spd) * 100.0 else 0.0
                    t.copy(instantConsumption = cons)
                }
                val updatedSoh = if (state.sohTest.isRunning && state.sohTest.startOdo <= 0 && updatedTelemetry.odo > 0) {
                    state.sohTest.copy(startOdo = updatedTelemetry.odo)
                } else state.sohTest

                state.copy(
                    carConnected = true,
                    telemetry = updatedTelemetry,
                    sohTest = updatedSoh
                )
            }
        }
        return result.parsedValidMetric
    }

    private suspend fun runSohTestStep() {
        val state = _uiState.value
        if (state.sohTest.isStopping) {
            runCatching {
                CanProtocol.ECU_60_HEADER_COMMANDS.forEach { sendAndParseCanCommand(it) }
                sendAndParseCanCommand("227022") // ODO
                CanProtocol.ECU_15_HEADER_COMMANDS.forEach { sendAndParseCanCommand(it) }
                sendAndParseCanCommand("222029") // SoC
            }
            val latest = _uiState.value.telemetry
            finishSohTestCalculations(stopSoc = latest.soc, stopOdo = latest.odo)
            return
        }

        if (!isEcu15Configured) {
            CanProtocol.ECU_15_HEADER_COMMANDS.forEach { sendAndParseCanCommand(it) }
            isEcu15Configured = true
        }

        // 1. High-priority voltage & current query (DID 0x2021)
        sendAndParseCanCommand("222021")

        val now = SystemClock.elapsedRealtime()
        if (sohTestLastElapsedRealtimeMs > 0L) {
            val dtSeconds = (now - sohTestLastElapsedRealtimeMs) / 1000.0
            if (dtSeconds > 0.0 && dtSeconds < 10.0) {
                val t = _uiState.value.telemetry
                val deltaKwh = (t.powerKw * dtSeconds) / 3600.0

                _uiState.update { current ->
                    val s = current.sohTest
                    val newNet = s.totalNetEnergyKwh + deltaKwh
                    val newDis = s.totalDischargeKwh + if (deltaKwh > 0) deltaKwh else 0.0
                    val newReg = s.totalRegenKwh + if (deltaKwh < 0) abs(deltaKwh) else 0.0
                    val newSamples = s.sampleCount + 1
                    current.copy(
                        sohTest = s.copy(
                            elapsedMs = System.currentTimeMillis() - sohTestStartSysTimeMs,
                            sampleCount = newSamples,
                            totalNetEnergyKwh = newNet,
                            totalDischargeKwh = newDis,
                            totalRegenKwh = newReg
                        )
                    )
                }

                val sAfter = _uiState.value.sohTest
                CanTrafficLogger.logInfo(
                    String.format(
                        Locale.ENGLISH,
                        "[SOH_TEST] dt=%.3fs, V=%.1fV, A=%.2fA, kW=%.2f, netKwh=%.4f, samples=%d",
                        dtSeconds, t.volt, t.amp, t.powerKw, sAfter.totalNetEnergyKwh, sAfter.sampleCount
                    )
                )
            }
        }
        sohTestLastElapsedRealtimeMs = now
        sohTestCycleCounter++

        // 2. Periodic secondary diagnostics every ~40 samples (~15-16s)
        if (sohTestCycleCounter % 40 == 0) {
            runCatching {
                CanProtocol.ECU_60_HEADER_COMMANDS.forEach { sendAndParseCanCommand(it) }
                sendAndParseCanCommand("227022")
                sendAndParseCanCommand("22702A")
                sendAndParseCanCommand("227028")

                CanProtocol.ECU_01_HEADER_COMMANDS.forEach { sendAndParseCanCommand(it) }
                sendAndParseCanCommand("22202A")
                sendAndParseCanCommand("22202C")
                sendAndParseCanCommand("222028")

                CanProtocol.ECU_16_HEADER_COMMANDS.forEach { sendAndParseCanCommand(it) }
                sendAndParseCanCommand("222028")
                sendAndParseCanCommand("22202C")
                sendAndParseCanCommand("22202A")

                CanProtocol.ECU_02_HEADER_COMMANDS.forEach { sendAndParseCanCommand(it) }
                sendAndParseCanCommand("222114")
                sendAndParseCanCommand("222116")

                CanProtocol.ECU_07_HEADER_COMMANDS.forEach { sendAndParseCanCommand(it) }
                sendAndParseCanCommand("222681")

                sendAndParseCanCommand("ATRV")

                val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                updateStatusMessage(StatusMessage.Updated(timeStr))
            }
            isEcu15Configured = false
        } else if (sohTestCycleCounter % 10 == 0) {
            sendAndParseCanCommand("222029") // SoC
        }

        val epoch = System.currentTimeMillis() / 1000L
        if (lastEpochNotification + 10L < epoch) {
            postStatusNotification()
        }

        delay(300L)
    }

    private suspend fun runDiscoveryScan() {
        val total = CanProtocol.TOTAL_DISCOVERY_COMMANDS
        var completed = 0
        var probed = 0
        var hits = 0
        val aliveEcus = mutableListOf<String>()

        CanTrafficLogger.logInfo(
            "[DISCOVERY_SCAN_START] Read-only UDS ECU & DID discovery scan ($total commands across ${CanProtocol.DISCOVERY_ECU_PROBES.size} ECUs)"
        )

        try {
            for (probe in CanProtocol.DISCOVERY_ECU_PROBES) {
                if (!currentCoroutineContext().isActive) return

                for (hdrCmd in probe.headerCommands) {
                    if (!currentCoroutineContext().isActive) return
                    bluetoothClient.sendCommandAndReadLines(
                        command = hdrCmd,
                        timeoutMs = CanProtocol.COMMAND_RESPONSE_TIMEOUT_MS
                    )
                    delay(20L)
                }

                var ecuResponded = false
                for ((index, cmd) in probe.commands.withIndex()) {
                    if (!currentCoroutineContext().isActive) return

                    val rawLines = bluetoothClient.sendCommandAndReadLines(
                        command = cmd,
                        timeoutMs = 450L
                    )
                    val payload = CanMessageParser.reassembleResponse(rawLines)
                    val kind = CanMessageParser.classifyDiscoveryResponse(cmd, payload)
                    probed++
                    completed++

                    when (kind) {
                        CanMessageParser.DiscoveryResponseKind.POSITIVE -> {
                            hits++
                            if (!ecuResponded) {
                                ecuResponded = true
                                aliveEcus.add("DA${probe.ecuHex} (${probe.name})")
                            }
                            CanTrafficLogger.logInfo(
                                "[DISCOVERY_HIT] ECU=DA${probe.ecuHex} (${probe.name}) CMD=$cmd PAYLOAD=$payload"
                            )
                        }
                        CanMessageParser.DiscoveryResponseKind.NEGATIVE_UDS -> {
                            if (!ecuResponded) {
                                ecuResponded = true
                                aliveEcus.add("DA${probe.ecuHex} (${probe.name})")
                            }
                            CanTrafficLogger.logInfo(
                                "[DISCOVERY_NEG] ECU=DA${probe.ecuHex} (${probe.name}) CMD=$cmd PAYLOAD=$payload"
                            )
                        }
                        CanMessageParser.DiscoveryResponseKind.NO_ANSWER -> {
                            if (probe.skipRestIfNoAnswer && index == 0) {
                                completed += (probe.commands.size - 1)
                                _uiState.update { state ->
                                    state.copy(
                                        discoveryScan = state.discoveryScan.copy(
                                            completedCommands = completed,
                                            totalCommands = total
                                        )
                                    )
                                }
                                break
                            }
                        }
                    }

                    _uiState.update { state ->
                        state.copy(
                            discoveryScan = state.discoveryScan.copy(
                                completedCommands = completed,
                                totalCommands = total
                            )
                        )
                    }
                    delay(25L)
                }
            }

            CanTrafficLogger.logInfo(
                "[DISCOVERY_SCAN_DONE] hits=$hits, probed=$probed, aliveEcus=${aliveEcus.joinToString(", ")}"
            )
            _uiState.update { state ->
                state.copy(
                    discoveryScan = DiscoveryScanState(
                        isRunning = false,
                        completedCommands = total,
                        totalCommands = total,
                        lastHitCount = hits,
                        lastProbedCount = probed
                    ),
                    logInfo = CanTrafficLogger.getLogInfo(app)
                )
            }
            emitToast(app.getString(R.string.discovery_scan_done_toast, hits), isLong = true)
        } finally {
            discoveryScanRequested = false
            _uiState.update { state ->
                if (state.discoveryScan.isRunning) {
                    state.copy(discoveryScan = state.discoveryScan.copy(isRunning = false))
                } else state
            }
        }
    }

    fun onRunDiscoveryScanClicked() {
        val state = _uiState.value
        if (!state.carConnected || state.isDemoMode) {
            emitToast(R.string.discovery_scan_not_connected, isLong = false)
            return
        }
        if (state.sohTest.isRunning) {
            emitToast(R.string.discovery_scan_soh_running, isLong = false)
            return
        }
        if (state.discoveryScan.isRunning || discoveryScanRequested) {
            return
        }
        discoveryScanRequested = true
        _uiState.update {
            it.copy(
                discoveryScan = DiscoveryScanState(
                    isRunning = true,
                    completedCommands = 0,
                    totalCommands = CanProtocol.TOTAL_DISCOVERY_COMMANDS
                )
            )
        }
        emitToast(R.string.discovery_scan_started_toast, isLong = false)
    }

    private suspend fun runDtcScan() {
        val targets = CanProtocol.DTC_SCAN_ECUS
        val total = targets.size
        val results = mutableListOf<EcuDtcResult>()

        CanTrafficLogger.logInfo("[DTC_SCAN_START] Scanning $total Honda e ECUs (UDS 19 02 0F)")

        try {
            for ((idx, target) in targets.withIndex()) {
                if (!currentCoroutineContext().isActive) return

                for (hdrCmd in target.headerCommands) {
                    if (!currentCoroutineContext().isActive) return
                    bluetoothClient.sendCommandAndReadLines(
                        command = hdrCmd,
                        timeoutMs = CanProtocol.COMMAND_RESPONSE_TIMEOUT_MS
                    )
                    delay(20L)
                }

                val rawLines = bluetoothClient.sendCommandAndReadLines(
                    command = "19020F",
                    timeoutMs = CanProtocol.DTC_RESPONSE_TIMEOUT_MS
                )
                val (responded, dtcs) = CanMessageParser.parseDtcResponse(rawLines)
                results.add(
                    EcuDtcResult(
                        ecuHex = target.ecuHex,
                        ecuNameRes = target.nameRes,
                        dtcs = dtcs,
                        responded = responded
                    )
                )

                CanTrafficLogger.logInfo(
                    "[DTC_SCAN] ECU=DA${target.ecuHex} responded=$responded dtcs=${dtcs.joinToString(",") { it.code }.ifEmpty { "NONE" }}"
                )

                _uiState.update { state ->
                    state.copy(
                        dtcScan = state.dtcScan.copy(
                            completedEcus = idx + 1,
                            totalEcus = total
                        )
                    )
                }
                delay(30L)
            }

            val totalFaults = results.sumOf { it.dtcs.size }
            CanTrafficLogger.logInfo("[DTC_SCAN_DONE] totalFaults=$totalFaults across $total ECUs")

            _uiState.update { state ->
                state.copy(
                    dtcScan = DtcScanState(
                        isScanning = false,
                        completedEcus = total,
                        totalEcus = total,
                        results = results,
                        showDialog = true
                    ),
                    logInfo = CanTrafficLogger.getLogInfo(app)
                )
            }
        } finally {
            dtcScanRequested = false
            _uiState.update { state ->
                if (state.dtcScan.isScanning) {
                    state.copy(dtcScan = state.dtcScan.copy(isScanning = false))
                } else state
            }
        }
    }

    fun onReadDtcClicked() {
        val state = _uiState.value
        if (state.isDemoMode) {
            val demoResults = CanProtocol.DTC_SCAN_ECUS.map { target ->
                EcuDtcResult(
                    ecuHex = target.ecuHex,
                    ecuNameRes = target.nameRes,
                    dtcs = emptyList(),
                    responded = true
                )
            }
            _uiState.update {
                it.copy(
                    dtcScan = DtcScanState(
                        isScanning = false,
                        completedEcus = demoResults.size,
                        totalEcus = demoResults.size,
                        results = demoResults,
                        showDialog = true
                    )
                )
            }
            return
        }
        if (!state.carConnected) {
            emitToast(R.string.dtc_not_connected, isLong = false)
            return
        }
        if (state.sohTest.isRunning) {
            emitToast(R.string.dtc_soh_running, isLong = false)
            return
        }
        if (state.dtcScan.isScanning || dtcScanRequested) {
            return
        }
        dtcScanRequested = true
        _uiState.update {
            it.copy(
                dtcScan = DtcScanState(
                    isScanning = true,
                    completedEcus = 0,
                    totalEcus = CanProtocol.DTC_SCAN_ECUS.size,
                    results = it.dtcScan.results,
                    showDialog = false
                )
            )
        }
        emitToast(R.string.dtc_scan_started_toast, isLong = false)
    }

    fun dismissDtcDialog() {
        _uiState.update { it.copy(dtcScan = it.dtcScan.copy(showDialog = false)) }
    }

    // endregion

    // region SoH Test Controls

    fun onToggleSohTestClicked() {
        val state = _uiState.value
        if (!state.sohTest.isRunning) {
            if (!state.carConnected && !state.isDemoMode) {
                emitToast(R.string.soh_test_not_connected, isLong = false)
                return
            }
            startSohTest()
        } else {
            stopSohTest()
        }
    }

    @SuppressLint("WakelockTimeout")
    private fun startSohTest() {
        val state = _uiState.value
        if (!state.carConnected && !state.isDemoMode) {
            emitToast(R.string.soh_test_not_connected, isLong = false)
            return
        }

        val pm = app.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm != null && (wakeLock == null || wakeLock?.isHeld == false)) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HondaEScanner:SohTestWakeLock").apply {
                acquire(4 * 3600 * 1000L)
            }
        }

        sohTestStartSysTimeMs = System.currentTimeMillis()
        sohTestLastElapsedRealtimeMs = 0L
        sohTestCycleCounter = 0
        isEcu15Configured = false

        var currentSoc = state.telemetry.soc
        var currentOdo = state.telemetry.odo
        if (state.isDemoMode) {
            if (currentSoc < 25.0) currentSoc = 76.50
            if (currentOdo <= 0) currentOdo = 15000
        }
        val startSoc = if (currentSoc > 0.0) currentSoc else 76.5
        val startOdo = if (currentOdo > 0) currentOdo else 0

        CanTrafficLogger.logInfo(
            String.format(Locale.ENGLISH, "[SOH_TEST_STARTED] StartSoC=%.2f%%, StartOdo=%dkm", startSoc, startOdo)
        )

        _uiState.update { current ->
            current.copy(
                telemetry = current.telemetry.copy(soc = currentSoc, odo = currentOdo),
                sohTest = SohTestState(
                    isRunning = true,
                    isStopping = false,
                    showLiveCard = true,
                    startSoc = startSoc,
                    startOdo = startOdo,
                    result = null
                )
            )
        }
    }

    private fun stopSohTest() {
        releaseWakeLock()
        val state = _uiState.value

        if (state.isDemoMode) {
            var s = state.sohTest
            val currentDemoDeltaOdo = if (state.telemetry.odo > s.startOdo) state.telemetry.odo - s.startOdo else 0
            if (s.sampleCount < 10 || currentDemoDeltaOdo < 1) {
                s = s.copy(
                    sampleCount = max(s.sampleCount, 38),
                    totalNetEnergyKwh = 0.30,
                    totalRegenKwh = 0.04,
                    totalDischargeKwh = 0.34
                )
            }
            val demoDeltaOdo = max(2, currentDemoDeltaOdo)
            val stopOdo = s.startOdo + demoDeltaOdo
            val targetNetCapacity = 26.39
            val calcDeltaSoc = max(1.05, (((s.totalNetEnergyKwh / targetNetCapacity) * 100.0) * 100.0).roundToInt() / 100.0)
            val stopSoc = ((s.startSoc - calcDeltaSoc) * 100.0).roundToInt() / 100.0

            _uiState.update {
                it.copy(
                    telemetry = it.telemetry.copy(odo = stopOdo, soc = stopSoc),
                    sohTest = s.copy(isRunning = false)
                )
            }
            finishSohTestCalculations(stopSoc = stopSoc, stopOdo = stopOdo)
        } else if (state.connectionStatus == ConnectionStatus.CONNECTED && state.carConnected) {
            _uiState.update {
                it.copy(sohTest = it.sohTest.copy(isStopping = true))
            }
        } else {
            finishSohTestCalculations(
                stopSoc = state.telemetry.soc,
                stopOdo = state.telemetry.odo
            )
        }
    }

    private fun finishSohTestCalculations(stopSoc: Double, stopOdo: Int) {
        val state = _uiState.value
        val s = state.sohTest

        var rawDurationMs = System.currentTimeMillis() - sohTestStartSysTimeMs
        if (state.isDemoMode && s.sampleCount >= 40 && rawDurationMs < 15_000L) {
            rawDurationMs = s.sampleCount * 400L
        }

        val deltaSocPct = s.startSoc - stopSoc
        val deltaKmCan = if (stopOdo > 0 && s.startOdo > 0 && stopOdo >= s.startOdo) stopOdo - s.startOdo else 0
        val netEnergyKwh = s.totalNetEnergyKwh

        CanTrafficLogger.logInfo(
            String.format(
                Locale.ENGLISH,
                "[SOH_TEST_STOPPED] StopSoC=%.2f%%, StopOdo=%dkm, ΔSoC=%.2f%%, ΔkmOdo=%dkm, netKwh=%.4f, samples=%d",
                stopSoc, stopOdo, deltaSocPct, deltaKmCan, netEnergyKwh, s.sampleCount
            )
        )

        val result = if (deltaSocPct >= 1.0) {
            val deltaSocRatio = deltaSocPct / 100.0
            val cNettoKwh = netEnergyKwh / deltaSocRatio
            val calculatedSohPct = (cNettoKwh / CanProtocol.HONDA_E_NET_CAPACITY_KWH) * 100.0
            val avgConsumption = if (deltaKmCan > 0) (netEnergyKwh / deltaKmCan.toDouble()) * 100.0 else null

            SohTestResult(
                calculatedSohPct = calculatedSohPct,
                cNettoKwh = cNettoKwh,
                deltaSocPct = deltaSocPct,
                startSoc = s.startSoc,
                stopSoc = stopSoc,
                netEnergyKwh = netEnergyKwh,
                dischargeKwh = s.totalDischargeKwh,
                regenKwh = s.totalRegenKwh,
                canDeltaKm = deltaKmCan,
                startOdo = s.startOdo,
                stopOdo = stopOdo,
                avgConsumptionKwh100km = avgConsumption,
                durationMs = rawDurationMs,
                sampleCount = s.sampleCount
            )
        } else {
            emitToast(R.string.soh_test_not_enough_soc, isLong = true)
            null
        }

        _uiState.update { current ->
            current.copy(
                sohTest = current.sohTest.copy(
                    isRunning = false,
                    isStopping = false,
                    elapsedMs = rawDurationMs,
                    stopSoc = stopSoc,
                    stopOdo = stopOdo,
                    result = result
                )
            )
        }
    }

    // endregion

    // region Demo Mode

    private fun enableDemoMode() {
        retryEnabled = false
        connectionJob?.cancel()
        connectionJob = null
        demoJob?.cancel()

        val initialTelemetry = demoSimulator.reset()
        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

        _uiState.update {
            it.copy(
                isDemoMode = true,
                carConnected = false,
                connectionStatus = ConnectionStatus.CONNECTED,
                telemetry = initialTelemetry,
                statusMessage = StatusMessage.UpdatedDemo(timeStr)
            )
        }
        emitToast(R.string.demo_active_toast, isLong = false)

        demoJob = viewModelScope.launch {
            var tick = 0
            while (isActive && _uiState.value.isDemoMode) {
                val runningSoh = _uiState.value.sohTest.isRunning
                delay(if (runningSoh) 400L else 600L)
                tick++

                if (_uiState.value.sohTest.isRunning) {
                    val elapsed = System.currentTimeMillis() - sohTestStartSysTimeMs
                    val (nextTel, nextSoh) = demoSimulator.stepSohTest(
                        telemetry = _uiState.value.telemetry,
                        sohState = _uiState.value.sohTest,
                        elapsedMs = elapsed
                    )
                    _uiState.update { state ->
                        val msg = if (nextSoh.sampleCount % 38 == 0) {
                            StatusMessage.UpdatedDemo(
                                SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                            )
                        } else state.statusMessage
                        state.copy(telemetry = nextTel, sohTest = nextSoh, statusMessage = msg)
                    }
                } else {
                    val nextTel = demoSimulator.stepOverview(_uiState.value.telemetry)
                    val nowStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                    _uiState.update { state ->
                        state.copy(
                            telemetry = nextTel,
                            statusMessage = StatusMessage.UpdatedDemo(nowStr)
                        )
                    }
                }

                if (tick % 6 == 0) {
                    postStatusNotification()
                }
            }
        }
    }

    private fun disableDemoMode(silent: Boolean = false) {
        demoJob?.cancel()
        demoJob = null
        if (_uiState.value.sohTest.isRunning) {
            stopSohTest()
        }
        runCatching { notificationManagerCompat.cancel(NOTIFICATION_ID) }

        val savedVin = if (_uiState.value.isSelectedDeviceDemo) "" else settingsRepository.getSavedVin().orEmpty()
        _uiState.update {
            it.copy(
                isDemoMode = false,
                carConnected = false,
                connectionStatus = ConnectionStatus.DISCONNECTED,
                telemetry = VehicleTelemetry(vin = savedVin),
                sohTest = SohTestState(),
                dtcScan = DtcScanState(),
                statusMessage = StatusMessage.Idle
            )
        }
        if (!silent) {
            emitToast(R.string.demo_stopped_toast, isLong = false)
        }
    }

    // endregion

    // region Dialogs & Settings

    fun onShowCellsClicked() {
        if (!_uiState.value.telemetry.hasCellVoltageData) {
            emitToast(R.string.cells_no_data, isLong = false)
            return
        }
        _uiState.update { it.copy(showCellsDialog = true) }
    }

    fun dismissCellsDialog() {
        _uiState.update { it.copy(showCellsDialog = false) }
    }

    fun onShowModuleTempsClicked() {
        if (!_uiState.value.telemetry.hasModuleTempData) {
            emitToast(R.string.module_temps_no_data, isLong = false)
            return
        }
        _uiState.update { it.copy(showModuleTempsDialog = true) }
    }

    fun dismissModuleTempsDialog() {
        _uiState.update { it.copy(showModuleTempsDialog = false) }
    }

    fun onLanguageSelected(language: AppLanguage, activity: android.app.Activity?) {
        settingsRepository.setLanguage(language, activity)
        _uiState.update { it.copy(currentLanguage = language) }
    }

    fun onThemeModeSelected(mode: AppThemeMode) {
        settingsRepository.setThemeMode(mode)
    }

    fun prepareShareLogUri(): Uri? {
        val uri = CanTrafficLogger.getShareUri(app)
        refreshLogInfo()
        if (uri == null) {
            emitToast(R.string.no_log_to_export, isLong = false)
        }
        return uri
    }

    fun notifySohTestBackBlocked() {
        emitToast(R.string.soh_test_locked_toast, isLong = false)
    }

    fun notifySohTestDeviceSwitchBlocked() {
        emitToast(R.string.soh_test_switch_device_locked_toast, isLong = false)
    }

    fun notifyShareLogError(message: String) {
        emitToast(app.getString(R.string.log_export_error, message), isLong = true)
    }

    // endregion

    // region Notifications & Helpers

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            app.getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = app.getString(R.string.channel_description)
        }
        val manager = app.getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(channel)
    }

    private fun postStatusNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }
        try {
            val state = _uiState.value
            val t = state.telemetry
            val s = state.sohTest

            val contentIntent = Intent(app, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                app,
                0,
                contentIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val contentText = if (s.isRunning) {
                String.format(
                    Locale.ENGLISH,
                    app.getString(R.string.notification_soh_test_format),
                    s.totalNetEnergyKwh,
                    max(0.0, s.startSoc - t.soc),
                    t.powerKw
                )
            } else {
                String.format(
                    Locale.ENGLISH,
                    app.getString(R.string.notification_status_format),
                    t.soc,
                    t.powerKw,
                    t.rangeFromDash
                )
            }

            val notification = NotificationCompat.Builder(app, NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(NOTIFICATION_ACCENT_COLOR)
                .setContentTitle(app.getString(R.string.app_name))
                .setContentText(contentText)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()

            notificationManagerCompat.notify(NOTIFICATION_ID, notification)
            lastEpochNotification = System.currentTimeMillis() / 1000L
        } catch (e: Exception) {
            Log.e(TAG, "Notification post error", e)
        }
    }

    private fun gearString(gear: cz.helicode.hondaescanner.model.DriveGear): String = when (gear) {
        cz.helicode.hondaescanner.model.DriveGear.PARK -> app.getString(R.string.gear_park)
        cz.helicode.hondaescanner.model.DriveGear.DRIVE -> app.getString(R.string.gear_drive)
        cz.helicode.hondaescanner.model.DriveGear.REVERSE -> app.getString(R.string.gear_reverse)
        cz.helicode.hondaescanner.model.DriveGear.NEUTRAL -> app.getString(R.string.gear_neutral)
        cz.helicode.hondaescanner.model.DriveGear.UNKNOWN -> app.getString(R.string.gear_placeholder)
    }

    private fun updateStatusMessage(message: StatusMessage) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    private fun emitToast(resId: Int, isLong: Boolean) {
        emitToast(app.getString(resId), isLong)
    }

    private fun emitToast(message: String, isLong: Boolean) {
        _toastEvents.tryEmit(ToastEvent(message = message, isLong = isLong))
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    fun cleanupSession() {
        retryEnabled = false
        connectionJob?.cancel()
        disconnectJob?.cancel()
        demoJob?.cancel()
        releaseWakeLock()
        CanTrafficLogger.stopLogging()
        bluetoothClient.closeBlocking()
        runCatching { notificationManagerCompat.cancel(NOTIFICATION_ID) }
    }

    override fun onCleared() {
        cleanupSession()
    }
}
