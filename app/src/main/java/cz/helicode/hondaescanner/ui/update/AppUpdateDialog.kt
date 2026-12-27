package cz.helicode.hondaescanner.ui.update

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.helicode.hondaescanner.BuildConfig
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.data.remote.AppUpdateManager
import cz.helicode.hondaescanner.ui.components.GitHubMarkdownText
import cz.helicode.hondaescanner.ui.theme.HondaTheme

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
