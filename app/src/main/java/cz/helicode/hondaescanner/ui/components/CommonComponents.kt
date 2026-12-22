package cz.helicode.hondaescanner.ui.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.helicode.hondaescanner.BuildConfig
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.data.update.AppUpdateManager
import cz.helicode.hondaescanner.model.EcuDtcResult
import cz.helicode.hondaescanner.model.ToastEvent
import cz.helicode.hondaescanner.model.VehicleTelemetry
import cz.helicode.hondaescanner.ui.theme.HondaTheme
import cz.helicode.hondaescanner.viewmodel.AppUpdateUiState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

/**
 * Responsive scrollable tab container: stacks [leftColumn] above [rightColumn] in portrait,
 * and places them side-by-side in two equal-width columns when the device is in landscape.
 */
@Composable
fun AdaptiveTwoColumnScrollLayout(
    scrollState: ScrollState,
    showRightColumn: Boolean = true,
    leftColumn: @Composable ColumnScope.() -> Unit,
    rightColumn: @Composable ColumnScope.() -> Unit
) {
    val configuration = LocalConfiguration.current
    val useTwoColumns =
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
            configuration.screenWidthDp >= 560 &&
            showRightColumn

    if (useTwoColumns) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                leftColumn()
                Spacer(modifier = Modifier.height(6.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rightColumn()
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            leftColumn()
            if (showRightColumn) {
                rightColumn()
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = HondaTheme.colors
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = colors.card),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                color = colors.accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            if (!description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = description,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun MetricRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = HondaTheme.colors.textPrimary,
    showDivider: Boolean = true
) {
    val colors = HondaTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 14.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )
            Text(
                text = value,
                color = valueColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End
            )
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = colors.navDivider
            )
        }
    }
}

@Composable
fun HondaActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = HondaTheme.colors.accent,
    contentColor: Color = HondaTheme.colors.onAccent
) {
    val colors = HondaTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = colors.highlight,
            disabledContentColor = colors.textSecondary
        )
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun BrandedToastOverlay(
    toastEvent: ToastEvent?,
    modifier: Modifier = Modifier
) {
    val colors = HondaTheme.colors
    var lastEvent by remember { mutableStateOf<ToastEvent?>(null) }
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(toastEvent?.id) {
        if (toastEvent != null) {
            lastEvent = toastEvent
            isVisible = true
            delay(if (toastEvent.isLong) 3500L else 2200L)
            if (lastEvent?.id == toastEvent.id) {
                isVisible = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(bottom = 84.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = isVisible && lastEvent != null,
            enter = fadeIn(animationSpec = tween(durationMillis = 180)),
            exit = fadeOut(animationSpec = tween(durationMillis = 200))
        ) {
            val event = lastEvent ?: return@AnimatedVisibility
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.card,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.mipmap.logo),
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = event.message,
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.widthIn(max = 260.dp)
                    )
                }
            }
        }
    }
}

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

