package com.example.modbuscameraapp.ui.camera

import android.content.Context
import android.util.AttributeSet
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.modbuscameraapp.data.camera.CameraSource
import com.example.modbuscameraapp.data.camera.CameraState

@Composable
fun CameraPlayerView(
    source: CameraSource?,
    modifier: Modifier = Modifier,
    lifecycle: Lifecycle? = null,
    onStateChange: ((CameraState) -> Unit)? = null
) {
    val context = LocalContext.current
    val player = source?.getPlayer()

    // Attach lifecycle if provided
    lifecycle?.let { lifecycleOwner ->
        androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_DESTROY) {
                source?.stop()
            }
        }.also { observer ->
            lifecycleOwner.lifecycle.addObserver(observer)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        player?.let { exoPlayer ->
            AndroidPlayerView(
                player = exoPlayer,
                modifier = Modifier.fillMaxSize(),
                context = context
            )
        } ?: {
            // Placeholder when no player
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = "", tint = Color.White, size = 64.dp)
                Text("No camera connected", color = Color.White, fontSize = 18.sp)
            }
        }

        // Overlay controls
        player?.let { exoPlayer ->
            PlayerControls(
                player = exoPlayer,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Compose wrapper for ExoPlayer's PlayerView
 */
@Composable
fun AndroidPlayerView(
    player: ExoPlayer,
    modifier: Modifier,
    context: Context
) {
    androidx.compose.ui.viewinterop.AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PlayerView(ctx).apply {
                setPlayer(player)
                useController = false // We use custom controls
                resizeMode = com.example.modbuscameraapp.ui.camera.AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
        },
        update = { view ->
            view.player = player
        }
    )
}

/**
 * Custom player controls overlay
 */
@Composable
fun PlayerControls(
    player: ExoPlayer,
    modifier: Modifier
) {
    var showControls by remember { mutableStateOf(true) }
    var volume by remember { mutableStateOf(player.volume) }
    var isFullscreen by remember { mutableStateOf(false) }

    val isPlaying = player.playWhenReady && player.playbackState == Player.STATE_READY
    val duration = player.duration
    val position = player.currentPosition
    val progress = if (duration > 0) (position.toFloat() / duration.toFloat()) else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { showControls = !showControls }
                )
            }
    ) {
        // Auto-hide controls
        androidx.compose.runtime.LaunchedEffect(showControls) {
            if (showControls) {
                androidx.compose.runtime.delay(3000)
                showControls = false
            }
        }

        // Controls container
        if (showControls) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
            ) {
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Live Stream", color = Color.White, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    IconButton(onClick = { isFullscreen = !isFullscreen }) {
                        Icon(
                            if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                            tint = Color.White
                        )
                    }
                }

                // Center play/pause
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { player.playWhenReady = !isPlaying },
                        colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.6f),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            size = 48.dp
                        )
                    }
                }

                // Bottom controls
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                ) {
                    // Progress bar (only for non-live)
                    if (duration > 0 && duration != Long.MAX_VALUE) {
                        Column(
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
                        ) {
                            Slider(
                                modifier = Modifier.fillMaxWidth(),
                                value = progress,
                                onValueChange = { newProgress ->
                                    val newPosition = (newProgress * duration).toLong()
                                    player.seekTo(newPosition)
                                },
                                colors = androidx.compose.material3.SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = Color.White,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
                            ) {
                                Text(formatTime(position), color = Color.White, fontSize = 12.sp)
                                Text(formatTime(duration), color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }

                    // Volume and settings
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (volume > 0) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = "Volume",
                                tint = Color.White
                            )
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(start = 8.dp, end = 8.dp))
                            Slider(
                                modifier = Modifier.width(100.dp),
                                value = volume,
                                onValueChange = { newVol ->
                                    volume = newVol
                                    player.volume = newVol
                                },
                                valueRange = 0f..1f,
                                colors = androidx.compose.material3.SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = Color.White,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(timeMs: Long): String {
    if (timeMs == Long.MAX_VALUE || timeMs < 0) return "LIVE"
    val seconds = (timeMs / 1000).toInt()
    val minutes = seconds / 60
    val secs = seconds % 60
    val hours = minutes / 60
    val mins = minutes % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, mins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}