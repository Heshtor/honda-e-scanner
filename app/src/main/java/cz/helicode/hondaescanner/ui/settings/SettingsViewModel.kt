package cz.helicode.hondaescanner.ui.settings

import android.app.Activity
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.helicode.hondaescanner.R
import cz.helicode.hondaescanner.data.local.CanTrafficLogger
import cz.helicode.hondaescanner.data.repository.SettingsRepository
import cz.helicode.hondaescanner.data.repository.VehicleSessionRepository
import cz.helicode.hondaescanner.model.AppLanguage
import cz.helicode.hondaescanner.model.AppThemeMode
import cz.helicode.hondaescanner.model.ToastEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val app: Application,
    private val settingsRepository: SettingsRepository,
    private val sessionRepository: VehicleSessionRepository
) : AndroidViewModel(app) {

    private var versionTapCount: Int = 0
    private val isDebugDiscoveryUnlocked = MutableStateFlow(false)
    private val currentLanguage = MutableStateFlow(settingsRepository.getCurrentLanguage())

    private val _toastEvents = MutableSharedFlow<ToastEvent>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<ToastEvent> = _toastEvents.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        sessionRepository.state,
        settingsRepository.themeMode,
        isDebugDiscoveryUnlocked,
        currentLanguage
    ) { session, themeMode, debugUnlocked, language ->
        SettingsUiState(
            logInfo = session.logInfo,
            discoveryScan = session.discoveryScan,
            isDebugDiscoveryUnlocked = debugUnlocked,
            currentLanguage = language,
            themeMode = themeMode
        )
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState(
                logInfo = sessionRepository.state.value.logInfo,
                discoveryScan = sessionRepository.state.value.discoveryScan,
                isDebugDiscoveryUnlocked = isDebugDiscoveryUnlocked.value,
                currentLanguage = currentLanguage.value,
                themeMode = settingsRepository.themeMode.value
            )
        )

    fun refreshLogInfo() {
        sessionRepository.refreshLogInfo()
        currentLanguage.value = settingsRepository.getCurrentLanguage()
    }

    fun onAppVersionTapped() {
        if (isDebugDiscoveryUnlocked.value) return
        versionTapCount++
        val remaining = 10 - versionTapCount
        when {
            remaining <= 0 -> {
                isDebugDiscoveryUnlocked.value = true
                emitToast(app.getString(R.string.debug_discovery_unlocked_toast), isLong = true)
            }
            remaining in 1..3 -> {
                emitToast(app.getString(R.string.debug_discovery_countdown_toast, remaining), isLong = false)
            }
        }
    }

    fun onRunDiscoveryScanClicked() {
        sessionRepository.onRunDiscoveryScanClicked()
    }

    fun onLanguageSelected(language: AppLanguage, activity: Activity?) {
        settingsRepository.setLanguage(language, activity)
        currentLanguage.value = language
    }

    fun onThemeModeSelected(mode: AppThemeMode) {
        settingsRepository.setThemeMode(mode)
    }

    fun prepareShareLogUri(): Uri? {
        val uri = CanTrafficLogger.getShareUri(app)
        refreshLogInfo()
        if (uri == null) {
            emitToast(app.getString(R.string.no_log_to_export), isLong = false)
        }
        return uri
    }

    fun notifyShareLogError(message: String) {
        emitToast(app.getString(R.string.log_export_error, message), isLong = true)
    }

    private fun emitToast(message: String, isLong: Boolean) {
        _toastEvents.tryEmit(ToastEvent(message = message, isLong = isLong))
    }
}
