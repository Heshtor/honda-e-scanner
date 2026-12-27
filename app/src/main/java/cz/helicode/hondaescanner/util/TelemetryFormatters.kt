package cz.helicode.hondaescanner.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.model.VehicleTelemetry
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import java.util.Locale
import kotlin.math.abs

@Composable
fun formatSoc(soc: Double): String =
    if (soc > 0) String.format(Locale.ENGLISH, "%.2f %%", soc)
    else stringResource(R.string.soc_placeholder)

@Composable
fun formatSoh(soh: Double): String =
    if (soh > 0) String.format(Locale.ENGLISH, "%.2f %% (%.2f Ah)", soh, soh)
    else stringResource(R.string.soh_placeholder)

@Composable
fun formatOdo(odo: Int): String =
    if (odo > 0) "$odo km" else stringResource(R.string.odo_placeholder)

@Composable
fun formatRange(range: Int): String =
    if (range > 0) "$range km" else stringResource(R.string.range_placeholder)

@Composable
fun formatBatteryCurrent(t: VehicleTelemetry): String =
    if (t.volt > 0) String.format(Locale.ENGLISH, "%.2f A", t.amp)
    else stringResource(R.string.amp_placeholder)

@Composable
fun formatBatteryVoltage(t: VehicleTelemetry): String =
    if (t.volt > 0) {
        String.format(Locale.ENGLISH, stringResource(R.string.battery_voltage_format), t.volt, t.volt / 96.0)
    } else stringResource(R.string.battery_voltage_placeholder)

@Composable
fun formatCellVoltageDeltaTwoLine(t: VehicleTelemetry): String = when {
    t.cellMinV > 0.0 && t.cellMaxV > 0.0 ->
        String.format(Locale.ENGLISH, "%d mV\n(%.3f V / %.3f V)", t.cellDeltaMv, t.cellMinV, t.cellMaxV)
    t.volt > 0.0 -> {
        val avgCellV = t.volt / 96.0
        if (t.socDelta > 0.0) {
            val halfDeltaV = t.cellDeltaMv / 2000.0
            String.format(Locale.ENGLISH, "%d mV\n(%.3f V / %.3f V)", t.cellDeltaMv, avgCellV - halfDeltaV, avgCellV + halfDeltaV)
        } else {
            String.format(Locale.ENGLISH, "0 mV\n(%.3f V / %.3f V)", avgCellV, avgCellV)
        }
    }
    else -> stringResource(R.string.cell_delta_two_line_placeholder)
}

@Composable
fun formatPower(t: VehicleTelemetry): Pair<String, Color> {
    val colors = HondaTheme.colors
    val text = if (t.powerKw != 0.0 || t.volt > 0.0) {
        val sign = if (t.powerKw > 0) "+" else ""
        String.format(Locale.ENGLISH, "%s%.2f kW", sign, t.powerKw)
    } else stringResource(R.string.kw_placeholder)
    val color = if (t.powerKw < -0.05 || t.isCharging) colors.regen else colors.textPrimary
    return text to color
}

@Composable
fun formatInstantConsumption(t: VehicleTelemetry, isActiveSession: Boolean): Pair<String, Color> {
    val colors = HondaTheme.colors
    val speed = t.effectiveSpeed
    return when {
        speed > 2.0 -> {
            val cons = (t.powerKw / speed) * 100.0
            String.format(Locale.ENGLISH, "%+.1f kWh/100 km", cons) to
                if (cons < -0.1) colors.regen else colors.textPrimary
        }
        isActiveSession -> stringResource(R.string.consumption_stopped) to colors.textPrimary
        else -> stringResource(R.string.consumption_placeholder) to colors.textPrimary
    }
}

@Composable
fun formatBatteryTemp(t: VehicleTelemetry): String {
    val hasBatTemp = t.batTemp > -50.0 && (t.batTempMin > -50.0 || t.batTempMax > -50.0)
    return if (hasBatTemp) String.format(Locale.ENGLISH, "%.1f °C", t.batTemp)
    else stringResource(R.string.temp_placeholder)
}

@Composable
fun formatAmbientTemp(t: VehicleTelemetry): String =
    if (t.ambientTemp > -50) String.format(Locale.ENGLISH, "%d °C", t.ambientTemp)
    else stringResource(R.string.ambient_temp_placeholder)

@Composable
fun formatIntTemp(temp: Int?): String =
    temp?.let { String.format(Locale.ENGLISH, "%d °C", it) }
        ?: stringResource(R.string.temp_placeholder)

@Composable
fun formatAuxVoltage(t: VehicleTelemetry): Pair<String, Color> {
    val colors = HondaTheme.colors
    return when {
        t.auxBat >= 13.8 -> String.format(Locale.ENGLISH, stringResource(R.string.aux_bat_charging), t.auxBat) to colors.textPrimary
        t.auxBat >= 12.2 -> String.format(Locale.ENGLISH, stringResource(R.string.aux_bat_ok), t.auxBat) to colors.textPrimary
        t.auxBat > 0.0 -> String.format(Locale.ENGLISH, stringResource(R.string.aux_bat_low), t.auxBat) to colors.warning
        else -> stringResource(R.string.aux_bat_placeholder) to colors.textPrimary
    }
}

@Composable
fun formatAuxIbs(t: VehicleTelemetry): Pair<String, Color> {
    val colors = HondaTheme.colors
    val auxIbsAmpStr = t.auxBatAmp?.let { amp ->
        if (abs(amp) < 0.005) "0.00 A"
        else String.format(Locale.ENGLISH, "%+.2f A", amp)
    }
    val text = when {
        t.auxBatSoc != null && auxIbsAmpStr != null ->
            String.format(Locale.ENGLISH, "%d %% (%s)", t.auxBatSoc, auxIbsAmpStr)
        t.auxBatSoc != null ->
            String.format(Locale.ENGLISH, "%d %%", t.auxBatSoc)
        auxIbsAmpStr != null ->
            auxIbsAmpStr
        else -> stringResource(R.string.aux_bat_ibs_placeholder)
    }
    val color = if (t.auxBatAmp != null && t.auxBatAmp < -0.05) colors.regen else colors.textPrimary
    return text to color
}

@Composable
fun formatServiceDays(days: Int?): String =
    days?.let { stringResource(R.string.service_days_format, it) }
        ?: stringResource(R.string.service_days_placeholder)
