package cz.helicode.hondaescanner.ui.sohtest

import cz.helicode.hondaescanner.model.SohTestState
import cz.helicode.hondaescanner.model.VehicleTelemetry

data class SohTestUiState(
    val sohTest: SohTestState = SohTestState(),
    val telemetry: VehicleTelemetry = VehicleTelemetry(),
    val isDemoMode: Boolean = false,
    val carConnected: Boolean = false
)
