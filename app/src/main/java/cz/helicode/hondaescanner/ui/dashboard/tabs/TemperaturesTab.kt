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
import cz.helicode.hondaescanner.ui.components.AdaptiveTwoColumnScrollLayout
import cz.helicode.hondaescanner.ui.components.HondaActionButton
import cz.helicode.hondaescanner.ui.components.MetricRow
import cz.helicode.hondaescanner.ui.components.SectionCard
import cz.helicode.hondaescanner.ui.dashboard.DashboardUiState
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import cz.helicode.hondaescanner.util.formatAmbientTemp
import cz.helicode.hondaescanner.util.formatBatteryTemp
import cz.helicode.hondaescanner.util.formatIntTemp
import java.util.Locale

/**
 * 3. TEMPERATURES SUB-TAB: All traction battery (12 modules), thermal loop, cabin, drivetrain & charging temperatures.
 */
@Composable
fun TemperaturesTab(
    uiState: DashboardUiState,
    scrollState: ScrollState = rememberScrollState(),
    onShowModuleTempsClick: () -> Unit
) {
    val colors = HondaTheme.colors
    val t = uiState.telemetry

    val hasBatTemp = t.batTemp > -50.0 && (t.batTempMin > -50.0 || t.batTempMax > -50.0)
    val batTempText = formatBatteryTemp(t)
    val batTempDeltaTwoLine = if (hasBatTemp) {
        val minVal = if (t.batTempMin != t.batTempMax) t.batTempMin else t.batTemp
        val maxVal = if (t.batTempMin != t.batTempMax) t.batTempMax else t.batTemp
        val spreadVal = if (t.batTempMin != t.batTempMax) t.batTempSpread else 0.0
        String.format(Locale.ENGLISH, "%.1f °C\n(%.1f °C / %.1f °C)", spreadVal, minVal, maxVal)
    } else stringResource(R.string.temp_delta_two_line_placeholder)

    val batCoolantTempText = t.batCoolantTemp?.let {
        String.format(Locale.ENGLISH, "%.1f °C", it)
    } ?: stringResource(R.string.temp_placeholder)
    val ambientTempText = formatAmbientTemp(t)
    val cabinTempText = formatIntTemp(t.cabinTemp)
    val motorTempText = formatIntTemp(t.motorTemp)
    val inverterTempText = formatIntTemp(t.invTemp)
    val obcTempText = if (t.obcTempA != null && t.obcTempB != null) {
        String.format(Locale.ENGLISH, "%d °C / %d °C", t.obcTempA, t.obcTempB)
    } else stringResource(R.string.temp_range_placeholder)
    val chargingPinTempText = if (t.dcPinTemp != null && t.acPinTemp != null) {
        String.format(Locale.ENGLISH, "%d °C / %d °C", t.dcPinTemp, t.acPinTemp)
    } else stringResource(R.string.temp_range_placeholder)

    AdaptiveTwoColumnScrollLayout(
        scrollState = scrollState,
        leftColumn = {
            SectionCard(title = stringResource(R.string.temps_card_battery)) {
                MetricRow(label = stringResource(R.string.bat_temp_title), value = batTempText)
                MetricRow(label = stringResource(R.string.bat_temp_delta_title), value = batTempDeltaTwoLine, showDivider = false)

                Spacer(modifier = Modifier.height(6.dp))
                HondaActionButton(
                    text = stringResource(R.string.btn_show_module_temps),
                    onClick = onShowModuleTempsClick,
                    containerColor = colors.highlight,
                    contentColor = colors.accent
                )
                Spacer(modifier = Modifier.height(8.dp))

                MetricRow(label = stringResource(R.string.bat_coolant_temp_title), value = batCoolantTempText, showDivider = false)
            }
        },
        rightColumn = {
            SectionCard(title = stringResource(R.string.temps_card_drivetrain)) {
                MetricRow(label = stringResource(R.string.amb_temp), value = ambientTempText)
                MetricRow(label = stringResource(R.string.cabin_temp_title), value = cabinTempText)
                MetricRow(label = stringResource(R.string.motor_temp_title), value = motorTempText)
                MetricRow(label = stringResource(R.string.inverter_temp_title), value = inverterTempText)
                MetricRow(label = stringResource(R.string.obc_temp_title), value = obcTempText)
                MetricRow(label = stringResource(R.string.charging_pin_temp_title), value = chargingPinTempText, showDivider = false)
            }
        }
    )
}
