package cz.helicode.hondaescanner.data.can

import cz.helicode.hondaescanner.model.ChargingConnection
import cz.helicode.hondaescanner.model.DriveGear
import cz.helicode.hondaescanner.model.VehicleTelemetry
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure, stateless Honda e UDS / ISO-TP response reassembler and telemetry decoder.
 */
object CanMessageParser {

    private val AUX_BAT_REGEX = Regex("""(\d+\.\d)V""")
    private val HEX_FRAME_REGEX = Regex("""^[0-9A-Fa-f]{10,}$""")

    data class ParseResult(
        val telemetry: VehicleTelemetry,
        val parsedValidMetric: Boolean = false,
        val detectedVin: String? = null
    )

    /**
     * Reassembles raw ELM327 response lines (with ATH1, ATS0, ATL0) into a single continuous hex payload
     * matching the exact byte offsets used by Honda e UDS DIDs.
     */
    fun reassembleResponse(rawLines: List<String>): String {
        val cleanedLines = rawLines
            .map { it.trim().removePrefix(">").trim() }
            .filter { it.isNotEmpty() }

        if (cleanedLines.isEmpty()) return ""

        // Check for AT / status / voltage responses (e.g. OK, ELM327, 14.5V, NO DATA)
        val nonHexLine = cleanedLines.firstOrNull { line ->
            line == "OK" ||
                line.contains("ELM327") ||
                line.contains("NO DATA") ||
                line.contains("CAN ERROR") ||
                line == "?" ||
                line.contains("STOPPED") ||
                AUX_BAT_REGEX.containsMatchIn(line)
        }
        if (nonHexLine != null && cleanedLines.none { HEX_FRAME_REGEX.matches(it) }) {
            return nonHexLine
        }

        // Reassemble 29-bit CAN frames: each line starts with 8-char CAN ID + 2-char PCI byte = 10 chars.
        val payload = StringBuilder()
        for (line in cleanedLines) {
            val hexOnly = line.replace(" ", "")
            if (HEX_FRAME_REGEX.matches(hexOnly)) {
                payload.append(hexOnly.substring(10))
            }
        }
        return if (payload.isNotEmpty()) payload.toString().uppercase() else cleanedLines.joinToString(" ")
    }

