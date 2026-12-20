package cz.helicode.hondaescanner.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.model.ChargingConnection
import cz.helicode.hondaescanner.model.DriveGear
import cz.helicode.hondaescanner.model.VehicleTelemetry
import cz.helicode.hondaescanner.ui.components.HondaActionButton
import cz.helicode.hondaescanner.ui.components.MetricRow
import cz.helicode.hondaescanner.ui.components.SectionCard
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import cz.helicode.hondaescanner.viewmodel.ScannerUiState
import java.util.Locale
import kotlin.math.abs

/**
 * 1. OVERVIEW SUB-TAB: Concise at-a-glance summary with the most important daily metrics.
 */
@Composable
fun OverviewSummaryTab(
    uiState: ScannerUiState,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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

        SectionCard(title = stringResource(R.string.overview_card_temps_12v)) {
            MetricRow(label = stringResource(R.string.bat_temp_title), value = batTempText)
            MetricRow(label = stringResource(R.string.aux_bat), value = auxText, valueColor = auxColor)
            MetricRow(label = stringResource(R.string.aux_bat_ibs_title), value = auxIbsText, valueColor = auxIbsColor)
            MetricRow(label = stringResource(R.string.amb_temp), value = ambientTempText)
            MetricRow(label = stringResource(R.string.cabin_temp_title), value = cabinTempText, showDivider = false)
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

/**
 * 2. BATTERY SUB-TAB: All HV & 12V battery metrics, charging status, voltages, currents, and 192-cell detail view.
 */
@Composable
fun BatteryTab(
    uiState: ScannerUiState,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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

        Spacer(modifier = Modifier.height(6.dp))
    }
}

/**
 * 3. TEMPERATURES SUB-TAB: All traction battery (12 modules), thermal loop, cabin, drivetrain & charging temperatures.
 */
@Composable
fun TemperaturesTab(
    uiState: ScannerUiState,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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

        SectionCard(title = stringResource(R.string.temps_card_drivetrain)) {
            MetricRow(label = stringResource(R.string.amb_temp), value = ambientTempText)
            MetricRow(label = stringResource(R.string.cabin_temp_title), value = cabinTempText)
            MetricRow(label = stringResource(R.string.motor_temp_title), value = motorTempText)
            MetricRow(label = stringResource(R.string.inverter_temp_title), value = inverterTempText)
            MetricRow(label = stringResource(R.string.obc_temp_title), value = obcTempText)
            MetricRow(label = stringResource(R.string.charging_pin_temp_title), value = chargingPinTempText, showDivider = false)
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

/**
 * 4. POWER & DRIVE SUB-TAB: Live power, consumption, BMS power limits, speed, RPM, torque, and drive gear.
 */
@Composable
fun PowerTab(
    uiState: ScannerUiState,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionCard(title = stringResource(R.string.power_card_consumption)) {
            MetricRow(label = stringResource(R.string.power_instant_title), value = powerText, valueColor = powerColor)
            MetricRow(label = stringResource(R.string.consumption_instant_title), value = consumptionText, valueColor = consumptionColor)
            MetricRow(label = stringResource(R.string.max_power_limits_title), value = maxPowerText, showDivider = false)
        }

        SectionCard(title = stringResource(R.string.power_card_drivetrain)) {
            MetricRow(label = stringResource(R.string.speed), value = speedText)
            MetricRow(label = stringResource(R.string.motor_rpm), value = motorRpmText)
            MetricRow(label = stringResource(R.string.motor_torque_title), value = motorTorqueText, valueColor = motorTorqueColor)
            MetricRow(label = stringResource(R.string.gear_direction), value = gearText, showDivider = false)
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

/**
 * 5. VEHICLE & SERVICE SUB-TAB: ODO, VIN, Maintenance Minder service intervals, and 10-ECU DTC diagnostics.
 */
@Composable
fun VehicleTab(
    uiState: ScannerUiState,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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

        Spacer(modifier = Modifier.height(6.dp))
    }
}

// region Shared Metric Formatters

@Composable
private fun formatSoc(soc: Double): String =
    if (soc > 0) String.format(Locale.ENGLISH, "%.2f %%", soc)
    else stringResource(R.string.soc_placeholder)

@Composable
private fun formatSoh(soh: Double): String =
    if (soh > 0) String.format(Locale.ENGLISH, "%.2f %% (%.2f Ah)", soh, soh)
    else stringResource(R.string.soh_placeholder)

@Composable
private fun formatOdo(odo: Int): String =
    if (odo > 0) "$odo km" else stringResource(R.string.odo_placeholder)

@Composable
private fun formatRange(range: Int): String =
    if (range > 0) "$range km" else stringResource(R.string.range_placeholder)

@Composable
private fun formatBatteryCurrent(t: VehicleTelemetry): String =
    if (t.volt > 0) String.format(Locale.ENGLISH, "%.2f A", t.amp)
    else stringResource(R.string.amp_placeholder)

@Composable
private fun formatBatteryVoltage(t: VehicleTelemetry): String =
    if (t.volt > 0) {
        String.format(Locale.ENGLISH, stringResource(R.string.battery_voltage_format), t.volt, t.volt / 96.0)
    } else stringResource(R.string.battery_voltage_placeholder)

@Composable
private fun formatCellVoltageDeltaTwoLine(t: VehicleTelemetry): String = when {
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
private fun formatPower(t: VehicleTelemetry): Pair<String, Color> {
    val colors = HondaTheme.colors
    val text = if (t.powerKw != 0.0 || t.volt > 0.0) {
        val sign = if (t.powerKw > 0) "+" else ""
        String.format(Locale.ENGLISH, "%s%.2f kW", sign, t.powerKw)
    } else stringResource(R.string.kw_placeholder)
    val color = if (t.powerKw < -0.05 || t.isCharging) colors.regen else colors.textPrimary
    return text to color
}

@Composable
private fun formatInstantConsumption(t: VehicleTelemetry, isActiveSession: Boolean): Pair<String, Color> {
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
private fun formatBatteryTemp(t: VehicleTelemetry): String {
    val hasBatTemp = t.batTemp > -50.0 && (t.batTempMin > -50.0 || t.batTempMax > -50.0)
    return if (hasBatTemp) String.format(Locale.ENGLISH, "%.1f °C", t.batTemp)
    else stringResource(R.string.temp_placeholder)
}

@Composable
private fun formatAmbientTemp(t: VehicleTelemetry): String =
    if (t.ambientTemp > -50) String.format(Locale.ENGLISH, "%d °C", t.ambientTemp)
    else stringResource(R.string.ambient_temp_placeholder)

@Composable
private fun formatIntTemp(temp: Int?): String =
    temp?.let { String.format(Locale.ENGLISH, "%d °C", it) }
        ?: stringResource(R.string.temp_placeholder)

@Composable
private fun formatAuxVoltage(t: VehicleTelemetry): Pair<String, Color> {
    val colors = HondaTheme.colors
    return when {
        t.auxBat >= 13.8 -> String.format(Locale.ENGLISH, stringResource(R.string.aux_bat_charging), t.auxBat) to colors.textPrimary
        t.auxBat >= 12.2 -> String.format(Locale.ENGLISH, stringResource(R.string.aux_bat_ok), t.auxBat) to colors.textPrimary
        t.auxBat > 0.0 -> String.format(Locale.ENGLISH, stringResource(R.string.aux_bat_low), t.auxBat) to colors.warning
        else -> stringResource(R.string.aux_bat_placeholder) to colors.textPrimary
    }
}

@Composable
private fun formatAuxIbs(t: VehicleTelemetry): Pair<String, Color> {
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
private fun formatServiceDays(days: Int?): String =
    days?.let { stringResource(R.string.service_days_format, it) }
        ?: stringResource(R.string.service_days_placeholder)

// endregion
