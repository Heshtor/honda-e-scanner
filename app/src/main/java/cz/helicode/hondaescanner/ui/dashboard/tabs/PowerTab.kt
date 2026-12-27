package cz.helicode.hondaescanner.ui.dashboard.tabs

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.model.DriveGear
import cz.helicode.hondaescanner.ui.components.AdaptiveTwoColumnScrollLayout
import cz.helicode.hondaescanner.ui.components.MetricRow
import cz.helicode.hondaescanner.ui.components.SectionCard
import cz.helicode.hondaescanner.ui.dashboard.DashboardUiState
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import cz.helicode.hondaescanner.util.formatInstantConsumption
import cz.helicode.hondaescanner.util.formatPower
import java.util.Locale
import kotlin.math.abs

/**
 * 4. POWER & DRIVE SUB-TAB: Live power, consumption, BMS power limits, speed, RPM, torque, and drive gear.
 */
@Composable
fun PowerTab(
    uiState: DashboardUiState,
    scrollState: ScrollState = rememberScrollState()
) {
    val colors = HondaTheme.colors
    val t = uiState.telemetry
    val isActiveSession = uiState.carConnected || uiState.isDemoMode

    val (powerText, powerColor) = formatPower(t)
    val (consumptionText, consumptionColor) = formatInstantConsumption(t, isActiveSession)
    val maxPowerText = if (t.maxDischargeKw != null && t.maxRegenKw != null) {
        String.format(Locale.ENGLISH, "%.1f kW / %.1f kW", t.maxDischargeKw, t.maxRegenKw)
    } else stringResource(R.string.kw_range_placeholder)

    val speedText = if (isActiveSession) {
        val spd = t.effectiveSpeed
        if (spd >= 0.5) String.format(Locale.ENGLISH, "%.0f km/h", spd) else "0 km/h"
    } else stringResource(R.string.speed_unit_placeholder)

    val motorRpmText = t.motorRpm?.let {
        String.format(Locale.ENGLISH, "%d RPM", it)
    } ?: stringResource(R.string.motor_rpm_placeholder)

    val (motorTorqueText, motorTorqueColor) = t.motorTorqueNm?.let { torque ->
        val formatted = if (abs(torque) < 0.05) {
            "0.0 Nm"
        } else {
            String.format(Locale.ENGLISH, "%+.1f Nm", torque)
        }
        val color = if (torque < -0.5) colors.regen else colors.textPrimary
        formatted to color
    } ?: (stringResource(R.string.motor_torque_placeholder) to colors.textPrimary)

    val gearText = when (t.computeGear(isActiveSession)) {
        DriveGear.PARK -> stringResource(R.string.gear_park)
        DriveGear.DRIVE -> stringResource(R.string.gear_drive)
        DriveGear.REVERSE -> stringResource(R.string.gear_reverse)
        DriveGear.NEUTRAL -> stringResource(R.string.gear_neutral)
        DriveGear.UNKNOWN -> stringResource(R.string.gear_placeholder)
    }

    AdaptiveTwoColumnScrollLayout(
        scrollState = scrollState,
        leftColumn = {
            SectionCard(title = stringResource(R.string.power_card_consumption)) {
                MetricRow(label = stringResource(R.string.power_instant_title), value = powerText, valueColor = powerColor)
                MetricRow(label = stringResource(R.string.consumption_instant_title), value = consumptionText, valueColor = consumptionColor)
                MetricRow(label = stringResource(R.string.max_power_limits_title), value = maxPowerText, showDivider = false)
            }
        },
        rightColumn = {
            SectionCard(title = stringResource(R.string.power_card_drivetrain)) {
                MetricRow(label = stringResource(R.string.speed), value = speedText)
                MetricRow(label = stringResource(R.string.motor_rpm), value = motorRpmText)
                MetricRow(label = stringResource(R.string.motor_torque_title), value = motorTorqueText, valueColor = motorTorqueColor)
                MetricRow(label = stringResource(R.string.gear_direction), value = gearText, showDivider = false)
            }
        }
    )
}
