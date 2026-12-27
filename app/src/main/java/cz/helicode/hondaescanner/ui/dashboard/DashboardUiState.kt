package cz.helicode.hondaescanner.ui.dashboard

import cz.helicode.hondaescanner.model.BluetoothDeviceItem
import cz.helicode.hondaescanner.model.ConnectionStatus
import cz.helicode.hondaescanner.model.DtcScanState
import cz.helicode.hondaescanner.model.StatusMessage
import cz.helicode.hondaescanner.model.VehicleTelemetry

enum class DashboardTab {
    OVERVIEW,
    BATTERY,
    TEMPERATURES,
    POWER,
    VEHICLE,
    SOH_TEST,
    SETTINGS
}

data class DashboardUiState(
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
    val dtcScan: DtcScanState = DtcScanState(),
    val showCellsDialog: Boolean = false,
    val showModuleTempsDialog: Boolean = false
)
