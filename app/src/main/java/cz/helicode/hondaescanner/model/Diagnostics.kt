package cz.helicode.hondaescanner.model

import androidx.annotation.StringRes
import java.util.Date
import java.util.Locale

data class CanLogInfo(
    val exists: Boolean = false,
    val isRecording: Boolean = false,
    val startDate: Date? = null,
    val fileSizeBytes: Long = 0L
) {
    fun formattedSize(): String = when {
        fileSizeBytes < 1024 -> "$fileSizeBytes B"
        fileSizeBytes < 1024 * 1024 -> String.format(Locale.ENGLISH, "%.1f KB", fileSizeBytes / 1024.0)
        else -> String.format(Locale.ENGLISH, "%.2f MB", fileSizeBytes / (1024.0 * 1024.0))
    }
}

data class DiscoveryScanState(
    val isRunning: Boolean = false,
    val completedCommands: Int = 0,
    val totalCommands: Int = 0,
    val lastHitCount: Int? = null,
    val lastProbedCount: Int = 0
)

data class DtcCode(
    val code: String,
    val statusByte: Int
) {
    val isActive: Boolean
        get() = (statusByte and 0x01) != 0

    val isPending: Boolean
        get() = (statusByte and 0x04) != 0

    val isConfirmed: Boolean
        get() = (statusByte and 0x08) != 0
}

data class EcuDtcResult(
    val ecuHex: String,
    @param:StringRes val ecuNameRes: Int,
    val dtcs: List<DtcCode> = emptyList(),
    val responded: Boolean = true
)

data class DtcScanState(
    val isScanning: Boolean = false,
    val completedEcus: Int = 0,
    val totalEcus: Int = 0,
    val results: List<EcuDtcResult> = emptyList(),
    val showDialog: Boolean = false
)
