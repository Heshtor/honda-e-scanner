package cz.helicode.hondaescanner.model

data class BluetoothDeviceItem(
    val name: String,
    val macAddress: String,
    val isDemo: Boolean = macAddress == DEMO_MAC
) {
    companion object {
        const val DEMO_MAC = "DEMO_MODE"
        const val DEMO_NAME = "Honda e (Demo)"

        fun demoDevice(): BluetoothDeviceItem = BluetoothDeviceItem(
            name = DEMO_NAME,
            macAddress = DEMO_MAC,
            isDemo = true
        )
    }
}

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

enum class AppThemeMode(val prefValue: Int) {
    // Values match legacy AppCompatDelegate night mode constants for seamless upgrades
    DARK(2),
    LIGHT(1),
    SYSTEM(-1);

    companion object {
        fun fromPrefValue(mode: Int): AppThemeMode =
            entries.firstOrNull { it.prefValue == mode } ?: DARK
    }
}

enum class AppLanguage(val tag: String) {
    CZECH("cs"),
    ENGLISH("en")
}

sealed interface StatusMessage {
    data object Idle : StatusMessage
    data object CanConnecting : StatusMessage
    data class CanWaiting(val intervalMs: Int) : StatusMessage
    data class Updated(val timeStr: String) : StatusMessage
    data class UpdatedDemo(val timeStr: String) : StatusMessage
    data class CanError(val errorDetail: String?) : StatusMessage
}

data class ToastEvent(
    val id: Long = System.nanoTime(),
    val message: String,
    val isLong: Boolean = false
)
