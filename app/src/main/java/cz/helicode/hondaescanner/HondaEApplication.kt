package cz.helicode.hondaescanner

import android.app.Application
import android.os.Process
import android.os.SystemClock
import cz.helicode.hondaescanner.data.bluetooth.BluetoothSerialClient
import cz.helicode.hondaescanner.data.prefs.SettingsRepository

class HondaEApplication : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var bluetoothClient: BluetoothSerialClient
        private set

    private var coldStartConsumed = false

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        settingsRepository.applySystemNightMode()
        bluetoothClient = BluetoothSerialClient(this)
    }

    /**
     * Returns the elapsed-realtime timestamp of when the current launch began:
     * the process start time on a true cold start, or the current time on warm/pre-warmed starts.
     */
    fun consumeLaunchStartElapsedRealtime(): Long {
        val now = SystemClock.elapsedRealtime()
        if (!coldStartConsumed) {
            coldStartConsumed = true
            val processStart = Process.getStartElapsedRealtime()
            if (now - processStart in 0L..3_000L) {
                return processStart
            }
        }
        return now
    }
}
