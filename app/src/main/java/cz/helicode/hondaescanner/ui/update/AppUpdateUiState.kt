package cz.helicode.hondaescanner.ui.update

import cz.helicode.hondaescanner.data.remote.dto.AppUpdateInfo
import java.io.File

data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val availableUpdate: AppUpdateInfo? = null,
    val showDialog: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedApkFile: File? = null,
    val needsInstallPermissionHint: Boolean = false,
    val errorMessage: String? = null
)
