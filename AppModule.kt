package com.example.modbuscameraapp.di

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.rxjava3.RxPreferenceDataStoreBuilder
import com.example.modbuscameraapp.data.modbus.ModbusConfig
import com.example.modbuscameraapp.data.modbus.ModbusRepository
import com.example.modbuscameraapp.data.modbus.ModbusTcpClient
import com.example.modbuscameraapp.data.camera.CameraRepository
import com.example.modbuscameraapp.data.camera.CameraSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideCoroutineScope(): CoroutineScope {
        return CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }

    @Provides
    @Singleton
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): androidx.datastore.preferences.core.PreferencesDataStore {
        return RxPreferenceDataStoreBuilder(context, "modbus_camera_prefs").build()
    }

    @Provides
    @Singleton
    fun provideModbusConfig(): ModbusConfig {
        return ModbusConfig() // Default, will be loaded from DataStore in repository
    }

    @Provides
    @Singleton
    fun provideModbusClient(
        config: ModbusConfig,
        dispatcher: CoroutineDispatcher
    ): ModbusTcpClient {
        return ModbusTcpClient(config, dispatcher)
    }

    @Provides
    @Singleton
    fun provideModbusRepository(
        client: ModbusTcpClient,
        dataStore: androidx.datastore.preferences.core.PreferencesDataStore,
        dispatcher: CoroutineDispatcher,
        scope: CoroutineScope
    ): ModbusRepository {
        return ModbusRepository(client, dataStore, dispatcher, scope)
    }

    @Provides
    @Singleton
    fun provideCameraRepository(): CameraRepository {
        return CameraRepository()
    }
}