@Composable
fun AppUpdateDialog(
    updateState: AppUpdateUiState,
    onUpdateClick: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenReleasePage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val update = updateState.availableUpdate ?: return
    val colors = HondaTheme.colors
    val sizeText = AppUpdateManager.formatBytesMb(update.apkSizeBytes)

    AlertDialog(
        onDismissRequest = {
            if (!updateState.isDownloading) {
                onDismiss()
            }
        },
        containerColor = colors.card,
        titleContentColor = colors.accent,
        textContentColor = colors.textPrimary,
        title = {
            Text(
                text = stringResource(R.string.update_dialog_title),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.highlight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.update_version_transition,
                                BuildConfig.VERSION_NAME,
                                update.versionName
                            ),
                            color = colors.accent,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (sizeText.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.update_package_size, sizeText),
                                color = colors.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.update_dialog_desc),
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                if (update.releaseNotes.isNotBlank()) {
                    HorizontalDivider(thickness = 0.5.dp, color = colors.navDivider)
                    Text(
                        text = stringResource(R.string.update_whats_new),
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    GitHubMarkdownText(markdown = update.releaseNotes)
                }

                if (updateState.isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val total = updateState.totalBytes
                        val downloaded = updateState.downloadedBytes
                        if (total > 0L) {
                            val fraction = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            val pct = (fraction * 100f).toInt()
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                                color = colors.accent,
                                trackColor = colors.highlight
                            )
                            Text(
                                text = stringResource(
                                    R.string.update_downloading_progress,
                                    pct,
                                    AppUpdateManager.formatBytesMb(downloaded),
                                    AppUpdateManager.formatBytesMb(total)
                                ),
                                color = colors.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = colors.accent,
                                trackColor = colors.highlight
                            )
                            Text(
                                text = stringResource(R.string.update_downloading_indeterminate),
                                color = colors.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (updateState.needsInstallPermissionHint) {
                    Text(
                        text = stringResource(R.string.update_permission_hint),
                        color = colors.accent,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }

                if (updateState.errorMessage != null) {
                    Text(
                        text = updateState.errorMessage,
                        color = colors.warning,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (!updateState.isDownloading) {
                    Text(
                        text = stringResource(R.string.update_open_release_link),
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable { onOpenReleasePage(update.releaseUrl) }
                            .padding(vertical = 2.dp)
                    )
                }
            }
        },
        confirmButton = {
            if (updateState.isDownloading) {
                TextButton(onClick = onCancelDownload) {
                    Text(
                        text = stringResource(R.string.update_btn_cancel),
                        color = colors.warning,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                val primaryLabel = when {
                    updateState.errorMessage != null -> stringResource(R.string.update_btn_retry)
                    updateState.downloadedApkFile != null -> stringResource(R.string.update_btn_install)
                    else -> stringResource(R.string.update_btn_update)
                }
                TextButton(onClick = onUpdateClick) {
                    Text(
                        text = primaryLabel,
                        color = colors.accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            if (!updateState.isDownloading) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.update_btn_later),
                        color = colors.textSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    )
}

@Composable
private fun GitHubMarkdownText(markdown: String) {
    val colors = HondaTheme.colors
    val lines = remember(markdown) { markdown.replace("\r\n", "\n").lines() }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        lines.forEachIndexed { index, rawLine ->
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> {
                    if (index > 0 && index < lines.lastIndex) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
                trimmed == "---" || trimmed == "***" -> {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colors.navDivider,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                trimmed.startsWith("# ") || trimmed.startsWith("## ") -> {
                    val headingText = trimmed.removePrefix("## ").removePrefix("# ").trim()
                    if (index > 0) Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = parseInlineMarkdown(
                            text = headingText,
                            boldColor = colors.textPrimary,
                            codeBg = colors.highlight,
                            codeColor = colors.accent,
                            linkColor = colors.accent
                        ),
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 19.sp
                    )
                }
                trimmed.startsWith("### ") -> {
                    val subheadingText = trimmed.removePrefix("### ").trim()
                    if (index > 0) Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = parseInlineMarkdown(
                            text = subheadingText,
                            boldColor = colors.textPrimary,
                            codeBg = colors.highlight,
                            codeColor = colors.accent,
                            linkColor = colors.accent
                        ),
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 18.sp
                    )
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    val bulletBody = trimmed.substring(2).trim()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "•",
                            color = colors.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 17.sp
                        )
                        Text(
                            text = parseInlineMarkdown(
                                text = bulletBody,
                                boldColor = colors.textPrimary,
                                codeBg = colors.highlight,
                                codeColor = colors.accent,
                                linkColor = colors.accent
                            ),
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = parseInlineMarkdown(
                            text = trimmed,
                            boldColor = colors.textPrimary,
                            codeBg = colors.highlight,
                            codeColor = colors.accent,
                            linkColor = colors.accent
                        ),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

private fun parseInlineMarkdown(
    text: String,
    boldColor: Color,
    codeBg: Color,
    codeColor: Color,
    linkColor: Color
): AnnotatedString = buildAnnotatedString {
    appendInlineMarkdown(
        text = text,
        boldColor = boldColor,
        codeBg = codeBg,
        codeColor = codeColor,
        linkColor = linkColor
    )
}

private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    boldColor: Color,
    codeBg: Color,
    codeColor: Color,
    linkColor: Color
) {
    var i = 0
    val n = text.length
    while (i < n) {
        // Bold: **...** (supports nested `code` and *italic*)
        if (i + 1 < n && text[i] == '*' && text[i + 1] == '*') {
            val end = text.indexOf("**", startIndex = i + 2)
            if (end > i + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = boldColor)) {
                    appendInlineMarkdown(
                        text = text.substring(i + 2, end),
                        boldColor = boldColor,
                        codeBg = codeBg,
                        codeColor = codeColor,
                        linkColor = linkColor
                    )
                }
                i = end + 2
                continue
            }
        }
        // Inline code: `...`
        if (text[i] == '`') {
            val end = text.indexOf('`', startIndex = i + 1)
            if (end > i + 1) {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        color = codeColor,
                        background = codeBg
                    )
                ) {
                    append(text.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        // Italic: *...*
        if (text[i] == '*' && (i + 1 < n && text[i + 1] != '*' && !text[i + 1].isWhitespace())) {
            val end = findClosingSingleAsterisk(text, i + 1)
            if (end > i + 1) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    appendInlineMarkdown(
                        text = text.substring(i + 1, end),
                        boldColor = boldColor,
                        codeBg = codeBg,
                        codeColor = codeColor,
                        linkColor = linkColor
                    )
                }
                i = end + 1
                continue
            }
        }
        // Markdown link: [label](url)
        if (text[i] == '[') {
            val closeBracket = text.indexOf(']', startIndex = i + 1)
            if (closeBracket > i + 1 && closeBracket + 1 < n && text[closeBracket + 1] == '(') {
                val closeParen = text.indexOf(')', startIndex = closeBracket + 2)
                if (closeParen > closeBracket + 2) {
                    withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium)) {
                        append(text.substring(i + 1, closeBracket))
                    }
                    i = closeParen + 1
                    continue
                }
            }
        }
        append(text[i])
        i++
    }
}

private fun findClosingSingleAsterisk(text: String, start: Int): Int {
    var j = start
    val n = text.length
    while (j < n) {
        if (text[j] == '*') {
            if (j + 1 < n && text[j + 1] == '*') {
                j += 2
                continue
            }
            if (!text[j - 1].isWhitespace()) {
                return j
            }
        }
        j++
    }
    return -1
}
