package cz.helicode.hondaescanner.ui.dashboard.tabs

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.ui.components.AdaptiveTwoColumnScrollLayout
import cz.helicode.hondaescanner.ui.components.MetricRow
import cz.helicode.hondaescanner.ui.components.SectionCard
import cz.helicode.hondaescanner.ui.dashboard.DashboardUiState
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import cz.helicode.hondaescanner.util.formatAmbientTemp
import cz.helicode.hondaescanner.util.formatAuxIbs
import cz.helicode.hondaescanner.util.formatAuxVoltage
import cz.helicode.hondaescanner.util.formatBatteryCurrent
import cz.helicode.hondaescanner.util.formatBatteryTemp
import cz.helicode.hondaescanner.util.formatBatteryVoltage
import cz.helicode.hondaescanner.util.formatCellVoltageDeltaTwoLine
import cz.helicode.hondaescanner.util.formatInstantConsumption
import cz.helicode.hondaescanner.util.formatIntTemp
import cz.helicode.hondaescanner.util.formatOdo
import cz.helicode.hondaescanner.util.formatPower
import cz.helicode.hondaescanner.util.formatRange
import cz.helicode.hondaescanner.util.formatSoc
import cz.helicode.hondaescanner.util.formatSoh

/**
 * 1. OVERVIEW SUB-TAB: Concise at-a-glance summary with the most important daily metrics.
 */
@Composable
fun OverviewSummaryTab(
    uiState: DashboardUiState,
    scrollState: ScrollState = rememberScrollState()
) {
    val colors = HondaTheme.colors
    val t = uiState.telemetry
    val isActiveSession = uiState.carConnected || uiState.isDemoMode

    val socText = formatSoc(t.soc)
    val sohText = formatSoh(t.soh)
    val odoText = formatOdo(t.odo)
    val rangeText = formatRange(t.rangeFromDash)
    val (powerText, powerColor) = formatPower(t)
    val (consumptionText, consumptionColor) = formatInstantConsumption(t, isActiveSession)
    val ampText = formatBatteryCurrent(t)
    val voltText = formatBatteryVoltage(t)
    val cellDeltaTwoLine = formatCellVoltageDeltaTwoLine(t)
    val batTempText = formatBatteryTemp(t)
    val (auxText, auxColor) = formatAuxVoltage(t)
    val (auxIbsText, auxIbsColor) = formatAuxIbs(t)
    val ambientTempText = formatAmbientTemp(t)
    val cabinTempText = formatIntTemp(t.cabinTemp)

    AdaptiveTwoColumnScrollLayout(
        scrollState = scrollState,
        leftColumn = {
            SectionCard(title = stringResource(R.string.overview_card_summary)) {
                MetricRow(label = stringResource(R.string.soc_dash_title), value = socText, valueColor = colors.accent)
                MetricRow(label = stringResource(R.string.soh), value = sohText)
                MetricRow(label = stringResource(R.string.odo), value = odoText)
                MetricRow(label = stringResource(R.string.range_dash_title), value = rangeText)
                MetricRow(label = stringResource(R.string.power_instant_title), value = powerText, valueColor = powerColor)
                MetricRow(label = stringResource(R.string.consumption_instant_title), value = consumptionText, valueColor = consumptionColor)
                MetricRow(label = stringResource(R.string.battery_current_title), value = ampText)
                MetricRow(label = stringResource(R.string.battery_voltage_title), value = voltText)
                MetricRow(label = stringResource(R.string.cell_delta_title), value = cellDeltaTwoLine, showDivider = false)
            }
        },
        rightColumn = {
            SectionCard(title = stringResource(R.string.overview_card_temps_12v)) {
                MetricRow(label = stringResource(R.string.bat_temp_title), value = batTempText)
                MetricRow(label = stringResource(R.string.aux_bat), value = auxText, valueColor = auxColor)
                MetricRow(label = stringResource(R.string.aux_bat_ibs_title), value = auxIbsText, valueColor = auxIbsColor)
                MetricRow(label = stringResource(R.string.amb_temp), value = ambientTempText)
                MetricRow(label = stringResource(R.string.cabin_temp_title), value = cabinTempText, showDivider = false)
            }
        }
    )
}
