package cz.helicode.hondaescanner.ui.dashboard.tabs

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.ui.components.AdaptiveTwoColumnScrollLayout
import cz.helicode.hondaescanner.ui.components.HondaActionButton
import cz.helicode.hondaescanner.ui.components.MetricRow
import cz.helicode.hondaescanner.ui.components.SectionCard
import cz.helicode.hondaescanner.ui.dashboard.DashboardUiState
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import cz.helicode.hondaescanner.util.formatOdo
import cz.helicode.hondaescanner.util.formatServiceDays

/**
 * 5. VEHICLE & SERVICE SUB-TAB: ODO, VIN, Maintenance Minder service intervals, and 10-ECU DTC diagnostics.
 */
@Composable
fun VehicleTab(
    uiState: DashboardUiState,
    scrollState: ScrollState = rememberScrollState(),
    onReadDtcClick: () -> Unit
) {
    val colors = HondaTheme.colors
    val t = uiState.telemetry
    val dtc = uiState.dtcScan

    val odoText = formatOdo(t.odo)
    val vinText = if (t.vin.isNotBlank() && t.vin != "HONDA_E") t.vin else "---"

    val inspectionText = formatServiceDays(t.serviceDaysInspection)
    val cabinFilterText = formatServiceDays(t.serviceDaysCabinFilter)
    val brakeFluidText = formatServiceDays(t.serviceDaysBrakeFluid)
    val transmissionText = formatServiceDays(t.serviceDaysTransmission)

    val dtcButtonText = if (dtc.isScanning) {
        stringResource(R.string.dtc_scanning_button, dtc.completedEcus, dtc.totalEcus.coerceAtLeast(1))
    } else {
        stringResource(R.string.btn_read_dtc)
    }

    AdaptiveTwoColumnScrollLayout(
        scrollState = scrollState,
        leftColumn = {
            SectionCard(title = stringResource(R.string.vehicle_card_identity)) {
                MetricRow(label = stringResource(R.string.odo), value = odoText)
                MetricRow(label = stringResource(R.string.vin), value = vinText, showDivider = false)
            }

            SectionCard(
                title = stringResource(R.string.vehicle_card_service),
                description = stringResource(R.string.vehicle_card_service_desc)
            ) {
                MetricRow(label = stringResource(R.string.service_inspection_title), value = inspectionText)
                MetricRow(label = stringResource(R.string.service_cabin_filter_title), value = cabinFilterText)
                MetricRow(label = stringResource(R.string.service_brake_fluid_title), value = brakeFluidText)
                MetricRow(label = stringResource(R.string.service_transmission_title), value = transmissionText, showDivider = false)
            }
        },
        rightColumn = {
            SectionCard(
                title = stringResource(R.string.vehicle_card_dtc),
                description = stringResource(R.string.vehicle_card_dtc_desc)
            ) {
                HondaActionButton(
                    text = dtcButtonText,
                    onClick = onReadDtcClick,
                    enabled = !dtc.isScanning,
                    containerColor = colors.highlight,
                    contentColor = colors.accent
                )
            }
        }
    )
}
