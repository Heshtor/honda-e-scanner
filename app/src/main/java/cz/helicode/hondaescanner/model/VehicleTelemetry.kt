package cz.helicode.hondaescanner.model

enum class ChargingConnection {
    NC,
    AC,
    DC
}

enum class DriveGear {
    UNKNOWN,
    PARK,
    DRIVE,
    REVERSE,
    NEUTRAL
}

data class VehicleTelemetry(
    val soc: Double = 0.0,
    val socBms: Double? = null,
    val socMin: Double = 0.0,
    val socMax: Double = 0.0,
    val socDelta: Double = 0.0,
    val socMinBankA: Double? = null,
    val socMaxBankA: Double? = null,
    val socMinBankB: Double? = null,
    val socMaxBankB: Double? = null,
    val soh: Double = 0.0,
    val bankBCapacityAh: Double? = null,
    val usableEnergyKwh: Double = 0.0,
    val rangeFromDash: Int = 0,

    val cellVoltagesBankA: List<Double> = List(96) { 0.0 },
    val cellVoltagesBankB: List<Double> = List(96) { 0.0 },
    val hasBankACells: Boolean = false,
    val hasBankBCells: Boolean = false,
    val cellVoltages: List<Double> = List(192) { 0.0 },
    val cellMinV: Double = 0.0,
    val cellMaxV: Double = 0.0,
    val cellAvgV: Double = 0.0,
    val cellMinMv: Int = 0,
    val cellMaxMv: Int = 0,
    val cellDeltaMv: Int = 0,

    val chargingConnection: ChargingConnection = ChargingConnection.NC,
    val isCharging: Boolean = false,
    val powerKw: Double = 0.0,
    val maxDischargeKw: Double? = null,
    val maxRegenKw: Double? = null,
    val amp: Double = 0.0,
    val volt: Double = 0.0,
    val dcLinkVolt: Double? = null,
    val obcAcVolt: Double? = null,
    val instantConsumption: Double = 0.0,

    val moduleTempsBankA: List<Double> = List(6) { 0.0 },
    val moduleTempsBankB: List<Double> = List(6) { 0.0 },
    val hasBankAModuleTemps: Boolean = false,
    val hasBankBModuleTemps: Boolean = false,
    val moduleTemps: List<Double> = List(12) { 0.0 },
    val batTemp: Double = -100.0,
    val batTempMin: Double = -100.0,
    val batTempMax: Double = -100.0,
    val batTempSpread: Double = 0.0,
    val batCoolantTemp: Double? = null,
    val ambientTemp: Int = -100,
    val cabinTemp: Int? = null,
    val motorTemp: Int? = null,
    val invTemp: Int? = null,
    val obcTempA: Int? = null,
    val obcTempB: Int? = null,
    val dcPinTemp: Int? = null,
    val acPinTemp: Int? = null,
    val auxBat: Double = 0.0,
    val hasBmsAuxBat: Boolean = false,
    val auxBatAmp: Double? = null,
    val auxBatSoc: Int? = null,

    val serviceDaysInspection: Int? = null,
    val serviceDaysCabinFilter: Int? = null,
    val serviceDaysBrakeFluid: Int? = null,
    val serviceDaysTransmission: Int? = null,

    val odo: Int = 0,
    val speedCan: Double? = null,
    val motorRpm: Int? = null,
    val motorTorqueNm: Double? = null,
    val driveGear: DriveGear = DriveGear.UNKNOWN,
    val vin: String = ""
) {
    val effectiveSpeed: Double
        get() = speedCan ?: 0.0

    val hasCellVoltageData: Boolean
        get() = hasBankACells || hasBankBCells || cellMinV > 0.0

    val loadedCellCount: Int
        get() = (if (hasBankACells) 96 else 0) + (if (hasBankBCells) 96 else 0)

    val hasModuleTempData: Boolean
        get() = hasBankAModuleTemps || hasBankBModuleTemps || batTempMin > -50.0

    val loadedModuleTempCount: Int
        get() = (if (hasBankAModuleTemps) 6 else 0) + (if (hasBankBModuleTemps) 6 else 0)

    val hasServiceIntervalData: Boolean
        get() = serviceDaysInspection != null ||
            serviceDaysCabinFilter != null ||
            serviceDaysBrakeFluid != null ||
            serviceDaysTransmission != null

    fun computeGear(isActiveSession: Boolean): DriveGear {
        if (!isActiveSession) return DriveGear.UNKNOWN
        if (driveGear != DriveGear.UNKNOWN) {
            return if (driveGear == DriveGear.PARK && effectiveSpeed > 2.0) {
                DriveGear.NEUTRAL
            } else {
                driveGear
            }
        }
        val rpm = motorRpm
        val spd = effectiveSpeed
        return when {
            rpm != null && rpm < -50 -> DriveGear.REVERSE
            (rpm != null && rpm > 50) || spd > 2.0 -> DriveGear.DRIVE
            spd <= 1.0 && (rpm == null || kotlin.math.abs(rpm) < 20) -> DriveGear.PARK
            else -> DriveGear.NEUTRAL
        }
    }
}
