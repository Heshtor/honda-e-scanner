package cz.helicode.hondaescanner.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.helicode.hondaescanner.BuildConfig
import cz.helicode.hondaescanner.HondaEApplication
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.data.update.AppUpdateInfo
import cz.helicode.hondaescanner.data.update.AppUpdateManager
import cz.helicode.hondaescanner.model.ToastEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

class AppUpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as HondaEApplication
    private val settingsRepository = app.settingsRepository
    private val _uiState = MutableStateFlow(AppUpdateUiState())
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private val _toastEvents = MutableSharedFlow<ToastEvent>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<ToastEvent> = _toastEvents.asSharedFlow()

    private var startupCheckStarted = false
    private var downloadJob: Job? = null

    fun checkOnStartupOnce() {
        if (startupCheckStarted) return
        startupCheckStarted = true
        AppUpdateManager.cleanupOldApks(app)

        val lastCheckMs = settingsRepository.getLastUpdateCheckMs()
        if (!AppUpdateManager.shouldRunAutoCheck(lastCheckMs, System.currentTimeMillis())) {
            return
        }
        checkForUpdates(isManual = false)
    }

    fun checkForUpdates(isManual: Boolean) {
        if (_uiState.value.isChecking || _uiState.value.isDownloading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isChecking = true, errorMessage = null) }

            val result = AppUpdateManager.checkForUpdate(
                currentVersion = BuildConfig.VERSION_NAME,
                cachedTag = settingsRepository.getUpdateCachedTag(),
                cachedJson = settingsRepository.getUpdateCachedJson()
            )
            result.onSuccess { response ->
                if (response.shouldCacheAndCooldown) {
                    val nowMs = System.currentTimeMillis()
                    if (!response.cachedTag.isNullOrBlank() && !response.rawJson.isNullOrBlank()) {
                        settingsRepository.saveUpdateCache(response.cachedTag, response.rawJson, nowMs)
                    } else {
                        settingsRepository.setLastUpdateCheckMs(nowMs)
                    }
                }

                val update = response.updateInfo
                if (update != null) {
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            availableUpdate = update,
                            showDialog = true,
                            totalBytes = update.apkSizeBytes,
                            errorMessage = null,
                            needsInstallPermissionHint = false
                        )
                    }
                } else {
                    _uiState.update { it.copy(isChecking = false, availableUpdate = null) }
                    if (isManual) {
                        _toastEvents.tryEmit(
                            ToastEvent(
                                message = app.getString(R.string.update_up_to_date_toast, BuildConfig.VERSION_NAME),
                                isLong = false
                            )
                        )
                    }
                }
            }.onFailure {
                _uiState.update { it.copy(isChecking = false) }
                if (isManual) {
                    _toastEvents.tryEmit(
                        ToastEvent(
                            message = app.getString(R.string.update_check_failed_toast),
                            isLong = true
                        )
                    )
                }
            }
        }
    }

    fun startDownloadAndInstall(onReadyToInstall: (File) -> Unit) {
        val state = _uiState.value
        val update = state.availableUpdate ?: return
        if (state.isDownloading) return

        val existing = state.downloadedApkFile
        if (existing != null && AppUpdateManager.isValidApkFile(existing, update.apkSizeBytes)) {
            onReadyToInstall(existing)
            return
        }

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDownloading = true,
                    downloadedBytes = 0L,
                    totalBytes = update.apkSizeBytes,
                    errorMessage = null,
                    needsInstallPermissionHint = false
                )
            }

            try {
                val result = AppUpdateManager.downloadApk(
                    context = app,
                    update = update,
                    onProgress = { downloaded, total ->
                        _uiState.update {
                            it.copy(
                                downloadedBytes = downloaded,
                                totalBytes = if (total > 0L) total else it.totalBytes
                            )
                        }
                    }
                )

                result.onSuccess { apkFile ->
                    _uiState.update {
                        it.copy(
                            isDownloading = false,
                            downloadedApkFile = apkFile,
                            downloadedBytes = apkFile.length(),
                            totalBytes = apkFile.length(),
                            errorMessage = null
                        )
                    }
                    onReadyToInstall(apkFile)
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isDownloading = false,
                            errorMessage = app.getString(R.string.update_download_failed)
                        )
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isDownloading = false,
                        downloadedBytes = 0L
                    )
                }
            }
        }
    }

    fun setNeedsInstallPermissionHint(needed: Boolean) {
        _uiState.update { it.copy(needsInstallPermissionHint = needed) }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update {
            it.copy(
                isDownloading = false,
                downloadedBytes = 0L,
                errorMessage = null
            )
        }
    }

    fun dismissDialog() {
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update {
            it.copy(
                showDialog = false,
                isDownloading = false,
                errorMessage = null,
                needsInstallPermissionHint = false
            )
        }
    }
}
