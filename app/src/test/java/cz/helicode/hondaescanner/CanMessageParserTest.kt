package cz.helicode.hondaescanner

import cz.helicode.hondaescanner.data.can.CanMessageParser
import cz.helicode.hondaescanner.model.ChargingConnection
import cz.helicode.hondaescanner.model.DriveGear
import cz.helicode.hondaescanner.model.VehicleTelemetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying Honda e UDS / ISO-TP frame reassembly and decoding
 * against authentic CAN traffic captured from a real Honda e Advance.
 */
class CanMessageParserTest {

    @Test
    fun parseVin_realHondaEFrame() {
        val rawLines = listOf(
            "18DAF107101862F190114A48",
            "18DAF107214D5A4337383430",
            "18DAF107224C583230353935",
            "18DAF1072331000000555555"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals("JHMZC7840LX205951", result.detectedVin)
        assertEquals("JHMZC7840LX205951", result.telemetry.vin)
    }

    @Test
    fun parseOdo_realHondaEFrame() {
        val rawLines = listOf(
            "18DAF1601039627022EC0000",
            "18DAF16021000000005A5F00",
            "18DAF1602200000000000000"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(23135, result.telemetry.odo)
    }

    @Test
    fun parseDashRange_realHondaEFrame() {
        val rawLines = listOf(
            "18DAF160103962702A3FC000",
            "18DAF1602100000000000000",
            "18DAF1602200000000004800"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(72, result.telemetry.rangeFromDash)
    }

    @Test
    fun parseNegativeAmbientTemp_realHondaEFrame() {
        val rawLines = listOf(
            "18DAF1601039627028F8F000",
            "18DAF1602100000004050001",
            "18DAF16022000000000FFB0F",
            "18DAF16023FA000000000000"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(-6, result.telemetry.ambientTemp)
    }

    @Test
    fun parseSohPowerObcAndPins_realHondaEFrame() {
        val rawLines = listOf(
            "18DAF11510F6622021DFEF3F",
            "18DAF11521FFFFFFFFFFFFFF",
            "18DAF11522FFFFFFFFFFFFFF",
            "18DAF11523FFFFFFFF3CFFFF",
            "18DAF11524F30F0064270000",
            "18DAF1152522FFF10DACFFF9",
            "18DAF1152600060601030000",
            "18DAF1152703020000000000",
            "18DAF115280000FF00FB8228",
            "18DAF1152928282801010101",
            "18DAF1152A0100011F000000",
            "18DAF1152B00000000000000",
            "18DAF1152C00000000000000",
            "18DAF1152D00000000100400",
            "18DAF1152E001FD4000005DC",
            "18DAF1152F000000000005AC",
            "18DAF11520059C05ADEA6027",
            "18DAF1152110114E4E0000FF",
            "18DAF1152200FB20FF280000",
            "18DAF1152300000001000010",
            "18DAF115240023333CD1D20E",
            "18DAF11525E7002803FF00FF"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(81.48, result.telemetry.soh, 0.01)
        assertEquals(38.15, result.telemetry.socBms!!, 0.01)
        assertEquals(350.0, result.telemetry.volt, 0.01)
        assertEquals(350.0, result.telemetry.dcLinkVolt!!, 0.01)
        assertNull(result.telemetry.obcAcVolt) // 3.4 V unplugged ADC bias must not be reported as AC mains
        assertEquals(0.35, result.telemetry.powerKw, 0.01)
        assertEquals(131.16, result.telemetry.maxDischargeKw!!, 0.01)
        assertEquals(118.22, result.telemetry.maxRegenKw!!, 0.01)
        assertEquals(1.00, result.telemetry.amp, 0.01)
        assertEquals(6, result.telemetry.obcTempA)
        assertEquals(6, result.telemetry.obcTempB)
        assertEquals(1, result.telemetry.acPinTemp)
        assertEquals(3, result.telemetry.dcPinTemp)
    }

    @Test
    fun parseObcDcLinkAndChargingPins_coldWeatherHondaEFrame() {
        val rawLines = listOf(
            "18DAF11510F6622021DFEF3F",
            "18DAF11521FFFFFFFFFFFFFF",
            "18DAF11522FFFFFFFFFFFFFF",
            "18DAF11523FFFFFFFF3CFFFF",
            "18DAF11524F30F0064270000",
            "18DAF1152522FFF10F13FFF9",
            "18DAF1152600020200010000",
            "18DAF1152701000000000000",
            "18DAF115280000FF00FB0229",
            "18DAF1152929292901010101",
            "18DAF1152A01000100000000",
            "18DAF1152B00000000000000",
            "18DAF1152C00000000000000",
            "18DAF1152D00000000100400",
            "18DAF1152E001FAA000005DC",
            "18DAF1152F000000000005BA",
            "18DAF1152005A905BAEA6027",
            "18DAF1152110114D4D0000FF",
            "18DAF1152200FB20FF280000",
            "18DAF115230000000A000010",
            "18DAF1152404973AA2F5AC22"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(81.06, result.telemetry.soh, 0.01)
        assertEquals(385.9, result.telemetry.dcLinkVolt!!, 0.01)
        assertEquals(2, result.telemetry.obcTempA)
        assertEquals(2, result.telemetry.obcTempB)
        assertEquals(0, result.telemetry.acPinTemp)
        assertEquals(1, result.telemetry.dcPinTemp)
        assertEquals(11.75, result.telemetry.powerKw, 0.01)
        assertEquals(150.10, result.telemetry.maxDischargeKw!!, 0.01)
        assertEquals(26.44, result.telemetry.maxRegenKw!!, 0.01)
        assertNull(result.telemetry.obcAcVolt)
    }

    @Test
    fun parseSocAndCharging_realHondaEFrame() {
        val rawLines = listOf(
            "18DAF11510F6622029FFFFFF",
            "18DAF11521FFFFFFFCFFF9FF",
            "18DAF11522FFFFFFFFFF0000",
            "18DAF1152300000000000000",
            "18DAF1152400000000000000",
            "18DAF1152500000050DC0000",
            "18DAF11526000000FF00FD6C",
            "18DAF11527003C003251B1F8",
            "18DAF115281D47380005FBE0",
            "18DAF115291B54000B002210",
            "18DAF1152AFA109D00000000",
            "18DAF1152B010ED60000001F",
            "18DAF1152C800022F82000FF",
            "18DAF1152DFF000000000000",
            "18DAF1152E12FE0000000000",
            "18DAF1152F00000000000000",
            "18DAF1152000000000000000",
            "18DAF1152100000000900000",
            "18DAF1152200000000000000",
            "18DAF1152300000000000000"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(37.98, result.telemetry.soc, 0.001)
        assertEquals(0.0, result.telemetry.speedCan!!, 0.01)
        assertFalse(result.telemetry.isCharging)
        assertEquals(ChargingConnection.NC, result.telemetry.chargingConnection)
    }

    @Test
    fun parseSocAndCanSpeed_drivingHondaEFrame() {
        val rawLines = listOf(
            "18DAF11510F6622029FFFFFF",
            "18DAF11521FFFFFFFCFFF9FF",
            "18DAF11522FFFFFFFFFF0000",
            "18DAF1152300000000000000",
            "18DAF1152400000000000000",
            "18DAF1152500000050D70000",
            "18DAF11526000000FF00FD6C",
            "18DAF11527000AFFF651B1F8",
            "18DAF115281D4E9C0055FCE6",
            "18DAF115291E2900E2005822",
            "18DAF1152A5B21DA149E0000",
            "18DAF1152B01228000050000",
            "18DAF1152C000153F82000FF",
            "18DAF1152DFF000000000000",
            "18DAF1152E1A8A0000000000",
            "18DAF1152F00000000000000",
            "18DAF1152000000000000000",
            "18DAF1152100000000900000",
            "18DAF1152200000000000000",
            "18DAF1152300000000000000"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(88.32, result.telemetry.soc, 0.001)
        assertEquals(52.78, result.telemetry.speedCan!!, 0.01)
        assertEquals(52.78, result.telemetry.effectiveSpeed, 0.01)
        assertEquals(DriveGear.DRIVE, result.telemetry.computeGear(isActiveSession = true))
    }

    @Test
    fun parsePackBmsVoltAmpCabinAnd12V_realHondaEFrame() {
        val rawLines = listOf(
            "18DAF10110F662202A380F3F",
            "18DAF10121FFFFFFFFFFFFE7",
            "18DAF10122FFFC03FFF2B33F",
            "18DAF10123FF33333333FF20",
            "18DAF10124F8000000003443",
            "18DAF1012548000000000000",
            "18DAF101260002DD01150000",
            "18DAF1012781003938035820",
            "18DAF101284D023D1E27060B",
            "18DAF101291A151E2202441A",
            "18DAF1012A8AFCE63A84F49C",
            "18DAF1012B222621DA4E994E",
            "18DAF1012C6B00002DE00000",
            "18DAF1012D2DE001200805AA",
            "18DAF1012E001400DCFF1C03",
            "18DAF1012F02000018FD3854"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(4306, result.telemetry.motorRpm)
        assertEquals(5.54, result.telemetry.motorTorqueNm!!, 0.01)
        assertEquals(385.95, result.telemetry.volt, 0.01)
        assertEquals(30.94, result.telemetry.amp, 0.01)
        assertEquals(11.94, result.telemetry.powerKw, 0.01)
        assertEquals(149.80, result.telemetry.maxDischargeKw!!, 0.01)
        assertEquals(29.16, result.telemetry.maxRegenKw!!, 0.01)
        assertEquals(24, result.telemetry.cabinTemp)
        assertEquals(14.42, result.telemetry.auxBat, 0.01)
        assertTrue(result.telemetry.hasBmsAuxBat)
    }

    @Test
    fun parseNegativeCabinTemp_subZeroWinter202A() {
        val rawLines = listOf(
            "18DAF10110F662202A380F3F",
            "18DAF10121FFFFFFFFFFFFE7",
            "18DAF10122FFFC03FFF2B33F",
            "18DAF10123FF33333333FF20",
            "18DAF10124F8000000003443",
            "18DAF1012548000000000000",
            "18DAF101260002DD01150000",
            "18DAF1012781003938035820",
            "18DAF101284D023D1E27060B",
            "18DAF101291A151E2202441A",
            "18DAF1012A8AFCE63A84F49C",
            "18DAF1012B222621DA4E994E",
            "18DAF1012C6B00002DE00000",
            "18DAF1012D2DE001200805AA",
            "18DAF1012E001400DCFF1C03",
            "18DAF1012F020000FBFD3854" // byte 106 = 00, byte 107 = FB (-5 °C cabin), byte 108 = FD (-3 °C ambient)
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(-5, result.telemetry.cabinTemp)
    }

    @Test
    fun parseModuleAndBatteryCoolantTemps_realHondaEFrame() {
        val rawLines = listOf(
            "18DAF10110F662202C00FFF0",
            "18DAF1012100FFF000FFFFFF",
            "18DAF10122F3F33F00000000",
            "18DAF101230000384FFFFF00",
            "18DAF1012400000000000000",
            "18DAF1012500000000B6F0B7",
            "18DAF10126C0B6F0B6F0B740",
            "18DAF10127B7300000000000",
            "18DAF1012800000000000000",
            "18DAF1012900180015001700",
            "18DAF1012A18001700170000",
            "18DAF1012B00000000000000",
            "18DAF1012C00000003030303",
            "18DAF1012D01000000000000",
            "18DAF1012E00000000000000",
            "18DAF1012F03010000AF70AF",
            "18DAF1012070AF7000000000",
            "18DAF101210000000000001A",
            "18DAF101223400003520032A",
            "18DAF1012301AA0000000000",
            "18DAF1012400000000000000",
            "18DAF1012500000000000000",
            "18DAF1012600000000000000",
            "18DAF1012700000000000000",
            "18DAF1012800000000000000",
            "18DAF1012900000000000000",
            "18DAF1012A00000010030600",
            "18DAF1012B000000110000B2",
            "18DAF1012CB2A8C0A8D0A890",
            "18DAF1012DA8E00016001600",
            "18DAF1012E17001622C70000",
            "18DAF1012F00000000000000",
            "18DAF1012000000000000000",
            "18DAF1012100000000000000",
            "18DAF1012200000000000000",
            "18DAF1012300005555555555"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(listOf(2.4, 2.1, 2.3, 2.4, 2.3, 2.3), result.telemetry.moduleTempsBankA)
        assertEquals(12, result.telemetry.moduleTemps.size)
        assertEquals(2.1, result.telemetry.batTempMin, 0.01)
        assertEquals(2.4, result.telemetry.batTempMax, 0.01)
        assertEquals(2.3, result.telemetry.batCoolantTemp!!, 0.01)
    }

    @Test
    fun parseObcAcMainsVoltage_acConnectedAndClearedOnUnplug() {
        val acLines = listOf(
            "18DAF11510F6622021DFEF3F",
            "18DAF11521FFFFFFFFFFFFFF",
            "18DAF11522FFFFFFFFFFFFFF",
            "18DAF11523FFFFFFFF3CFFFF",
            "18DAF11524F30F0064270009", // byte 33 = 0x09
            "18DAF1152506FFF10DACFFF9", // byte 34 = 0x06 -> 0x0906 = 2310 = 231.0 V AC mains
            "18DAF1152600060601030000",
            "18DAF1152703020000000000",
            "18DAF115280000FF00FB8228",
            "18DAF1152928282801010101",
            "18DAF1152A0100011F000000",
            "18DAF1152B00000000000000",
            "18DAF1152C00000000000000",
            "18DAF1152D00000000100400",
            "18DAF1152E001FD4000005DC",
            "18DAF1152F000000000005AC",
            "18DAF11520059C05ADEA6027",
            "18DAF1152110114E4E0000FF",
            "18DAF1152200FB20FF280000",
            "18DAF1152300000001000010",
            "18DAF115240023333CD1D20E",
            "18DAF11525E7002803FF00FF"
        )
        val acResult = CanMessageParser.parsePayload(VehicleTelemetry(), CanMessageParser.reassembleResponse(acLines))
        assertTrue(acResult.parsedValidMetric)
        assertEquals(231.0, acResult.telemetry.obcAcVolt!!, 0.01)

        // When 222029 subsequently reports unplugged (NC), obcAcVolt must be cleared
        val unplugged2029 = listOf(
            "18DAF11510F6622029FFFFFF",
            "18DAF11521FFFFFFFCFFF9FF",
            "18DAF11522FFFFFFFFFF0000",
            "18DAF1152300000000000000",
            "18DAF1152400000000000000",
            "18DAF1152500000050DC0000",
            "18DAF11526000000FF00FD6C",
            "18DAF11527003C003251B1F8",
            "18DAF115281D47380005FBE0",
            "18DAF115291B54000B002210",
            "18DAF1152AFA109D00000000",
            "18DAF1152B010ED60000001F",
            "18DAF1152C800022F82000FF",
            "18DAF1152DFF000000000000",
            "18DAF1152E12FE0000000000",
            "18DAF1152F00000000000000",
            "18DAF1152000000000000000",
            "18DAF1152100000000900000",
            "18DAF1152200000000000000",
            "18DAF1152300000000000000"
        )
        val afterUnplug = CanMessageParser.parsePayload(
            acResult.telemetry,
            CanMessageParser.reassembleResponse(unplugged2029)
        )
        assertEquals(ChargingConnection.NC, afterUnplug.telemetry.chargingConnection)
        assertNull(afterUnplug.telemetry.obcAcVolt)
    }

    @Test
    fun parseMotorTemp_realHondaEFrame() {
        val rawLines = listOf(
            "18DAF102106F622114F7BFFF",
            "18DAF102210F018007800000",
            "18DAF1022278000098460100",
            "18DAF1022303013900004645"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(30, result.telemetry.motorTemp)
    }

    @Test
    fun parseMotorRpmAndInverterTemp_realHondaEFrame() {
        val rawLines = listOf(
            "18DAF10210F6622116CF8E7F",
            "18DAF10221FFFF3FF007987F",
            "18DAF10222FFAF020FFFF807",
            "18DAF10223E7FFFFFFFF8FFF",
            "18DAF10224FFFC0CDC2A111F",
            "18DAF102250100AF01280000",
            "18DAF10226001147690000C3",
            "18DAF1022702808181000000",
            "18DAF1022800000000000000",
            "18DAF1022900000000000000",
            "18DAF1022A00000000000001",
            "18DAF1022B0290FB1C000100",
            "18DAF1022C00000000000000",
            "18DAF1022D00016901280000",
            "18DAF1022E01550000000000",
            "18DAF1022F07013800B60010",
            "18DAF10220FF8A0AE9010101",
            "18DAF102211100010401010C",
            "18DAF1022200000000010001",
            "18DAF1022311000000000000",
            "18DAF1022401F70203560055",
            "18DAF1022530553053905490",
            "18DAF1022655A00000000000",
            "18DAF102270000002B2C2B2A",
            "18DAF102282B2D2828000000"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(4383, result.telemetry.motorRpm)
        assertEquals(5, result.telemetry.invTemp)
        assertEquals(DriveGear.DRIVE, result.telemetry.driveGear)
        assertEquals(DriveGear.DRIVE, result.telemetry.computeGear(isActiveSession = true))
    }

    @Test
    fun parseRealDriveGearReverseAndPark_realHondaEFrames() {
        val reverseLines = listOf(
            "18DAF10210F6622116CF8E7F",
            "18DAF10221FFFF3FF007987F",
            "18DAF10222FFAF020FFFF807",
            "18DAF10223E7FFFFFFFF8FFF",
            "18DAF10224FFFC0CED0300AF",
            "18DAF10225010040F95C0000",
            "18DAF102260011576F0000C3",
            "18DAF1022702808181000000",
            "18DAF1022800000000000000",
            "18DAF1022900000000000000",
            "18DAF1022A0000000000FDF9",
            "18DAF1022B028F00FFFDF900",
            "18DAF1022C00000000000000",
            "18DAF1022D00F92DF95C0000",
            "18DAF1022EF8DD00000000FD",
            "18DAF1022FEBFACCFCB8FF62",
            "18DAF10220041FFF94010101",
            "18DAF102211100010401010C",
            "18DAF1022200000000010001",
            "18DAF1022311000000000001",
            "18DAF102240AF7030359C059",
            "18DAF102253059B057105810",
            "18DAF1022659400000000000",
            "18DAF1022700000031323330",
            "18DAF1022831332828000000"
        )
        val revResult = CanMessageParser.parsePayload(VehicleTelemetry(), CanMessageParser.reassembleResponse(reverseLines))
        assertTrue(revResult.parsedValidMetric)
        assertEquals(175, revResult.telemetry.motorRpm) // Honda e reports positive RPM magnitude even in Reverse
        assertEquals(11, revResult.telemetry.invTemp)
        assertEquals(DriveGear.REVERSE, revResult.telemetry.driveGear)
        assertEquals(DriveGear.REVERSE, revResult.telemetry.computeGear(isActiveSession = true))

        val parkLines = listOf(
            "18DAF10210F6622116CF8E7F",
            "18DAF10221FFFF3FF007987F",
            "18DAF10222FFAF020FFFF807",
            "18DAF10223E7FFFFFFFF8FFF",
            "18DAF10224FFFC0C60000000",
            "18DAF1022501000000000000",
            "18DAF102260011937C0000C3",
            "18DAF1022702808180000000",
            "18DAF1022800000000000000",
            "18DAF1022900000000000000",
            "18DAF1022A00000000000000",
            "18DAF1022B028F0000000000",
            "18DAF1022C00000000000000",
            "18DAF1022D00000000000000",
            "18DAF1022E00010000000000",
            "18DAF1022F0A000100180027",
            "18DAF1022000180001020201",
            "18DAF102211100000101000C",
            "18DAF1022200000000010001",
            "18DAF1022311000000000001",
            "18DAF1022400F70203565054",
            "18DAF10225005460536054A0",
            "18DAF1022654900000000000",
            "18DAF102270000002B2A2A2A",
            "18DAF102282B2B2828000000"
        )
        val parkResult = CanMessageParser.parsePayload(revResult.telemetry, CanMessageParser.reassembleResponse(parkLines))
        assertTrue(parkResult.parsedValidMetric)
        assertEquals(0, parkResult.telemetry.motorRpm)
        assertEquals(3, parkResult.telemetry.invTemp)
        assertEquals(DriveGear.PARK, parkResult.telemetry.driveGear)
        assertEquals(DriveGear.PARK, parkResult.telemetry.computeGear(isActiveSession = true))

        // Real Neutral (N) frame captured at a traffic light stop (byte 139 = 0x00, byte 141 = 0x82 with bit 7 set)
        val neutralLines = listOf(
            "18DAF10210F6622116CF8E7F",
            "18DAF10221FFFF3FF007987F",
            "18DAF10222FFAF020FFFF807",
            "18DAF10223E7FFFFFFFF8FFF",
            "18DAF10224FFFC0C76000000",
            "18DAF1022501000000000000",
            "18DAF102260011B1960000C3",
            "18DAF1022702808180000000",
            "18DAF1022800000000000000",
            "18DAF1022900000000000000",
            "18DAF1022A00000000000000",
            "18DAF1022B02910000000000",
            "18DAF1022C00000000000000",
            "18DAF1022D00000000000000",
            "18DAF1022EFFFC0000000000",
            "18DAF1022F0BFFFD00100027",
            "18DAF1022000180000020201",
            "18DAF102211100000101000C",
            "18DAF1022200000000010001",
            "18DAF10223110000000000FF",
            "18DAF1022400F78203570055",
            "18DAF1022590562054A055A0",
            "18DAF1022655E00000000000",
            "18DAF102270000002D2C2D2C",
            "18DAF102282D2D2828000000"
        )
        val neutralResult = CanMessageParser.parsePayload(parkResult.telemetry, CanMessageParser.reassembleResponse(neutralLines))
        assertTrue(neutralResult.parsedValidMetric)
        assertEquals(0, neutralResult.telemetry.motorRpm)
        assertEquals(5, neutralResult.telemetry.invTemp)
        assertEquals(DriveGear.NEUTRAL, neutralResult.telemetry.driveGear)
        assertEquals(DriveGear.NEUTRAL, neutralResult.telemetry.computeGear(isActiveSession = true))
    }

    @Test
    fun parseIbs12vBattery_realHondaEFrame() {
        val rawLines = listOf(
            "18DAF1071039622681FBFFCD",
            "18DAF1072180000039960028",
            "18DAF1072226FF000000C000",
            "18DAF1072307A8C08013DC7F"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(14.40, result.telemetry.auxBat, 0.01)
        assertNotNull(result.telemetry.auxBatAmp)
        assertEquals(-0.40, result.telemetry.auxBatAmp!!, 0.01)
        assertEquals(84, result.telemetry.auxBatSoc)

        // Ensure ATRV fallback does not overwrite BMS 12V once received
        val withBms = result.telemetry.copy(auxBat = 14.42, hasBmsAuxBat = true)
        val afterAtrv = CanMessageParser.parsePayload(withBms, "14.7V")
        assertEquals(14.42, afterAtrv.telemetry.auxBat, 0.001)
    }

    @Test
    fun parseAuxBatteryVoltage_atrvResponse() {
        val payload = CanMessageParser.reassembleResponse(listOf("14.5V"))
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload)

        assertTrue(result.parsedValidMetric)
        assertEquals(14.5, result.telemetry.auxBat, 0.001)
    }

    @Test
    fun classifyDiscoveryResponse_positiveNegativeAndNoAnswer() {
        assertEquals(
            CanMessageParser.DiscoveryResponseKind.POSITIVE,
            CanMessageParser.classifyDiscoveryResponse("227060", "3962706000010002")
        )
        assertEquals(
            CanMessageParser.DiscoveryResponseKind.POSITIVE,
            CanMessageParser.classifyDiscoveryResponse("1902FF", "0359020F")
        )
        assertEquals(
            CanMessageParser.DiscoveryResponseKind.NEGATIVE_UDS,
            CanMessageParser.classifyDiscoveryResponse("227060", "037F2231")
        )
        assertEquals(
            CanMessageParser.DiscoveryResponseKind.NO_ANSWER,
            CanMessageParser.classifyDiscoveryResponse("1902FF", "NO DATA")
        )
        assertEquals(
            CanMessageParser.DiscoveryResponseKind.NO_ANSWER,
            CanMessageParser.classifyDiscoveryResponse("222010", "")
        )
    }

    @Test
    fun parseMaintenanceServiceIntervals_realHondaEFrame() {
        val rawLines = listOf(
            "18DAF1601039627060FFFFFF",
            "18DAF16021FFFF030140C400",
            "18DAF16022C0C0C084270F01",
            "18DAF1602314000000000000",
            "18DAF160240000270F270F02",
            "18DAF16025810CE9270F270F",
            "18DAF16026270F03EE270F27",
            "18DAF160270F000000000000",
            "18DAF1602800005555555555"
        )
        val payload = CanMessageParser.reassembleResponse(rawLines)
        val sourceEcu = CanMessageParser.extractSourceEcu(rawLines)
        val result = CanMessageParser.parsePayload(VehicleTelemetry(), payload, sourceEcu)

        assertEquals("60", sourceEcu)
        assertTrue(result.parsedValidMetric)
        assertEquals(276, result.telemetry.serviceDaysInspection)
        assertEquals(641, result.telemetry.serviceDaysCabinFilter)
        assertEquals(3305, result.telemetry.serviceDaysTransmission)
        assertEquals(1006, result.telemetry.serviceDaysBrakeFluid)
    }

    @Test
    fun parseBankBModuleTempsAndSoc_combinesWithBankA() {
        // First load Bank A (ECU 01) 6 module temps [2.4, 2.1, 2.3, 2.4, 2.3, 2.3] & coolant 2.3
        val bankALines = listOf(
            "18DAF10110F662202C00FFF0",
            "18DAF1012100FFF000FFFFFF",
            "18DAF10122F3F33F00000000",
            "18DAF101230000384FFFFF00",
            "18DAF1012400000000000000",
            "18DAF1012500000000B6F0B7",
            "18DAF10126C0B6F0B6F0B740",
            "18DAF10127B7300000000000",
            "18DAF1012800000000000000",
            "18DAF1012900180015001700",
            "18DAF1012A18001700170000",
            "18DAF1012B00000000000000",
            "18DAF1012C00000003030303",
            "18DAF1012D01000000000000",
            "18DAF1012E00000000000000",
            "18DAF1012F03010000AF70AF",
            "18DAF1012070AF7000000000",
            "18DAF101210000000000001A",
            "18DAF101223400003520032A",
            "18DAF1012301AA0000000000",
            "18DAF1012400000000000000",
            "18DAF1012500000000000000",
            "18DAF1012600000000000000",
            "18DAF1012700000000000000",
            "18DAF1012800000000000000",
            "18DAF1012900000000000000",
            "18DAF1012A00000010030600",
            "18DAF1012B000000110000B2",
            "18DAF1012CB2A8C0A8D0A890",
            "18DAF1012DA8E00016001600",
            "18DAF1012E17001622C70000"
        )
        val afterA = CanMessageParser.parsePayload(
            VehicleTelemetry(),
            CanMessageParser.reassembleResponse(bankALines),
            CanMessageParser.extractSourceEcu(bankALines)
        ).telemetry
        assertTrue(afterA.hasBankAModuleTemps)
        assertFalse(afterA.hasBankBModuleTemps)
        assertEquals(2.3, afterA.batCoolantTemp!!, 0.01)

        // Now load real Bank B (ECU 16) 6 module temps [10.3, 10.3, 10.3, 10.4, 10.7, 10.4]
        val bankBLines = listOf(
            "18DAF11610F662202C00FFF0",
            "18DAF1162100FFF000FFFFC3",
            "18DAF11622F3F33F00000000",
            "18DAF116230000000C000300",
            "18DAF1162400000000000000",
            "18DAF1162500000000A450A4",
            "18DAF1162670A470A400A380",
            "18DAF11627A4500000000000",
            "18DAF1162800000000000000",
            "18DAF1162900670067006700",
            "18DAF1162A68006B00680000",
            "18DAF1162B00000000000000"
        )
        val afterB = CanMessageParser.parsePayload(
            afterA,
            CanMessageParser.reassembleResponse(bankBLines),
            CanMessageParser.extractSourceEcu(bankBLines)
        ).telemetry
        assertEquals("16", CanMessageParser.extractSourceEcu(bankBLines))
        assertTrue(afterB.hasBankAModuleTemps)
        assertTrue(afterB.hasBankBModuleTemps)
        assertEquals(12, afterB.loadedModuleTempCount)
        assertEquals(listOf(10.3, 10.3, 10.3, 10.4, 10.7, 10.4), afterB.moduleTempsBankB)
        assertEquals(2.1, afterB.batTempMin, 0.01)
        assertEquals(10.7, afterB.batTempMax, 0.01)
        assertEquals(2.3, afterB.batCoolantTemp!!, 0.01) // Bank B must not clobber Bank A coolant temp
    }

    @Test
    fun parseDtcResponse_filtersNonFaultsAndParsesConfirmedAndPending() {
        // 1. Clean ECU (0 faults)
        val (okClean, dtcsClean) = CanMessageParser.parseDtcResponse(listOf("18DAF1600359024A"))
        assertTrue(okClean)
        assertTrue(dtcsClean.isEmpty())

        // 2. Real DA30 EPS frame with 1 confirmed historical DTC (U3003-1C, status 0x08) preceded by 7F1978 ResponsePending
        val (okEps, dtcsEps) = CanMessageParser.parseDtcResponse(
            listOf(
                "18DAF130037F1978",
                "18DAF13007590208F0031C08"
            )
        )
        assertTrue(okEps)
        assertEquals(1, dtcsEps.size)
        assertEquals("U3003-1C", dtcsEps[0].code)
        assertTrue(dtcsEps[0].isConfirmed)

        // 3. Real DA07 multi-frame with only 0x40 (testNotCompletedThisOperationCycle) + 0x55 padding -> MUST report 0 genuine faults!
        val (okBcm, dtcsBcm) = CanMessageParser.parseDtcResponse(
            listOf(
                "18DAF107102B5902CE1A4808",
                "18DAF10721401A4908401A47",
                "18DAF107220840084F084026",
                "18DAF10723C3084017190840",
                "18DAF10724171A0840171C08",
                "18DAF1072540171E0840171F",
                "18DAF1072608405555555555"
            )
        )
        assertTrue(okBcm)
        assertTrue(dtcsBcm.isEmpty())
    }
}
