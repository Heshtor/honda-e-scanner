package cz.helicode.hondaescanner.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.model.EcuDtcResult
import cz.helicode.hondaescanner.model.VehicleTelemetry
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import java.util.Locale
import kotlin.math.abs

@Composable
fun CellVoltagesDialog(
    telemetry: VehicleTelemetry,
    onDismiss: () -> Unit
) {
    val colors = HondaTheme.colors
    val minLabel = stringResource(R.string.dialog_label_min)
    val avgLabel = stringResource(R.string.dialog_label_avg)
    val maxLabel = stringResource(R.string.dialog_label_max)
    val deltaLabel = stringResource(R.string.dialog_label_delta)
    val bankAHeader = stringResource(R.string.dialog_cells_bank_a_header)
    val bankBHeader = stringResource(R.string.dialog_cells_bank_b_header)
    val bankBWaiting = stringResource(R.string.dialog_bank_b_waiting)

    val formattedContent = remember(
        telemetry.cellVoltagesBankA,
        telemetry.cellVoltagesBankB,
        telemetry.hasBankACells,
        telemetry.hasBankBCells,
        telemetry.cellMinV,
        telemetry.cellMaxV,
        telemetry.cellAvgV,
        telemetry.cellDeltaMv
    ) {
        buildString {
            append(String.format(Locale.ENGLISH, "%-14s %.3f V\n", minLabel, telemetry.cellMinV))
            append(String.format(Locale.ENGLISH, "%-14s %.3f V\n", avgLabel, telemetry.cellAvgV))
            append(String.format(Locale.ENGLISH, "%-14s %.3f V\n", maxLabel, telemetry.cellMaxV))
            append(String.format(Locale.ENGLISH, "%-14s %d mV\n", deltaLabel, telemetry.cellDeltaMv))
            append("────────────────────────────\n\n")

            append("$bankAHeader\n")
            for (i in 0 until 96 step 2) {
                val c1 = String.format(Locale.ENGLISH, "#%03d: %.3f V", i + 1, telemetry.cellVoltagesBankA.getOrElse(i) { 0.0 })
                val c2 = String.format(Locale.ENGLISH, "#%03d: %.3f V", i + 2, telemetry.cellVoltagesBankA.getOrElse(i + 1) { 0.0 })
                append(String.format(Locale.ENGLISH, "%-14s  %-14s\n", c1, c2))
            }

            append("\n$bankBHeader\n")
            if (telemetry.hasBankBCells) {
                for (i in 0 until 96 step 2) {
                    val c1 = String.format(Locale.ENGLISH, "#%03d: %.3f V", 96 + i + 1, telemetry.cellVoltagesBankB.getOrElse(i) { 0.0 })
                    val c2 = String.format(Locale.ENGLISH, "#%03d: %.3f V", 96 + i + 2, telemetry.cellVoltagesBankB.getOrElse(i + 1) { 0.0 })
                    append(String.format(Locale.ENGLISH, "%-14s  %-14s\n", c1, c2))
                }
            } else {
                append("$bankBWaiting\n")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.accent,
        textContentColor = colors.textPrimary,
        title = {
            Text(
                text = stringResource(R.string.cell_voltages_dialog_title),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = formattedContent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = colors.textPrimary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(android.R.string.ok),
                    color = colors.accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@Composable
fun ModuleTempsDialog(
    telemetry: VehicleTelemetry,
    onDismiss: () -> Unit
) {
    val colors = HondaTheme.colors
    val minLabel = stringResource(R.string.dialog_label_min)
    val avgLabel = stringResource(R.string.dialog_label_avg)
    val maxLabel = stringResource(R.string.dialog_label_max)
    val deltaLabel = stringResource(R.string.dialog_label_delta)
    val moduleFmt = stringResource(R.string.dialog_module_format)
    val bankAHeader = stringResource(R.string.dialog_temps_bank_a_header)
    val bankBHeader = stringResource(R.string.dialog_temps_bank_b_header)
    val bankBWaiting = stringResource(R.string.dialog_bank_b_waiting)

    val formattedContent = remember(
        telemetry.moduleTempsBankA,
        telemetry.moduleTempsBankB,
        telemetry.hasBankAModuleTemps,
        telemetry.hasBankBModuleTemps,
        telemetry.batTempMin,
        telemetry.batTemp,
        telemetry.batTempMax,
        telemetry.batTempSpread
    ) {
        buildString {
            append(String.format(Locale.ENGLISH, "%-14s %.1f °C\n", minLabel, telemetry.batTempMin))
            append(String.format(Locale.ENGLISH, "%-14s %.1f °C\n", avgLabel, telemetry.batTemp))
            append(String.format(Locale.ENGLISH, "%-14s %.1f °C\n", maxLabel, telemetry.batTempMax))
            append(String.format(Locale.ENGLISH, "%-14s %.1f °C\n", deltaLabel, telemetry.batTempSpread))
            append("──────────────────────────\n\n")

            append("$bankAHeader\n")
            for (i in 0 until 6) {
                val temp = telemetry.moduleTempsBankA.getOrElse(i) { 0.0 }
                val marker = when {
                    abs(temp - telemetry.batTempMin) < 0.05 && telemetry.batTempSpread > 0.1 -> " (Min)"
                    abs(temp - telemetry.batTempMax) < 0.05 && telemetry.batTempSpread > 0.1 -> " (Max)"
                    else -> ""
                }
                append(String.format(Locale.ENGLISH, moduleFmt, i + 1, temp, marker))
            }

            append("\n$bankBHeader\n")
            if (telemetry.hasBankBModuleTemps) {
                for (i in 0 until 6) {
                    val temp = telemetry.moduleTempsBankB.getOrElse(i) { 0.0 }
                    val marker = when {
                        abs(temp - telemetry.batTempMin) < 0.05 && telemetry.batTempSpread > 0.1 -> " (Min)"
                        abs(temp - telemetry.batTempMax) < 0.05 && telemetry.batTempSpread > 0.1 -> " (Max)"
                        else -> ""
                    }
                    append(String.format(Locale.ENGLISH, moduleFmt, 6 + i + 1, temp, marker))
                }
            } else {
                append("$bankBWaiting\n")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.accent,
        textContentColor = colors.textPrimary,
        title = {
            Text(
                text = stringResource(R.string.module_temps_dialog_title),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = formattedContent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    color = colors.textPrimary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(android.R.string.ok),
                    color = colors.accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@Composable
fun DtcDialog(
    results: List<EcuDtcResult>,
    onDismiss: () -> Unit
) {
    val colors = HondaTheme.colors
    val totalFaults = results.sumOf { it.dtcs.size }
    val activeFaults = results.sumOf { ecu -> ecu.dtcs.count { it.isActive } }
    val respondingCount = results.count { it.responded }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.accent,
        textContentColor = colors.textPrimary,
        title = {
            Text(
                text = stringResource(R.string.dtc_dialog_title),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.highlight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val (summaryText, summaryColor) = when {
                            totalFaults == 0 -> stringResource(
                                R.string.dtc_summary_clean,
                                respondingCount,
                                results.size
                            ) to colors.regen
                            activeFaults == 0 -> pluralStringResource(
                                R.plurals.dtc_summary_history_only,
                                totalFaults,
                                totalFaults,
                                respondingCount,
                                results.size
                            ) to colors.accent
                            else -> pluralStringResource(
                                R.plurals.dtc_summary_active_faults,
                                totalFaults,
                                totalFaults,
                                activeFaults,
                                respondingCount,
                                results.size
                            ) to colors.warning
                        }

                        Text(
                            text = summaryText,
                            color = summaryColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )

                        if (totalFaults > 0 && activeFaults == 0) {
                            Text(
                                text = stringResource(R.string.dtc_summary_history_note),
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                results.forEachIndexed { idx, ecu ->
                    val ecuHasActive = ecu.dtcs.any { it.isActive }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${stringResource(ecu.ecuNameRes)} (DA${ecu.ecuHex})",
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            val (statusLabel, statusColor) = when {
                                !ecu.responded -> stringResource(R.string.dtc_ecu_no_response) to colors.textSecondary
                                ecu.dtcs.isEmpty() -> stringResource(R.string.dtc_ecu_ok) to colors.regen
                                ecuHasActive -> pluralStringResource(
                                    R.plurals.dtc_ecu_fault_count,
                                    ecu.dtcs.size,
                                    ecu.dtcs.size
                                ) to colors.warning
                                else -> stringResource(R.string.dtc_ecu_history_count, ecu.dtcs.size) to colors.accent
                            }
                            Text(
                                text = statusLabel,
                                color = statusColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        ecu.dtcs.forEach { dtc ->
                            val stateText = when {
                                dtc.isActive -> stringResource(R.string.dtc_status_active)
                                dtc.isConfirmed -> stringResource(R.string.dtc_status_confirmed)
                                dtc.isPending -> stringResource(R.string.dtc_status_pending)
                                else -> stringResource(R.string.dtc_status_stored)
                            }
                            Text(
                                text = "  • ${dtc.code}  ($stateText)",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = if (dtc.isActive) colors.warning else colors.textSecondary,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }

                        if (idx < results.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colors.navDivider,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(android.R.string.ok),
                    color = colors.accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}
