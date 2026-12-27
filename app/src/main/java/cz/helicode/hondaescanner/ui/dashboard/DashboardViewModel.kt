package cz.helicode.hondaescanner.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.data.repository.VehicleSessionRepository
import cz.helicode.hondaescanner.data.repository.VehicleSessionState
import cz.helicode.hondaescanner.model.BluetoothDeviceItem
import cz.helicode.hondaescanner.model.ToastEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val app: Application,
    private val sessionRepository: VehicleSessionRepository
) : AndroidViewModel(app) {

    private data class DashboardLocalState(
        val selectedTab: DashboardTab = DashboardTab.OVERVIEW,
        val showCellsDialog: Boolean = false,
        val showModuleTempsDialog: Boolean = false
    )

    private val localState = MutableStateFlow(DashboardLocalState())

    private val _toastEvents = MutableSharedFlow<ToastEvent>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<ToastEvent> = _toastEvents.asSharedFlow()

    val uiState: StateFlow<DashboardUiState> = combine(
        sessionRepository.state,
        localState,
        ::combineToUiState
    )
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = combineToUiState(sessionRepository.state.value, localState.value)
        )

    fun refreshPairedDevices(notifyIfUnavailable: Boolean = false) {
        sessionRepository.refreshPairedDevices(notifyIfUnavailable)
    }

    fun selectDevice(device: BluetoothDeviceItem) {
        if (sessionRepository.selectDevice(device)) {
            localState.update {
                it.copy(showCellsDialog = false, showModuleTempsDialog = false)
            }
        }
    }

    fun selectTab(tab: DashboardTab) {
        localState.update { it.copy(selectedTab = tab) }
    }

    fun onConnectActionClicked() {
        sessionRepository.onConnectActionClicked()
    }

    fun onReadDtcClicked() {
        sessionRepository.onReadDtcClicked()
    }

    fun dismissDtcDialog() {
        sessionRepository.dismissDtcDialog()
    }

    fun onShowCellsClicked() {
        if (!sessionRepository.state.value.telemetry.hasCellVoltageData) {
            emitToast(R.string.cells_no_data, isLong = false)
            return
        }
        localState.update { it.copy(showCellsDialog = true) }
    }

    fun dismissCellsDialog() {
        localState.update { it.copy(showCellsDialog = false) }
    }

    fun onShowModuleTempsClicked() {
        if (!sessionRepository.state.value.telemetry.hasModuleTempData) {
            emitToast(R.string.module_temps_no_data, isLong = false)
            return
        }
        localState.update { it.copy(showModuleTempsDialog = true) }
    }

    fun dismissModuleTempsDialog() {
        localState.update { it.copy(showModuleTempsDialog = false) }
    }

    fun notifySohTestBackBlocked() {
        emitToast(R.string.soh_test_locked_toast, isLong = false)
    }

    fun notifySohTestDeviceSwitchBlocked() {
        emitToast(R.string.soh_test_switch_device_locked_toast, isLong = false)
    }

    override fun onCleared() {
        sessionRepository.cleanupSession()
    }

    private fun combineToUiState(
        session: VehicleSessionState,
        local: DashboardLocalState
    ): DashboardUiState = DashboardUiState(
        deviceName = session.deviceName,
        deviceMac = session.deviceMac,
        isSelectedDeviceDemo = session.isSelectedDeviceDemo,
        pairedDevices = session.pairedDevices,
        isBluetoothAvailable = session.isBluetoothAvailable,
        connectionStatus = session.connectionStatus,
        carConnected = session.carConnected,
        isDemoMode = session.isDemoMode,
        statusMessage = session.statusMessage,
        selectedTab = local.selectedTab,
        telemetry = session.telemetry,
        dtcScan = session.dtcScan,
        showCellsDialog = local.showCellsDialog,
        showModuleTempsDialog = local.showModuleTempsDialog
    )

    private fun emitToast(resId: Int, isLong: Boolean) {
        _toastEvents.tryEmit(ToastEvent(message = app.getString(resId), isLong = isLong))
    }
}
