package cz.helicode.hondaescanner.data.bluetooth

import androidx.annotation.StringRes
import cz.helicode.hondaescanner.R

object CanProtocol {
    const val CAN_BUS_SCAN_INTERVAL_MS = 1000L
    const val COMMAND_RESPONSE_TIMEOUT_MS = 350L
    const val DTC_RESPONSE_TIMEOUT_MS = 2500L
    const val COMMAND_DELAY_MS = 40L
    const val HONDA_E_NET_CAPACITY_KWH = 28.5
    const val MAX_RETRY = 5

    // Service 0x22 -> Positive response 0x62 DIDs
    const val VIN_ID = "62F190"
    const val AMBIENT_ID = "627028"
    const val ODO_ID = "627022"
    const val RANGE_DASH_ID = "62702A"
    const val MAINT_ID = "627060"
    const val SOH_ID = "622021"
    const val SOC_ID = "622029"
    const val CELLS_V_ID = "622028"
    const val BAT_MODULE_TEMPS_ID = "62202C"
    const val BATTEMP_ID = "62202A"
    const val MOTOR_TEMP_ID = "622114"
    const val MOTOR_INV_ID = "622116"
    const val IBS_12V_ID = "622681"

    val CONNECTION_COMMANDS = listOf(
        "ATWS",
        "ATE0",
        "ATSP7",
        "ATAT1",
        "ATH1",
        "ATL0",
        "ATS0",
        "ATRV",
        "ATAL",
        "ATCAF1",
        "ATSHDA01F1",
        "ATFCSH18DA01F1",
        "ATFCSD300000",
        "ATFCSM1",
        "ATCFC1",
        "ATCP18",
        "ATSHDA07F1",
        "ATFCSH18DA07F1",
        "ATCRA18DAF107",
        "22F190", // VIN
        "ATSHDA60F1",
        "ATFCSH18DA60F1",
        "ATCRA18DAF160",
        "227060"  // Maintenance Minder service intervals
    )

    val LOOP_COMMANDS = listOf(
        // 1. METER / CLUSTER (ECU 60)
        "ATSHDA60F1",
        "ATFCSH18DA60F1",
        "ATCRA18DAF160",
        "227028", // Ambient temperature (°C)
        "227022", // ODO / Odometer in km
        "22702A", // Instrument cluster dashboard range in km

        // 2. OBC / BMS GATEWAY (ECU 15)
        "ATSHDA15F1",
        "ATFCSH18DA15F1",
        "ATCRA18DAF115",
        "222021", // SOH/Capacity (Ah), BMS SoC (%), Power (kW), Max Discharge/Regen (kW), OBC AC/DC-link (V), OBC & Pin Temps
        "222029", // Display SOC (%), Cell SOC min/max, Charging status (AC/DC), Vehicle speed (km/h)

        // 3. BMS / TRACTION BATTERY BANK A (ECU 01)
        // Query 222028 last on ECU 01 and first on ECU 16 so all 192 cell voltages are sampled back-to-back
        "ATSHDA01F1",
        "ATFCSH18DA01F1",
        "ATCRA18DAF101",
        "22202C", // Bank A: 6 battery module temperatures & battery coolant temperature (°C)
        "22202A", // Pack Voltage (0.05 V), Current (0.02 A), Motor RPM & Torque, Power Limits, Cabin Temp, BMS 12V Voltage
        "222028", // Bank A: 96 individual cell voltages (0.0002 V/bit)

        // 4. BMS / TRACTION BATTERY BANK B (ECU 16)
        "ATSHDA16F1",
        "ATFCSH18DA16F1",
        "ATCRA18DAF116",
        "222028", // Bank B: 96 individual cell voltages (cells 97..192, 0.0002 V/bit)
        "22202C", // Bank B: 6 battery module temperatures (modules 7..12, °C)
        "22202A", // Bank B: Cell SoC min/max & half-pack capacity (Ah)

        // 5. MCU / MOTOR & INVERTER (ECU 02)
        "ATSHDA02F1",
        "ATFCSH18DA02F1",
        "ATCRA18DAF102",
        "222114", // Electric motor temperature (°C)
        "222116", // Electric motor RPM, real drive gear (P/D/R/N), & Inverter IGBT temperatures (°C)

        // 6. BCM / 12V IBS SENSOR (ECU 07)
        "ATSHDA07F1",
        "ATFCSH18DA07F1",
        "ATCRA18DAF107",
        "222681", // 12V IBS state of charge (%), current (A), voltage (V)

        // 7. 12V AUXILIARY BATTERY FALLBACK
        "ATRV"    // Adapter pin 12V system voltage fallback
    )