    /**
     * Parses a reassembled payload string and returns an updated [VehicleTelemetry] snapshot.
     * Byte offsets below are zero-based relative to the start of the `62XXXX` UDS positive response.
     */
    fun parsePayload(current: VehicleTelemetry, payload: String): ParseResult {
        if (payload.isBlank()) return ParseResult(current)

        var updated = current
        var validMetric = false
        var detectedVin: String? = null

        // 0. VIN (DID 0xF190 on ECU 07)
        if (payload.contains(CanProtocol.VIN_ID)) {
            val vin = parseVin(payload)
            if (vin != null) {
                updated = updated.copy(vin = vin)
                detectedVin = vin
                validMetric = true
            }
        }

        // 1. Ambient Temperature (DID 0x7028 on ECU 60)
        if (payload.contains(CanProtocol.AMBIENT_ID)) {
            val idx = payload.indexOf(CanProtocol.AMBIENT_ID)
            val amb = readS8(payload, idx, 20)
            if (amb != null) {
                updated = updated.copy(ambientTemp = amb)
                validMetric = true
            }
        }
        // 2. OBC / BMS Gateway: SOH (Ah), BMS SoC, Power (kW), Max Discharge/Regen (kW), OBC AC/DC-link Voltage, OBC & Pin Temps (DID 0x2021 on ECU 15)
        else if (payload.contains(CanProtocol.SOH_ID)) {
            val idx = payload.indexOf(CanProtocol.SOH_ID)
            val sohRaw = readU16(payload, idx, 98)
            val powerRaw = readS16(payload, idx, 139) // Direct battery power in 0.01 kW (10 W/bit), + = discharge, - = regen/charge
            val dcLinkRaw = readU16(payload, idx, 37) // OBC DC-link voltage in 0.1 V/bit

            if (sohRaw != null && powerRaw != null && dcLinkRaw != null) {
                val soh = sohRaw / 100.0
                val dcLinkV = dcLinkRaw / 10.0
                val powerKw = powerRaw / 100.0
                val amp = if (dcLinkV > 100.0) {
                    ((powerKw * 1000.0 / dcLinkV) * 100.0).roundToInt() / 100.0
                } else 0.0
                val usableEnergy = if (soh > 0 && updated.soc > 0) {
                    ((CanProtocol.HONDA_E_NET_CAPACITY_KWH * (soh / 100.0) * (updated.soc / 100.0)) * 10.0).roundToInt() / 10.0
                } else updated.usableEnergyKwh

                // OBC AC mains input voltage in 0.1 V/bit (~3.4 V floating bias when unplugged; valid AC mains is 50..300 V)
                val acVoltRaw = readU16(payload, idx, 33)
                val obcAcVolt = if (acVoltRaw != null) {
                    val v = acVoltRaw / 10.0
                    if (v in 50.0..300.0) v else null
                } else updated.obcAcVolt

                val obcTempA = readS8(payload, idx, 42)?.takeIf { it in -50..150 } ?: updated.obcTempA
                val obcTempB = readS8(payload, idx, 43)?.takeIf { it in -50..150 } ?: updated.obcTempB
                val acPinTemp = readS8(payload, idx, 44)?.takeIf { it in -50..150 } ?: updated.acPinTemp
                val dcPinTemp = readS8(payload, idx, 45)?.takeIf { it in -50..150 } ?: updated.dcPinTemp

                val maxDischargeKw = readU16(payload, idx, 141)?.let { it / 100.0 }?.takeIf { it in 0.0..250.0 }
                    ?: updated.maxDischargeKw
                val maxRegenKw = readS16(payload, idx, 143)?.let { abs(it) / 100.0 }?.takeIf { it in 0.0..250.0 }
                    ?: updated.maxRegenKw
                val socBms = readU16(payload, idx, 145)?.let { it / 100.0 }?.takeIf { it in 0.0..100.0 }
                    ?: updated.socBms

                updated = updated.copy(
                    soh = soh,
                    socBms = socBms,
                    dcLinkVolt = dcLinkV.takeIf { it > 0.0 } ?: updated.dcLinkVolt,
                    obcAcVolt = obcAcVolt,
                    volt = dcLinkV,
                    amp = amp,
                    powerKw = powerKw,
                    maxDischargeKw = maxDischargeKw,
                    maxRegenKw = maxRegenKw,
                    usableEnergyKwh = usableEnergy,
                    obcTempA = obcTempA,
                    obcTempB = obcTempB,
                    acPinTemp = acPinTemp,
                    dcPinTemp = dcPinTemp
                )
                validMetric = true
            }
        }
        // 3. Battery SOC, Min/Max cell SOC, Charging Status, CAN Vehicle Speed (DID 0x2029 on ECU 15)
        else if (payload.contains(CanProtocol.SOC_ID)) {
            val idx = payload.indexOf(CanProtocol.SOC_ID)
            val socMaxRaw = readU16(payload, idx, 68)
            val socMinRaw = readU16(payload, idx, 70)
            val speedRaw = readU16(payload, idx, 72) // Vehicle speed in 0.01 km/h
            val socRaw = readU16(payload, idx, 77)
            val chgByte = readU8(payload, idx, 79)
            val connByte = readU8(payload, idx, 137)

            if (socMinRaw != null && socMaxRaw != null && socRaw != null && chgByte != null && connByte != null) {
                val socMin = socMinRaw / 100.0
                val socMax = socMaxRaw / 100.0
                val socDelta = ((socMax - socMin) * 100.0).roundToInt() / 100.0
                val soc = socRaw / 100.0
                val speedCan = speedRaw?.let { it / 100.0 }?.takeIf { it in 0.0..250.0 } ?: updated.speedCan
                val isCharging = (chgByte and 0x0F) == 1
                val chargingConnection = when (connByte and 0x0F) {
                    2 -> ChargingConnection.AC
                    3 -> ChargingConnection.DC
                    else -> ChargingConnection.NC
                }
                val usableEnergy = if (updated.soh > 0 && soc > 0) {
                    ((CanProtocol.HONDA_E_NET_CAPACITY_KWH * (updated.soh / 100.0) * (soc / 100.0)) * 10.0).roundToInt() / 10.0
                } else updated.usableEnergyKwh

                updated = updated.copy(
                    socMin = socMin,
                    socMax = socMax,
                    socDelta = socDelta,
                    soc = soc,
                    speedCan = speedCan,
                    isCharging = isCharging,
                    chargingConnection = chargingConnection,
                    obcAcVolt = if (chargingConnection == ChargingConnection.AC) updated.obcAcVolt else null,
                    usableEnergyKwh = usableEnergy
                )
                validMetric = true
            }
        }
        // 4. Battery Individual Cell Voltages (DID 0x2028 on ECU 01) - 96 cells
        else if (payload.contains(CanProtocol.CELLS_V_ID)) {
            val idx = payload.indexOf(CanProtocol.CELLS_V_ID)
            val start = idx + 60 // 30 bytes header offset before Cell 1
            if (idx >= 0 && payload.length >= start + (96 * 4)) {
                val cells = MutableList(96) { 0.0 }
                var minV = 999.0
                var maxV = 0.0
                var sumV = 0.0
                for (i in 0 until 96) {
                    val offset = start + (i * 4)
                    val rawWord = payload.substring(offset, offset + 4).toIntOrNull(16) ?: continue
                    val cellV = rawWord * 0.0002
                    cells[i] = cellV
                    if (cellV > 0.5 && cellV < 5.0) {
                        if (cellV < minV) minV = cellV
                        if (cellV > maxV) maxV = cellV
                        sumV += cellV
                    }
                }
                if (minV < 100.0 && maxV > 0.0) {
                    updated = updated.copy(
                        cellVoltages = cells,
                        cellMinV = minV,
                        cellMaxV = maxV,
                        cellAvgV = sumV / 96.0,
                        cellMinMv = (minV * 1000.0).roundToInt(),
                        cellMaxMv = (maxV * 1000.0).roundToInt(),
                        cellDeltaMv = ((maxV - minV) * 1000.0).roundToInt()
                    )
                    validMetric = true
                }
            }
        }
        // 5. Battery Module Temperatures & Battery Coolant Temperature (DID 0x202C on ECU 01)
        else if (payload.contains(CanProtocol.BAT_MODULE_TEMPS_ID)) {
            val idx = payload.indexOf(CanProtocol.BAT_MODULE_TEMPS_ID)
            val start = idx + 124 // 62 bytes header offset
            if (idx >= 0 && payload.length >= start + (6 * 4)) {
                val temps = MutableList(6) { 0.0 }
                var minT = 999.0
                var maxT = -999.0
                var sumT = 0.0
                var validCount = 0
                for (i in 0 until 6) {
                    val offset = start + (i * 4)
                    val rawVal = payload.substring(offset, offset + 4).toIntOrNull(16)?.toShort() ?: continue
                    val t = rawVal / 10.0
                    temps[i] = t
                    if (t > -40.0 && t < 100.0) {
                        if (t < minT) minT = t
                        if (t > maxT) maxT = t
                        sumT += t
                        validCount++
                    }
                }
                if (validCount > 0) {
                    val avgT = ((sumT / validCount) * 10.0).roundToInt() / 10.0
                    val spread = ((maxT - minT) * 10.0).roundToInt() / 10.0
                    updated = updated.copy(
                        moduleTemps = temps,
                        batTempMin = minT,
                        batTempMax = maxT,
                        batTemp = avgT,
                        batTempSpread = spread
                    )
                    validMetric = true
                }
            }

            // Battery thermal loop coolant temperature (byte 208..209, signed 0.1 °C/bit)
            val coolantRaw = readS16(payload, idx, 208)
            if (coolantRaw != null) {
                val coolantTemp = coolantRaw / 10.0
                if (coolantTemp in -40.0..100.0) {
                    updated = updated.copy(batCoolantTemp = coolantTemp)
                    validMetric = true
                }
            }
        }
        // 6. BMS Pack Telemetry: Voltage (0.05 V), Current (0.02 A), Motor RPM & Torque, Power Limits, Cabin Temp, BMS 12V (DID 0x202A on ECU 01)
        else if (payload.contains(CanProtocol.BATTEMP_ID)) {
            val idx = payload.indexOf(CanProtocol.BATTEMP_ID)

            val rpmRaw = readS16(payload, idx, 33) // 0.25 RPM/bit (divide by 4)
            if (rpmRaw != null) {
                val rpm = (rpmRaw / 4.0).roundToInt()
                if (rpm in -15000..15000) {
                    updated = updated.copy(motorRpm = rpm)
                    validMetric = true
                }
            }

            val torqueRaw = readS16(payload, idx, 44) // 0.02 Nm/bit (+ = driving, - = regen)
            if (torqueRaw != null) {
                val torqueNm = torqueRaw / 50.0
                if (torqueNm in -400.0..400.0) {
                    updated = updated.copy(motorTorqueNm = torqueNm)
                    validMetric = true
                }
            }

            val packVoltRaw = readU16(payload, idx, 58) // 0.05 V/bit
            val packAmpRaw = readS16(payload, idx, 60)  // 0.02 A/bit, + = discharge, - = regen/charge
            if (packVoltRaw != null && packAmpRaw != null) {
                val packVolt = ((packVoltRaw * 0.05) * 100.0).roundToInt() / 100.0
                val packAmp = ((packAmpRaw * 0.02) * 100.0).roundToInt() / 100.0
                if (packVolt in 200.0..450.0 && packAmp in -600.0..600.0) {
                    val powerKw = ((packVolt * packAmp / 1000.0) * 100.0).roundToInt() / 100.0
                    updated = updated.copy(
                        volt = packVolt,
                        amp = packAmp,
                        powerKw = powerKw
                    )
                    validMetric = true
                }
            }

            val maxDisRaw = readU16(payload, idx, 72) // 0.01 kW/bit
            if (maxDisRaw != null) {
                val maxDisKw = maxDisRaw / 100.0
                if (maxDisKw in 0.0..250.0) {
                    updated = updated.copy(maxDischargeKw = maxDisKw)
                    validMetric = true
                }
            }

            val maxRegRaw = readS16(payload, idx, 74) // 0.01 kW/bit (negative signed limit -> store magnitude)
            if (maxRegRaw != null) {
                val maxRegKw = abs(maxRegRaw) / 100.0
                if (maxRegKw in 0.0..250.0) {
                    updated = updated.copy(maxRegenKw = maxRegKw)
                    validMetric = true
                }
            }

            // Cabin air temperature is a 1-byte signed integer at byte 107 (supports sub-zero °C in winter)
            val cabinRaw = readS8(payload, idx, 107)
            if (cabinRaw != null && cabinRaw in -50..100) {
                updated = updated.copy(cabinTemp = cabinRaw)
                validMetric = true
            }

            val auxBmsRaw = readU16(payload, idx, 109) // mV (0.001 V/bit)
            if (auxBmsRaw != null) {
                val auxV = ((auxBmsRaw / 1000.0) * 100.0).roundToInt() / 100.0
                if (auxV in 6.0..18.0) {
                    updated = updated.copy(auxBat = auxV, hasBmsAuxBat = true)
                    validMetric = true
                }
            }

            // Fallback BMS capacity / SOH (Ah, 0.01 Ah/bit) if DID 0x2021 not yet received
            if (updated.soh <= 0.0) {
                val capRaw = readU16(payload, idx, 170)
                if (capRaw != null) {
                    val capAh = capRaw / 100.0
                    if (capAh in 20.0..120.0) {
                        val usableEnergy = if (updated.soc > 0) {
                            ((CanProtocol.HONDA_E_NET_CAPACITY_KWH * (capAh / 100.0) * (updated.soc / 100.0)) * 10.0).roundToInt() / 10.0
                        } else updated.usableEnergyKwh
                        updated = updated.copy(soh = capAh, usableEnergyKwh = usableEnergy)
                        validMetric = true
                    }
                }
            }

            // Battery pack temperatures fallback if 6-module DID 0x202C not yet received
            if (updated.batTempMin <= -50.0) {
                val t1 = readS16(payload, idx, 204)?.let { it / 10.0 }
                val t2 = readS16(payload, idx, 206)?.let { it / 10.0 }
                if (t1 != null && t2 != null && t1 in -40.0..100.0 && t2 in -40.0..100.0) {
                    val bMax = max(t1, t2)
                    val bMin = min(t1, t2)
                    val bAvg = (((bMin + bMax) / 2.0) * 10.0).roundToInt() / 10.0
                    val spread = ((bMax - bMin) * 10.0).roundToInt() / 10.0
                    updated = updated.copy(
                        batTempMin = bMin,
                        batTempMax = bMax,
                        batTemp = bAvg,
                        batTempSpread = spread
                    )
                    validMetric = true
                } else if (t1 != null && t1 in -40.0..100.0) {
                    updated = updated.copy(
                        batTempMin = t1,
                        batTempMax = t1,
                        batTemp = t1,
                        batTempSpread = 0.0
                    )
                    validMetric = true
                }
            }
        }
        // 7. Electric Motor Temperature (DID 0x2114 on ECU 02)
        else if (payload.contains(CanProtocol.MOTOR_TEMP_ID)) {
            val idx = payload.indexOf(CanProtocol.MOTOR_TEMP_ID)
            val motorTempRaw = readU8(payload, idx, 17)
            if (motorTempRaw != null) {
                val motorTemp = motorTempRaw - 40
                if (motorTemp in -50..200) {
                    updated = updated.copy(motorTemp = motorTemp)
                    validMetric = true
                }
            }
        }
        // 8. Electric Motor RPM, Real Drive Gear (P/D/R/N) & Inverter IGBT Temperatures (DID 0x2116 on ECU 02)
        else if (payload.contains(CanProtocol.MOTOR_INV_ID)) {
            val idx = payload.indexOf(CanProtocol.MOTOR_INV_ID)
            val rpm = readS16(payload, idx, 32)
            if (rpm != null && rpm in -15000..15000) {
                updated = updated.copy(motorRpm = rpm)
                validMetric = true
            }

            // Actual MCU drive gear state:
            // byte 139: 0x01 = D, 0x0A = R, 0x00 = P or N
            // byte 141 bit 7 (0x80): 1 = Neutral (N), 0 = Park (P) when byte 139 == 0x00
            val gearByte = readU8(payload, idx, 139)
            val gearFlagByte = readU8(payload, idx, 141)
            if (gearByte != null) {
                val parsedGear = when (gearByte) {
                    0x01 -> DriveGear.DRIVE
                    0x0A -> DriveGear.REVERSE
                    0x00 -> if (gearFlagByte != null && (gearFlagByte and 0x80) != 0) {
                        DriveGear.NEUTRAL
                    } else {
                        DriveGear.PARK
                    }
                    else -> DriveGear.NEUTRAL
                }
                updated = updated.copy(driveGear = parsedGear)
                validMetric = true
            }

            // 6 IGBT phase temperature sensors (bytes 163..168, offset -40 °C) -> report hottest IGBT
            var maxIgbt: Int? = null
            for (byteOff in 163..168) {
                val raw = readU8(payload, idx, byteOff) ?: continue
                val temp = raw - 40
                if (temp in -50..200) {
                    if (maxIgbt == null || temp > maxIgbt) {
                        maxIgbt = temp
                    }
                }
            }
            if (maxIgbt != null) {
                updated = updated.copy(invTemp = maxIgbt)
                validMetric = true
            }
        }
        // 9. 12V IBS Auxiliary Battery Sensor: Voltage, Current, State of Charge (DID 0x2681 on ECU 07)
        else if (payload.contains(CanProtocol.IBS_12V_ID)) {
            val idx = payload.indexOf(CanProtocol.IBS_12V_ID)

            val ibsVoltRaw = readU16(payload, idx, 9) // 1/1024 V/bit
            if (ibsVoltRaw != null && !updated.hasBmsAuxBat) {
                val ibsV = ((ibsVoltRaw / 1024.0) * 100.0).roundToInt() / 100.0
                if (ibsV in 6.0..18.0) {
                    updated = updated.copy(auxBat = ibsV)
                    validMetric = true
                }
            }

            val ibsAmpRaw = readS16(payload, idx, 11) // Raw IBS: 0.01 A/bit (+ = charging) -> negate to match HV (+ = discharging, - = charging)
            if (ibsAmpRaw != null) {
                val ibsA = if (ibsAmpRaw == 0) 0.0 else -(ibsAmpRaw / 100.0)
                if (ibsA in -200.0..200.0) {
                    updated = updated.copy(auxBatAmp = ibsA)
                    validMetric = true
                }
            }

            val ibsSocRaw = readU8(payload, idx, 21) // 0.5 %/bit
            if (ibsSocRaw != null) {
                val socPct = (ibsSocRaw / 2.0).roundToInt()
                if (socPct in 0..100) {
                    updated = updated.copy(auxBatSoc = socPct)
                    validMetric = true
                }
            }
        }
        // 10. ODO / Odometer (DID 0x7022 on ECU 60)
        else if (payload.contains(CanProtocol.ODO_ID)) {
            val idx = payload.indexOf(CanProtocol.ODO_ID)
            val odo = readU32(payload, idx, 8)
            if (odo != null) {
                updated = updated.copy(odo = odo)
                validMetric = true
            }
        }
        // 11. Dashboard Estimated Range (DID 0x702A on ECU 60)
        else if (payload.contains(CanProtocol.RANGE_DASH_ID)) {
            val idx = payload.indexOf(CanProtocol.RANGE_DASH_ID)
            val range = readU16(payload, idx, 17)
            if (range != null) {
                updated = updated.copy(rangeFromDash = range)
                validMetric = true
            }
        }
        // 12. 12V Auxiliary Battery Voltage fallback (ATRV)
        else {
            val match = AUX_BAT_REGEX.find(payload)
            val auxV = match?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            if (auxV != null) {
                if (!updated.hasBmsAuxBat) {
                    updated = updated.copy(auxBat = auxV)
                }
                validMetric = true
            }
        }

        // Compute fallback cell delta from SoC delta if real 96-cell frame not yet received
        if (!updated.hasCellVoltageData && updated.volt > 0.0) {
            val avgCellV = updated.volt / 96.0
            if (updated.socDelta > 0.0) {
                val deltaMv = (updated.socDelta * 6.5).roundToInt()
                val halfDeltaV = deltaMv / 2000.0
                val minV = avgCellV - halfDeltaV
                val maxV = avgCellV + halfDeltaV
                updated = updated.copy(
                    cellMinMv = (minV * 1000.0).roundToInt(),
                    cellMaxMv = (maxV * 1000.0).roundToInt(),
                    cellDeltaMv = deltaMv
                )
            }
        }

        return ParseResult(updated, validMetric, detectedVin)
    }

