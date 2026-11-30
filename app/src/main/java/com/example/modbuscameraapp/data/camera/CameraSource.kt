package com.example.modbuscameraapp.data.camera

import android.content.Context
import android.net.Uri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.rtsp.RtspDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.MediaSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Camera source using ExoPlayer for RTSP streaming
 * Handles connection, playback, and lifecycle
 */
class CameraSource(
    private val context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) : LifecycleObserver {

    private var player: ExoPlayer? = null
    private var currentConfig: CameraConfig? = null

    // Callbacks
    var onStateChange: ((CameraState) -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    var onBufferingUpdate: ((Float) -> Unit)? = null

    /**
     * Initialize player with camera config
     */
    suspend fun initialize(config: CameraConfig): CameraState {
        return withContext(dispatcher) {
            currentConfig = config
            releasePlayer()
            createPlayer(config)
            val state = CameraState.Connecting(config)
            onStateChange?.invoke(state)
            state
        }
    }

    /**
     * Start playback
     */
    fun play() {
        player?.playWhenReady = true
        currentConfig?.let { config ->
            onStateChange?.invoke(CameraState.Playing(config))
        }
    }

    /**
     * Pause playback
     */
    fun pause() {
        player?.playWhenReady = false
        currentConfig?.let { config ->
            onStateChange?.invoke(CameraState.Paused(config))
        }
    }

    /**
     * Stop and release player
     */
    fun stop() {
        releasePlayer()
        currentConfig?.let { config ->
            onStateChange?.invoke(CameraState.Idle(config))
        }
    }

    /**
     * Get ExoPlayer instance for UI (PlayerView)
     */
    fun getPlayer(): ExoPlayer? = player

    /**
     * Check if currently playing
     */
    fun isPlaying(): Boolean = player?.playWhenReady == true && player?.playbackState == Player.STATE_READY

    /**
     * Get current playback position
     */
    fun getCurrentPosition(): Long = player?.currentPosition ?: 0

    /**
     * Get duration (for live streams, returns -1)
     */
    fun getDuration(): Long = player?.duration ?: -1

    /**
     * Set volume (0.0 to 1.0)
     */
    fun setVolume(volume: Float) {
        player?.volume = volume.coerceIn(0f, 1f)
    }

    /**
     * Set playback speed (for recorded streams)
     */
    fun setPlaybackSpeed(speed: Float) {
        player?.playbackParameters = player?.playbackParameters?.withSpeed(speed.coerceIn(0.1f, 4f))
    }

    /**
     * Take snapshot (requires player to be playing)
     */
    suspend fun takeSnapshot(): ByteArray? = withContext(dispatcher) {
        // This would require a custom implementation using MediaMetadataRetriever
        // or a frame extraction from the video surface
        // For now, return null - can be implemented later
        null
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    fun onDestroy() {
        releasePlayer()
    }

    // Private methods

    private fun createPlayer(config: CameraConfig) {
        val trackSelector = DefaultTrackSelector(context)
        trackSelector.setParameters(
            trackSelector.buildUponParameters()
                .setAllowMultipleAudioTracks(false)
                .setAllowMultipleVideoTracks(false)
                .setRenderAudioWhenPlayingOnly(true)
        )

        player = ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .build()

        // Add listener for state changes
        player?.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(@Player.State playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        currentConfig?.let { config ->
                            onStateChange?.invoke(CameraState.Buffering(config, player?.bufferedPercentage?.toFloat() ?: 0f))
                        }
                    }
                    Player.STATE_READY -> {
                        if (player?.playWhenReady == true) {
                            currentConfig?.let { config ->
                                onStateChange?.invoke(CameraState.Playing(config))
                            }
                        }
                    }
                    Player.STATE_ENDED -> {
                        currentConfig?.let { config ->
                            onStateChange?.invoke(CameraState.Idle(config))
                        }
                    }
                    Player.STATE_IDLE -> {
                        // Ignore
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                onError?.invoke("Playback error: ${error.message}")
                currentConfig?.let { config ->
                    onStateChange?.invoke(CameraState.Error(config, error.message ?: "Unknown error"))
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                // State handled in onPlaybackStateChanged
            }
        })

        // Prepare media source
        val mediaSource = createMediaSource(config)
        player?.setMediaSource(mediaSource)
        player?.prepare()
        player?.playWhenReady = true
    }

    private fun createMediaSource(config: CameraConfig): MediaSource {
        val rtspUrl = config.buildRtspUrl()

        val dataSourceFactory: DataSource.Factory = if (config.lowLatency) {
            // Low latency RTSP data source
            RtspDataSource.Factory()
                .setSocketTimeoutMs(config.bufferSizeMs)
                .setConnectionTimeoutMs(5000)
                .setRtspTransport(when (config.transport) {
                    TransportType.TCP -> RtspDataSource.RTSP_TRANSPORT_TCP
                    TransportType.UDP -> RtspDataSource.RTSP_TRANSPORT_UDP
                    TransportType.UDP_MULTICAST -> RtspDataSource.RTSP_TRANSPORT_UDP_MULTICAST
                    TransportType.HTTP -> RtspDataSource.RTSP_TRANSPORT_HTTP
                })
        } else {
            DefaultDataSource.Factory(context)
        }

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        val mediaItem = MediaItem.fromUri(rtspUrl)

        // Configure for live stream
        mediaItem.mediaId = config.name
        mediaItem.playbackProperties = mediaItem.playbackProperties?.copy(
            isLiveStream = true
        )

        return mediaSourceFactory.createMediaSource(mediaItem)
    }

    private fun releasePlayer() {
        player?.release()
        player = null
    }
}

/**
 * Helper to create common RTSP URLs for popular camera brands
 */
object RtspUrlHelper {

    /**
     * Build RTSP URL for common camera brands
     */
    fun buildUrl(
        brand: CameraBrand,
        ip: String,
        port: Int = 554,
        path: String = "",
        username: String = "",
        password: String = "",
        channel: Int = 1,
        stream: StreamType = StreamType.MAIN
    ): String {
        val creds = if (username.isNotBlank() && password.isNotBlank()) "$username:$password@" else ""

        return when (brand) {
            CameraBrand.HIKVISION -> {
                val streamPath = when (stream) {
                    StreamType.MAIN -> "Streaming/Channels/${channel}01"
                    StreamType.SUB -> "Streaming/Channels/${channel}02"
                }
                "rtsp://$creds$ip:$port/$streamPath"
            }
            CameraBrand.DAHUA -> {
                val streamPath = when (stream) {
                    StreamType.MAIN -> "cam/realmonitor?channel=$channel&subtype=0"
                    StreamType.SUB -> "cam/realmonitor?channel=$channel&subtype=1"
                }
                "rtsp://$creds$ip:$port/$streamPath"
            }
            CameraBrand.REOLINK -> {
                val streamPath = when (stream) {
                    StreamType.MAIN -> "h264Preview_01_main"
                    StreamType.SUB -> "h264Preview_01_sub"
                }
                "rtsp://$creds$ip:$port/$streamPath"
            }
            CameraBrand.AMCREST -> {
                val streamPath = when (stream) {
                    StreamType.MAIN -> "cam/realmonitor?channel=$channel&subtype=0"
                    StreamType.SUB -> "cam/realmonitor?channel=$channel&subtype=1"
                }
                "rtsp://$creds$ip:$port/$streamPath"
            }
            CameraBrand.EZVIZ -> {
                val streamPath = when (stream) {
                    StreamType.MAIN -> "Streaming/Channels/${channel}01"
                    StreamType.SUB -> "Streaming/Channels/${channel}02"
                }
                "rtsp://$creds$ip:$port/$streamPath"
            }
            CameraBrand.TP_LINK -> {
                val streamPath = when (stream) {
                    StreamType.MAIN -> "stream1"
                    StreamType.SUB -> "stream2"
                }
                "rtsp://$creds$ip:$port/$streamPath"
            }
            CameraBrand.ONVIF_GENERIC -> {
                // Generic ONVIF profile - usually needs discovery first
                val streamPath = path.ifBlank { "live/main" }
                "rtsp://$creds$ip:$port/$streamPath"
            }
            CameraBrand.CUSTOM -> {
                val streamPath = path.ifBlank { "live" }
                "rtsp://$creds$ip:$port/$streamPath"
            }
        }
    }
}

enum class CameraBrand {
    HIKVISION, DAHUA, REOLINK, AMCREST, EZVIZ, TP_LINK, ONVIF_GENERIC, CUSTOM
}

enum class StreamType {
    MAIN, SUB
}