    val ECU_60_HEADER_COMMANDS = listOf(
        "ATSHDA60F1",
        "ATFCSH18DA60F1",
        "ATCRA18DAF160"
    )

    val ECU_15_HEADER_COMMANDS = listOf(
        "ATSHDA15F1",
        "ATFCSH18DA15F1",
        "ATCRA18DAF115"
    )

    val ECU_01_HEADER_COMMANDS = listOf(
        "ATSHDA01F1",
        "ATFCSH18DA01F1",
        "ATCRA18DAF101"
    )

    val ECU_16_HEADER_COMMANDS = listOf(
        "ATSHDA16F1",
        "ATFCSH18DA16F1",
        "ATCRA18DAF116"
    )

    val ECU_02_HEADER_COMMANDS = listOf(
        "ATSHDA02F1",
        "ATFCSH18DA02F1",
        "ATCRA18DAF102"
    )

    val ECU_07_HEADER_COMMANDS = listOf(
        "ATSHDA07F1",
        "ATFCSH18DA07F1",
        "ATCRA18DAF107"
    )

    data class DtcEcuTarget(
        val ecuHex: String,
        @param:StringRes val nameRes: Int
    ) {
        val headerCommands: List<String>
            get() = listOf(
                "ATSHDA${ecuHex}F1",
                "ATFCSH18DA${ecuHex}F1",
                "ATCRA18DAF1${ecuHex}"
            )
    }

    /**
     * All 10 verified Honda e ECUs supporting UDS ReadDTCInformation (0x19 0x02 0x0F).
     */
    val DTC_SCAN_ECUS = listOf(
        DtcEcuTarget("60", R.string.ecu_name_cluster),
        DtcEcuTarget("01", R.string.ecu_name_bms_a),
        DtcEcuTarget("16", R.string.ecu_name_bms_b),
        DtcEcuTarget("15", R.string.ecu_name_obc),
        DtcEcuTarget("02", R.string.ecu_name_mcu),
        DtcEcuTarget("07", R.string.ecu_name_bcm),
        DtcEcuTarget("28", R.string.ecu_name_vsa),
        DtcEcuTarget("2A", R.string.ecu_name_ebb),
        DtcEcuTarget("30", R.string.ecu_name_eps),
        DtcEcuTarget("53", R.string.ecu_name_ecu53)
    )

    data class DiscoveryEcuProbe(
        val ecuHex: String,
        val name: String,
        val commands: List<String>,
        val skipRestIfNoAnswer: Boolean = false
    ) {
        val headerCommands: List<String>
            get() = listOf(
                "ATSHDA${ecuHex}F1",
                "ATFCSH18DA${ecuHex}F1",
                "ATCRA18DAF1${ecuHex}"
            )
    }

