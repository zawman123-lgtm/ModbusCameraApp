package com.example.modbuscameraapp.data.camera

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.rxjava3.RxPreferenceDataStoreBuilder
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Repository for managing multiple camera sources
 */
class CameraRepository(
    private val context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) : LifecycleObserver {

    private val dataStore = RxPreferenceDataStoreBuilder(context, "camera_prefs").build()
    private val KEY_CAMERAS = stringPreferencesKey("cameras_json")
    private val KEY_ACTIVE_CAMERA = stringPreferencesKey("active_camera_id")

    // State flows
    private val _cameras = MutableStateFlow<List<CameraConfig>>(emptyList())
    val cameras: StateFlow<List<CameraConfig>> = _cameras

    private val _activeCameraId = MutableStateFlow<String?>(null)
    val activeCameraId: StateFlow<String?> = _activeCameraId

    private val _activeCameraState = MutableStateFlow<CameraState?>(null)
    val activeCameraState: StateFlow<CameraState?> = _activeCameraState

    private val cameraSources = mutableMapOf<String, CameraSource>()

    init {
        loadCameras()
    }

    /**
     * Add a new camera configuration
     */
    suspend fun addCamera(config: CameraConfig): CameraConfig {
        val newConfig = config.copy(name = generateUniqueName(config.name))
        val updated = _cameras.value + newConfig
        _cameras.value = updated
        saveCameras(updated)
        return newConfig
    }

    /**
     * Update existing camera
     */
    suspend fun updateCamera(config: CameraConfig) {
        val updated = _cameras.value.map { if (it.name == config.name) config else it }
        _cameras.value = updated
        saveCameras(updated)
    }

    /**
     * Remove a camera
     */
    suspend fun removeCamera(name: String) {
        val updated = _cameras.value.filter { it.name != name }
        _cameras.value = updated
        saveCameras(updated)

        // Clean up source if exists
        cameraSources[name]?.stop()
        cameraSources.remove(name)

        if (_activeCameraId.value == name) {
            _activeCameraId.value = updated.firstOrNull()?.name
        }
    }

    /**
     * Set active camera
     */
    fun setActiveCamera(name: String?, lifecycle: LifecycleOwner? = null) {
        _activeCameraId.value = name

        // Stop previous active camera
        cameraSources.values.forEach { source ->
            if (source.getPlayer()?.playWhenReady == true) {
                source.pause()
            }
        }

        name?.let { cameraName ->
            val config = _cameras.value.find { it.name == cameraName }
            config?.let {
                // Create or get source
                val source = cameraSources.getOrPut(cameraName) {
                    CameraSource(context, dispatcher).apply {
                        onStateChange = { state ->
                            if (state.config.name == cameraName) {
                                _activeCameraState.value = state
                            }
                        }
                        onError = { error ->
                            if (_activeCameraState.value is CameraState.Error) {
                                // Error already handled
                            }
                        }
                    }
                }

                // Initialize and attach lifecycle if provided
                lifecycle?.lifecycle?.addObserver(source)
                source.initialize(it)
                dataStore.edit { it[KEY_ACTIVE_CAMERA] = cameraName }.await()
            }
        }
    }

    /**
     * Get active camera source for PlayerView
     */
    fun getActiveCameraSource(): CameraSource? {
        _activeCameraId.value?.let { cameraSources[it] }
    }

    /**
     * Control active camera PTZ
     */
    suspend fun ptzControl(command: PtzCommand) {
        // This would send ONVIF PTZ commands
        // For now, placeholder - requires ONVIF client implementation
    }

    /**
     * Go to preset
     */
    suspend fun gotoPreset(preset: CameraPreset) {
        // Send ONVIF preset command
    }

    /**
     * Start recording
     */
    suspend fun startRecording(config: RecordingConfig) {
        // Implement recording using MediaRecorder or ExoPlayer's MediaController
    }

    /**
     * Stop recording
     */
    suspend fun stopRecording() {
        // Stop recording
    }

    /**
     * Test camera connection
     */
    suspend fun testConnection(config: CameraConfig): Boolean {
        val source = CameraSource(context, dispatcher)
        val state = source.initialize(config)
        val success = state is CameraState.Connecting || state is CameraState.Playing
        source.stop()
        return success
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    fun onDestroy() {
        cameraSources.values.forEach { it.stop() }
        cameraSources.clear()
    }

    // Private methods

    private suspend fun loadCameras() {
        val json = Json { ignoreUnknownKeys = true }
        val camerasJson = dataStore.data.map { it[KEY_CAMERAS] ?: "" }.first()
        if (camerasJson.isNotBlank()) {
            try {
                val list = json.decodeFromString<List<CameraConfig>>(camerasJson)
                _cameras.value = list

                // Restore active camera
                val activeId = dataStore.data.map { it[KEY_ACTIVE_CAMERA] ?: "" }.first()
                if (activeId.isNotBlank()) {
                    _activeCameraId.value = activeId
                }
            } catch (e: Exception) {
                // Use empty list
            }
        }
    }

    private suspend fun saveCameras(cameras: List<CameraConfig>) {
        val json = Json { ignoreUnknownKeys = true }
        dataStore.edit { it[KEY_CAMERAS] = json.encodeToString(cameras) }.await()
    }

    private fun generateUniqueName(baseName: String): String {
        val existingNames = _cameras.value.map { it.name }.toSet()
        var name = baseName
        var counter = 1
        while (name in existingNames) {
            name = "$baseName $counter"
            counter++
        }
        return name
    }
}