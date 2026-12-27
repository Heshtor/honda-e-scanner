package cz.helicode.hondaescanner.model

data class SohTestResult(
    val calculatedSohPct: Double,
    val cNettoKwh: Double,
    val deltaSocPct: Double,
    val startSoc: Double,
    val stopSoc: Double,
    val netEnergyKwh: Double,
    val dischargeKwh: Double,
    val regenKwh: Double,
    val canDeltaKm: Int,
    val startOdo: Int,
    val stopOdo: Int,
    val avgConsumptionKwh100km: Double?,
    val durationMs: Long,
    val sampleCount: Int
)

data class SohTestState(
    val isRunning: Boolean = false,
    val isStopping: Boolean = false,
    val showLiveCard: Boolean = false,
    val elapsedMs: Long = 0L,
    val sampleCount: Int = 0,
    val startSoc: Double = 0.0,
    val stopSoc: Double? = null,
    val startOdo: Int = 0,
    val stopOdo: Int? = null,
    val totalNetEnergyKwh: Double = 0.0,
    val totalDischargeKwh: Double = 0.0,
    val totalRegenKwh: Double = 0.0,
    val result: SohTestResult? = null
)
