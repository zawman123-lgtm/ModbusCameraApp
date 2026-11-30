package com.example.modbuscameraapp.data.modbus

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.rxjava3.RxPreferenceDataStoreBuilder
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.map
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/**
 * Repository for Modbus operations - manages connection, polling, and data flow
 */
class ModbusRepository(
    private val client: ModbusTcpClient,
    private val dataStore: androidx.datastore.preferences.core.PreferencesDataStore,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) {

    // DataStore keys
    private val KEY_CONFIG = stringPreferencesKey("modbus_config")
    private val KEY_AUTO_CONNECT = booleanPreferencesKey("modbus_auto_connect")
    private val KEY_POLL_INTERVAL = intPreferencesKey("modbus_poll_interval_ms")

    // Default polling interval (1 second)
    private val DEFAULT_POLL_INTERVAL = 1000L

    // State flows
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState

    private val _points = MutableStateFlow<List<ModbusPoint>>(defaultPoints())
    val points: StateFlow<List<ModbusPoint>> = _points

    private val _values = MutableStateFlow<Map<Int, ModbusValue>>(emptyMap())
    val values: StateFlow<Map<Int, ModbusValue>> = _values

    private val _pollingJob = MutableStateFlow<kotlinx.coroutines.Job?>(null)

    // Config
    private val _config = MutableStateFlow<ModbusConfig>(ModbusConfig())
    val config: StateFlow<ModbusConfig> = _config

    init {
        loadConfig()
        loadPoints()
    }

    /**
     * Connect to Modbus device
     */
    suspend fun connect(config: ModbusConfig? = null): ModbusResult<Unit> {
        config?.let { updateConfig(it) }
        _connectionState.value = ConnectionState.Connecting
        val result = client.connect()
        _connectionState.value = if (result is ModbusResult.Success) {
            ConnectionState.Connected
        } else {
            ConnectionState.Error(result.error)
        }
        if (result is ModbusResult.Success) {
            startPolling()
        }
        return result
    }

    /**
     * Disconnect from Modbus device
     */
    suspend fun disconnect() {
        stopPolling()
        client.disconnect()
        _connectionState.value = ConnectionState.Disconnected
    }

    /**
     * Update Modbus configuration
     */
    suspend fun updateConfig(newConfig: ModbusConfig) {
        _config.value = newConfig
        saveConfig(newConfig)
        // Reconnect with new config if currently connected
        if (_connectionState.value == ConnectionState.Connected) {
            disconnect()
            connect(newConfig)
        }
    }

    /**
     * Update polling interval
     */
    suspend fun updatePollInterval(intervalMs: Long) {
        dataStore.edit { it[KEY_POLL_INTERVAL] = intervalMs.coerceIn(100, 60000).toInt() }.await()
        if (_pollingJob.value != null) {
            restartPolling()
        }
    }

    /**
     * Set auto-connect preference
     */
    suspend fun setAutoConnect(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_CONNECT] = enabled }.await()
        if (enabled && _connectionState.value == ConnectionState.Disconnected) {
            connect()
        }
    }

    /**
     * Update points configuration
     */
    suspend fun updatePoints(newPoints: List<ModbusPoint>) {
        _points.value = newPoints
        savePoints(newPoints)
    }

    /**
     * Write a single coil
     */
    suspend fun writeCoil(address: Int, value: Boolean): ModbusWriteResult {
        val result = client.writeSingleCoil(address, value)
        return when (result) {
            is ModbusResult.Success -> ModbusWriteResult(address, true)
            is ModbusResult.Failure -> ModbusWriteResult(address, false, result.error)
        }
    }

    /**
     * Write a single register
     */
    suspend fun writeRegister(address: Int, value: Int): ModbusWriteResult {
        val result = client.writeSingleRegister(address, value)
        return when (result) {
            is ModbusResult.Success -> ModbusWriteResult(address, true)
            is ModbusResult.Failure -> ModbusWriteResult(address, false, result.error)
        }
    }

    /**
     * Write multiple coils
     */
    suspend fun writeCoils(startAddress: Int, values: BooleanArray): ModbusWriteResult {
        val result = client.writeMultipleCoils(startAddress, values)
        return when (result) {
            is ModbusResult.Success -> ModbusWriteResult(startAddress, true)
            is ModbusResult.Failure -> ModbusWriteResult(startAddress, false, result.error)
        }
    }

    /**
     * Write multiple registers
     */
    suspend fun writeRegisters(startAddress: Int, values: IntArray): ModbusWriteResult {
        val result = client.writeMultipleRegisters(startAddress, values)
        return when (result) {
            is ModbusResult.Success -> ModbusWriteResult(startAddress, true)
            is ModbusResult.Failure -> ModbusWriteResult(startAddress, false, result.error)
        }
    }

    /**
     * Force a single read of all points
     */
    suspend fun refreshValues(): ModbusReadResult {
        val result = client.readPoints(_points.value)
        if (result is ModbusResult.Success) {
            // Update values map
            val newValues = result.values.associateBy({ it.point.address }, { it })
            _values.value = newValues
        }
        return result
    }

    // Private methods

    private fun startPolling() {
        stopPolling()
        val job = scope.launch {
            while (isActive) {
                if (_connectionState.value == ConnectionState.Connected) {
                    val result = client.readPoints(_points.value)
                    if (result is ModbusResult.Success) {
                        val newValues = result.values.associateBy({ it.point.address }, { it })
                        _values.value = newValues
                    } else {
                        // Connection lost?
                        _connectionState.value = ConnectionState.Error(result.errorMessage ?: "Read failed")
                        break
                    }
                }
                delay(getPollInterval())
            }
        }
        _pollingJob.value = job
    }

    private fun stopPolling() {
        _pollingJob.value?.cancel()
        _pollingJob.value = null
    }

    private fun restartPolling() {
        if (_connectionState.value == ConnectionState.Connected) {
            startPolling()
        }
    }

    private suspend fun getPollInterval(): Long {
        return dataStore.data
            .map { it[KEY_POLL_INTERVAL] ?: DEFAULT_POLL_INTERVAL }
            .first()
    }

    private suspend fun loadConfig() {
        val json = Json { ignoreUnknownKeys = true }
        val configString = dataStore.data.map { it[KEY_CONFIG] ?: "" }.first()
        if (configString.isNotBlank()) {
            try {
                _config.value = json.decodeFromString<ModbusConfig>(configString)
            } catch (e: Exception) {
                // Use default
            }
        }
        val autoConnect = dataStore.data.map { it[KEY_AUTO_CONNECT] ?: false }.first()
        if (autoConnect) {
            scope.launch { connect() }
        }
    }

    private suspend fun saveConfig(config: ModbusConfig) {
        val json = Json { ignoreUnknownKeys = true }
        dataStore.edit { it[KEY_CONFIG] = json.encodeToString(config) }.await()
    }

    private fun loadPoints() {
        // For now use defaults - could load from DataStore too
        _points.value = defaultPoints()
    }

    private suspend fun savePoints(points: List<ModbusPoint>) {
        // Could save to DataStore if needed
    }

    /**
     * Default demo points for testing
     */
    private fun defaultPoints(): List<ModbusPoint> = listOf(
        // Holding Registers (read/write)
        ModbusPoint(0, "Temperature", RegisterType.HOLDING_REGISTER, "°C", 0.1f, 0f, false, "Room temperature sensor"),
        ModbusPoint(1, "Humidity", RegisterType.HOLDING_REGISTER, "%", 0.1f, 0f, false, "Room humidity sensor"),
        ModbusPoint(2, "Pressure", RegisterType.HOLDING_REGISTER, "kPa", 1f, 0f, false, "Pressure sensor"),
        ModbusPoint(3, "Setpoint Temp", RegisterType.HOLDING_REGISTER, "°C", 0.1f, 0f, false, "Temperature setpoint"),
        ModbusPoint(4, "Fan Speed", RegisterType.HOLDING_REGISTER, "%", 1f, 0f, false, "Fan speed control"),

        // Input Registers (read only)
        ModbusPoint(100, "Voltage", RegisterType.INPUT_REGISTER, "V", 0.01f, 0f, true, "Input voltage"),
        ModbusPoint(101, "Current", RegisterType.INPUT_REGISTER, "A", 0.001f, 0f, true, "Input current"),
        ModbusPoint(102, "Power", RegisterType.INPUT_REGISTER, "W", 0.1f, 0f, true, "Power consumption"),

        // Coils (read/write)
        ModbusPoint(0, "Relay 1", RegisterType.COIL, "", 1f, 0f, false, "Main relay"),
        ModbusPoint(1, "Relay 2", RegisterType.COIL, "", 1f, 0f, false, "Secondary relay"),
        ModbusPoint(2, "Fan Enable", RegisterType.COIL, "", 1f, 0f, false, "Fan on/off"),
        ModbusPoint(3, "Heater Enable", RegisterType.COIL, "", 1f, 0f, false, "Heater on/off"),
        ModbusPoint(4, "Alarm Enable", RegisterType.COIL, "", 1f, 0f, false, "Alarm system"),

        // Discrete Inputs (read only)
        ModbusPoint(200, "Door Sensor", RegisterType.DISCRETE_INPUT, "", 1f, 0f, true, "Door open/closed"),
        ModbusPoint(201, "Motion Sensor", RegisterType.DISCRETE_INPUT, "", 1f, 0f, true, "Motion detected"),
        ModbusPoint(202, "Water Leak", RegisterType.DISCRETE_INPUT, "", 1f, 0f, true, "Water leak detected"),
        ModbusPoint(203, "Smoke Detector", RegisterType.DISCRETE_INPUT, "", 1f, 0f, true, "Smoke alarm"),
    )
}

/**
 * Connection state
 */
sealed interface ConnectionState {
    object Disconnected : ConnectionState
    object Connecting : ConnectionState
    object Connected : ConnectionState
    data class Error(val message: String) : ConnectionState
}