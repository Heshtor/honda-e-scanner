package cz.helicode.hondaescanner.di

import android.app.Application
import cz.helicode.hondaescanner.data.bluetooth.BluetoothSerialClient
import cz.helicode.hondaescanner.data.demo.DemoSimulator
import cz.helicode.hondaescanner.data.repository.SettingsRepository
import cz.helicode.hondaescanner.data.repository.VehicleSessionRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideSettingsRepository(application: Application): SettingsRepository =
        SettingsRepository(application)

    @Provides
    @Singleton
    fun provideBluetoothSerialClient(application: Application): BluetoothSerialClient =
        BluetoothSerialClient(application)

    @Provides
    @Singleton
    fun provideDemoSimulator(): DemoSimulator =
        DemoSimulator()

    @Provides
    @Singleton
    fun provideVehicleSessionRepository(
        application: Application,
        bluetoothClient: BluetoothSerialClient,
        settingsRepository: SettingsRepository,
        demoSimulator: DemoSimulator
    ): VehicleSessionRepository = VehicleSessionRepository(
        app = application,
        bluetoothClient = bluetoothClient,
        settingsRepository = settingsRepository,
        demoSimulator = demoSimulator
    )
}