    private fun readU8(payload: String, didIdx: Int, byteOffset: Int): Int? {
        if (didIdx < 0) return null
        val start = didIdx + (byteOffset * 2)
        if (start + 2 > payload.length) return null
        return payload.substring(start, start + 2).toIntOrNull(16)
    }

    private fun readS8(payload: String, didIdx: Int, byteOffset: Int): Int? =
        readU8(payload, didIdx, byteOffset)?.toByte()?.toInt()

    private fun readU16(payload: String, didIdx: Int, byteOffset: Int): Int? {
        if (didIdx < 0) return null
        val start = didIdx + (byteOffset * 2)
        if (start + 4 > payload.length) return null
        return payload.substring(start, start + 4).toIntOrNull(16)
    }

    private fun readS16(payload: String, didIdx: Int, byteOffset: Int): Int? =
        readU16(payload, didIdx, byteOffset)?.toShort()?.toInt()

    private fun readU32(payload: String, didIdx: Int, byteOffset: Int): Int? {
        if (didIdx < 0) return null
        val start = didIdx + (byteOffset * 2)
        if (start + 8 > payload.length) return null
        return payload.substring(start, start + 8).toIntOrNull(16)
    }

    private fun parseVin(payload: String): String? {
        val idx = payload.indexOf(CanProtocol.VIN_ID)
        val hexPart = when {
            idx >= 0 && payload.length >= idx + 42 -> payload.substring(idx + 8, idx + 42)
            payload.length >= 44 -> payload.substring(10, 44)
            else -> return null
        }
        val decoded = hexToAscii(hexPart).trim()
        return decoded.takeIf { it.isNotEmpty() && it != "HONDA_E" }
    }

    private fun hexToAscii(hexStr: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i + 2 <= hexStr.length) {
            val code = hexStr.substring(i, i + 2).toIntOrNull(16)
            if (code != null && code in 32..126) {
                sb.append(code.toChar())
            }
            i += 2
        }
        return sb.toString()
    }
}
