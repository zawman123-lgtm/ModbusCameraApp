package com.example.modbuscameraapp.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.modbuscameraapp.data.modbus.ModbusConfig
import com.example.modbuscameraapp.data.modbus.ModbusRepository
import com.example.modbuscameraapp.data.modbus.ModbusValue
import com.example.modbuscameraapp.data.camera.CameraConfig
import com.example.modbuscameraapp.data.camera.CameraRepository
import com.example.modbuscameraapp.data.camera.CameraState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val modbusRepository: ModbusRepository,
    private val cameraRepository: CameraRepository
) : ViewModel() {

    // Modbus state
    val modbusConfig = modbusRepository.config
    val connectionState = modbusRepository.connectionState
    val modbusPoints = modbusRepository.points
    val modbusValues = modbusRepository.values

    // Camera state
    val cameras = cameraRepository.cameras
    val activeCameraId = cameraRepository.activeCameraId
    val activeCameraState = cameraRepository.activeCameraState

    // Combined UI state
    val uiState: StateFlow<MainUiState> = combine(
        connectionState,
        modbusValues,
        activeCameraState,
        cameras,
        activeCameraId
    ) { connState, values, camState, camList, activeCamId ->
        MainUiState(
            connectionState = connState,
            modbusValues = values,
            cameraState = camState,
            cameras = camList,
            activeCameraId = activeCamId
        )
    }.distinctUntilChanged()

    /**
     * Connect to Modbus device
     */
    fun connectModbus(config: ModbusConfig) {
        viewModelScope.launch {
            modbusRepository.connect(config)
        }
    }

    /**
     * Disconnect from Modbus device
     */
    fun disconnectModbus() {
        viewModelScope.launch {
            modbusRepository.disconnect()
        }
    }

    /**
     * Write coil value
     */
    fun writeCoil(address: Int, value: Boolean) {
        viewModelScope.launch {
            modbusRepository.writeCoil(address, value)
        }
    }

    /**
     * Write register value
     */
    fun writeRegister(address: Int, value: Int) {
        viewModelScope.launch {
            modbusRepository.writeRegister(address, value)
        }
    }

    /**
     * Refresh modbus values manually
     */
    fun refreshModbus() {
        viewModelScope.launch {
            modbusRepository.refreshValues()
        }
    }

    /**
     * Set active camera
     */
    fun setActiveCamera(name: String?) {
        cameraRepository.setActiveCamera(name)
    }

    /**
     * Add new camera
     */
    fun addCamera(config: CameraConfig) {
        viewModelScope.launch {
            cameraRepository.addCamera(config)
        }
    }

    /**
     * Update camera
     */
    fun updateCamera(config: CameraConfig) {
        viewModelScope.launch {
            cameraRepository.updateCamera(config)
        }
    }

    /**
     * Remove camera
     */
    fun removeCamera(name: String) {
        viewModelScope.launch {
            cameraRepository.removeCamera(name)
        }
    }

    /**
     * Test camera connection
     */
    fun testCamera(config: CameraConfig, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = cameraRepository.testConnection(config)
            onResult(success)
        }
    }
}

/**
 * Combined UI state for main screen
 */
data class MainUiState(
    val connectionState: com.example.modbuscameraapp.data.modbus.ConnectionState,
    val modbusValues: Map<Int, ModbusValue>,
    val cameraState: CameraState?,
    val cameras: List<CameraConfig>,
    val activeCameraId: String?
)