    /**
     * Strictly read-only UDS probes (0x22 ReadDataByIdentifier & 0x19 ReadDTCInformation)
     * used for one-shot diagnostic capability discovery into the CAN log file.
     */
    val DISCOVERY_ECU_PROBES = listOf(
        DiscoveryEcuProbe(
            ecuHex = "60",
            name = "Cluster/Meter",
            commands = listOf(
                "227060", "227061", "227068", "22702B",
                "227010", "227012", "227020", "227021",
                "227029", "227090", "2270A0", "2270A1",
                "2270A4", "2270A8", "2270A9",
                "2270C0", "2270C1", "2270C2", "2270C3",
                "22F187", "1902FF"
            )
        ),
        DiscoveryEcuProbe(
            ecuHex = "01",
            name = "BMS/HV Battery",
            commands = listOf(
                "222010", "222012", "222018",
                "222020", "222022", "222023", "222024", "222025",
                "222026", "222027", "22202B", "22202D", "22202E", "22202F",
                "22F187", "1902FF"
            )
        ),
        DiscoveryEcuProbe(
            ecuHex = "15",
            name = "OBC/Gateway",
            commands = listOf(
                "222020", "222022", "222023", "222024", "222025",
                "222026", "222027", "222028", "22202A", "22202B", "22202C",
                "22F187", "1902FF"
            )
        ),
        DiscoveryEcuProbe(
            ecuHex = "02",
            name = "MCU/Motor+Inverter",
            commands = listOf(
                "222110", "222111", "222112", "222113",
                "222115", "222117", "222118",
                "22F187", "1902FF"
            )
        ),
        DiscoveryEcuProbe(
            ecuHex = "07",
            name = "BCM/12V IBS",
            commands = listOf(
                "222680", "222682", "222683", "222684", "222685",
                "222001", "222002", "222600", "223000", "223001", "224000", "226000",
                "22F187", "1902FF"
            )
        ),
        DiscoveryEcuProbe(
            ecuHex = "28",
            name = "VSA/ABS/Brake",
            commands = listOf(
                "1902FF", "22F187",
                "224A7A", "224A7C", "224C2D", "224C2F", "224C30",
                "224000", "224001", "224002", "224003", "224004", "224005",
                "224006", "224007", "224008",
                "224030", "224031", "224032", "224033", "224034",
                "224035", "224036", "224037", "224038", "224039",
                "224070", "224071", "224072", "224073",
                "22E600", "22E602"
            ),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "2A",
            name = "EBB/BrakeBooster",
            commands = listOf("1902FF", "22F187", "224201"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "30",
            name = "EPS/Steering",
            commands = listOf("1902FF", "22F187", "223004", "223008", "222001"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "53",
            name = "HondaECU-53",
            commands = listOf("1902FF", "22F187", "220006", "228000", "228001", "228003", "228005", "228010"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "10",
            name = "VCU/Powertrain",
            commands = listOf("1902FF", "22F187", "222001", "222010", "222020"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "11",
            name = "Shifter/Drivetrain",
            commands = listOf("1902FF", "22F187", "222001"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "16",
            name = "EV-Module-16",
            commands = listOf("1902FF", "22F187", "222028", "22202A", "22202C"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "17",
            name = "EV-Module-17",
            commands = listOf("1902FF", "22F187", "222414", "222429"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "20",
            name = "SRS/Airbag",
            commands = listOf("1902FF", "22F187"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "26",
            name = "TPMS/ABS-26",
            commands = listOf("1902FF", "22F187", "226001", "226010"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "40",
            name = "Body/EV-40",
            commands = listOf("1902FF", "22F187", "2240E5", "2240E6", "224149", "22434F"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "48",
            name = "HVAC/Climate-48",
            commands = listOf("1902FF", "22F187", "222001", "222010", "223000"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "50",
            name = "ADAS/HondaSensing",
            commands = listOf("1902FF", "22F187"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "58",
            name = "HVAC/Climate-58",
            commands = listOf("1902FF", "22F187", "222001", "222010"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "70",
            name = "Cameras/Mirrors",
            commands = listOf("1902FF", "22F187"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "80",
            name = "Infotainment/Audio",
            commands = listOf("1902FF", "22F187"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "90",
            name = "TCU/Telematics",
            commands = listOf("1902FF", "22F187"),
            skipRestIfNoAnswer = true
        ),
        DiscoveryEcuProbe(
            ecuHex = "CB",
            name = "EV-Module-CB",
            commands = listOf("1902FF", "22F187", "2227C6", "222AF5", "222B43"),
            skipRestIfNoAnswer = true
        )
    )

    val TOTAL_DISCOVERY_COMMANDS: Int = DISCOVERY_ECU_PROBES.sumOf { it.commands.size }
}
