package com.example.modbuscameraapp.data.camera

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.serialization.Serializable

/**
 * Camera connection configuration
 */
@Serializable
data class CameraConfig(
    val name: String = "Camera",
    val rtspUrl: String = "",
    val username: String = "",
    val password: String = "",
    val useAuthentication: Boolean = false,
    val transport: TransportType = TransportType.TCP,
    val bufferSizeMs: Int = 2000,
    val lowLatency: Boolean = true
) {
    /**
     * Build full RTSP URL with credentials if needed
     */
    fun buildRtspUrl(): String {
        if (rtspUrl.isBlank()) return ""
        if (!useAuthentication || username.isBlank()) return rtspUrl

        // Insert credentials into URL: rtsp://user:pass@host:port/path
        return rtspUrl.replace("rtsp://", "rtsp://$username:$password@")
    }
}

enum class TransportType {
    TCP,
    UDP,
    UDP_MULTICAST,
    HTTP
}

/**
 * Camera state
 */
sealed interface CameraState {
    data class Idle(val config: CameraConfig) : CameraState
    data class Connecting(val config: CameraConfig) : CameraState
    data class Playing(val config: CameraConfig) : CameraState
    data class Paused(val config: CameraConfig) : CameraState
    data class Error(val config: CameraConfig, val message: String) : CameraState
    data class Buffering(val config: CameraConfig, val progress: Float) : CameraState
}

/**
 * Camera capabilities (from ONVIF or manual config)
 */
@Serializable
data class CameraCapabilities(
    val hasPTZ: Boolean = false,
    val hasZoom: Boolean = false,
    val hasFocus: Boolean = false,
    val hasPresets: Boolean = false,
    val presetNames: List<String> = emptyList(),
    val supportedResolutions: List<Resolution> = emptyList(),
    val supportedCodecs: List<String> = listOf("H.264", "H.265"),
    val maxFps: Int = 30
)

@Serializable
data class Resolution(
    val width: Int,
    val height: Int,
    val fps: Int = 30
)

/**
 * PTZ Control commands
 */
data class PtzCommand(
    val pan: Float = 0f,      // -1.0 to 1.0 (left to right)
    val tilt: Float = 0f,     // -1.0 to 1.0 (down to up)
    val zoom: Float = 0f,     // -1.0 to 1.0 (wide to tele)
    val speed: Float = 1.0f   // 0.0 to 1.0
) {
    companion object {
        val STOP = PtzCommand(0f, 0f, 0f, 0f)
        val UP = PtzCommand(0f, 1f, 0f, 1f)
        val DOWN = PtzCommand(0f, -1f, 0f, 1f)
        val LEFT = PtzCommand(-1f, 0f, 0f, 1f)
        val RIGHT = PtzCommand(1f, 0f, 0f, 1f)
        val ZOOM_IN = PtzCommand(0f, 0f, 1f, 1f)
        val ZOOM_OUT = PtzCommand(0f, 0f, -1f, 1f)
    }
}

/**
 * Camera preset position
 */
@Serializable
data class CameraPreset(
    val id: String,
    val name: String,
    val pan: Float,
    val tilt: Float,
    val zoom: Float
)

/**
 * Recording configuration
 */
@Serializable
data class RecordingConfig(
    val enabled: Boolean = false,
    val path: String = "",
    val maxDurationMinutes: Int = 60,
    val maxFileSizeMB: Int = 500,
    val recordOnMotion: Boolean = false,
    val preBufferSeconds: Int = 5,
    val postBufferSeconds: Int = 10
)