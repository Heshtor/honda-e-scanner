package cz.helicode.hondaescanner.ui.sohtest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.helicode.hondaescanner.data.repository.VehicleSessionRepository
import cz.helicode.hondaescanner.data.repository.VehicleSessionState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SohTestViewModel @Inject constructor(
    private val sessionRepository: VehicleSessionRepository
) : ViewModel() {

    val uiState: StateFlow<SohTestUiState> = sessionRepository.state
        .map(::mapSessionToUiState)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = mapSessionToUiState(sessionRepository.state.value)
        )

    fun onToggleSohTestClicked() {
        sessionRepository.onToggleSohTestClicked()
    }

    private fun mapSessionToUiState(session: VehicleSessionState): SohTestUiState = SohTestUiState(
        sohTest = session.sohTest,
        telemetry = session.telemetry,
        isDemoMode = session.isDemoMode,
        carConnected = session.carConnected
    )
}
