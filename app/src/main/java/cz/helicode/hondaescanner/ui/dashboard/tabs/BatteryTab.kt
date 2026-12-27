package cz.helicode.hondaescanner.ui.dashboard.tabs

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.model.ChargingConnection
import cz.helicode.hondaescanner.ui.components.AdaptiveTwoColumnScrollLayout
import cz.helicode.hondaescanner.ui.components.HondaActionButton
import cz.helicode.hondaescanner.ui.components.MetricRow
import cz.helicode.hondaescanner.ui.components.SectionCard
import cz.helicode.hondaescanner.ui.dashboard.DashboardUiState
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import cz.helicode.hondaescanner.util.formatAuxIbs
import cz.helicode.hondaescanner.util.formatAuxVoltage
import cz.helicode.hondaescanner.util.formatBatteryCurrent
import cz.helicode.hondaescanner.util.formatBatteryVoltage
import cz.helicode.hondaescanner.util.formatCellVoltageDeltaTwoLine
import cz.helicode.hondaescanner.util.formatRange
import cz.helicode.hondaescanner.util.formatSoc
import cz.helicode.hondaescanner.util.formatSoh
import java.util.Locale
import kotlin.math.abs

/**
 * 2. BATTERY SUB-TAB: All HV & 12V battery metrics, charging status, voltages, currents, and 192-cell detail view.
 */
@Composable
fun BatteryTab(
    uiState: DashboardUiState,
    scrollState: ScrollState = rememberScrollState(),
    onShowCellsClick: () -> Unit
) {
    val colors = HondaTheme.colors
    val t = uiState.telemetry

    val socText = formatSoc(t.soc)
    val socBmsText = t.socBms?.let {
        String.format(Locale.ENGLISH, "%.2f %%", it)
    } ?: stringResource(R.string.soc_placeholder)

    val socDeltaTwoLine = if (t.socMin > 0 && t.socMax > 0) {
        String.format(Locale.ENGLISH, "%.2f %%\n(%.2f %% / %.2f %%)", t.socDelta, t.socMin, t.socMax)
    } else stringResource(R.string.soc_delta_two_line_placeholder)

    val cellDeltaTwoLine = formatCellVoltageDeltaTwoLine(t)
    val sohText = formatSoh(t.soh)
    val energyText = if (t.usableEnergyKwh > 0) String.format(Locale.ENGLISH, "%.1f kWh", t.usableEnergyKwh)
    else stringResource(R.string.remaining_energy_placeholder)
    val rangeText = formatRange(t.rangeFromDash)

    val chargingLabel = if (t.isCharging) {
        when (t.chargingConnection) {
            ChargingConnection.DC -> stringResource(R.string.charging_dc)
            else -> stringResource(R.string.charging_ac)
        }
    } else {
        stringResource(R.string.not_charging)
    }
    val chargingColor = if (t.isCharging) colors.charging else colors.textPrimary

    val isReceivingCharge = t.isCharging || (t.powerKw < -0.1 && (t.chargingConnection != ChargingConnection.NC || uiState.isDemoMode))
    val chargePowerText = if (isReceivingCharge) {
        String.format(Locale.ENGLISH, "+%.2f kW", abs(t.powerKw))
    } else stringResource(R.string.kw_placeholder)
    val chargePowerColor = if (isReceivingCharge) colors.charging else colors.textPrimary

    val ampText = formatBatteryCurrent(t)
    val voltText = formatBatteryVoltage(t)
    val dcLinkVoltText = t.dcLinkVolt?.let {
        String.format(Locale.ENGLISH, "%.1f V", it)
    } ?: stringResource(R.string.volt_placeholder)
    val obcAcVoltText = t.obcAcVolt?.let {
        String.format(Locale.ENGLISH, "%.1f V", it)
    } ?: stringResource(R.string.volt_placeholder)

    val (auxText, auxColor) = formatAuxVoltage(t)
    val (auxIbsText, auxIbsColor) = formatAuxIbs(t)

    AdaptiveTwoColumnScrollLayout(
        scrollState = scrollState,
        leftColumn = {
            SectionCard(title = stringResource(R.string.battery_and_range)) {
                MetricRow(label = stringResource(R.string.soc_dash_title), value = socText, valueColor = colors.accent)
                MetricRow(label = stringResource(R.string.soc_bms_title), value = socBmsText)
                MetricRow(label = stringResource(R.string.soc_delta_title), value = socDeltaTwoLine)
                MetricRow(label = stringResource(R.string.cell_delta_title), value = cellDeltaTwoLine, showDivider = false)

                Spacer(modifier = Modifier.height(6.dp))
                HondaActionButton(
                    text = stringResource(R.string.btn_show_cells),
                    onClick = onShowCellsClick,
                    containerColor = colors.highlight,
                    contentColor = colors.accent
                )
                Spacer(modifier = Modifier.height(8.dp))

                MetricRow(label = stringResource(R.string.soh), value = sohText)
                MetricRow(label = stringResource(R.string.remaining_energy), value = energyText)
                MetricRow(label = stringResource(R.string.range_dash_title), value = rangeText, showDivider = false)
            }
        },
        rightColumn = {
            SectionCard(title = stringResource(R.string.battery_card_charging)) {
                MetricRow(label = stringResource(R.string.charging_status_title), value = chargingLabel, valueColor = chargingColor)
                MetricRow(label = stringResource(R.string.charge_power_title), value = chargePowerText, valueColor = chargePowerColor)
                MetricRow(label = stringResource(R.string.battery_current_title), value = ampText)
                MetricRow(label = stringResource(R.string.battery_voltage_title), value = voltText)
                MetricRow(label = stringResource(R.string.obc_dc_link_title), value = dcLinkVoltText)
                MetricRow(label = stringResource(R.string.obc_ac_volt_title), value = obcAcVoltText, showDivider = false)
            }

            SectionCard(title = stringResource(R.string.battery_card_aux_12v)) {
                MetricRow(label = stringResource(R.string.aux_bat), value = auxText, valueColor = auxColor)
                MetricRow(
                    label = stringResource(R.string.aux_bat_ibs_title),
                    value = auxIbsText,
                    valueColor = auxIbsColor,
                    showDivider = false
                )
            }
        }
    )
}
