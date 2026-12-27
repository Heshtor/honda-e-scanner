package cz.helicode.hondaescanner.ui.settings

import cz.helicode.hondaescanner.model.AppLanguage
import cz.helicode.hondaescanner.model.AppThemeMode
import cz.helicode.hondaescanner.model.CanLogInfo
import cz.helicode.hondaescanner.model.DiscoveryScanState

data class SettingsUiState(
    val logInfo: CanLogInfo = CanLogInfo(),
    val discoveryScan: DiscoveryScanState = DiscoveryScanState(),
    val isDebugDiscoveryUnlocked: Boolean = false,
    val currentLanguage: AppLanguage = AppLanguage.CZECH,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM
)
