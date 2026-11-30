package com.example.modbuscameraapp.ui.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.modbuscameraapp.R
import com.example.modbuscameraapp.data.modbus.ConnectionState
import com.example.modbuscameraapp.data.modbus.ModbusConfig
import com.example.modbuscameraapp.data.modbus.ModbusPoint
import com.example.modbuscameraapp.data.modbus.ModbusValue
import com.example.modbuscameraapp.data.camera.CameraConfig
import com.example.modbuscameraapp.data.camera.CameraState
import com.example.modbuscameraapp.data.camera.CameraSource
import com.example.modbuscameraapp.ui.camera.CameraPlayerView
import com.example.modbuscameraapp.ui.modbus.ModbusDashboard
import com.example.modbuscameraapp.ui.settings.SettingsScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by hiltViewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(viewModel = viewModel, lifecycle = lifecycle)
                }
            }
        }
    }
}

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    lifecycle: Lifecycle
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top App Bar
        TopAppBar(
            title = { Text("Modbus Camera App", fontWeight = FontWeight.Bold) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            actions = {
                IconButton(onClick = { /* Show settings */ }) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                }
            }
        )

        // Connection status bar
        ConnectionStatusBar(
            state = uiState.connectionState,
            onConnectClick = { showModbusConfigDialog(viewModel) },
            onDisconnectClick = { viewModel.disconnectModbus() }
        )

        // Main content area
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Camera view (top, larger)
            CameraSection(
                cameraState = uiState.cameraState,
                cameras = uiState.cameras,
                activeCameraId = uiState.activeCameraId,
                onCameraSelected = { name -> viewModel.setActiveCamera(name) },
                lifecycle = lifecycle
            )

            Divider()

            // Modbus dashboard (bottom)
            ModbusSection(
                connectionState = uiState.connectionState,
                points = viewModel.modbusPoints.value,
                values = uiState.modbusValues,
                onWriteCoil = { addr, value -> viewModel.writeCoil(addr, value) },
                onWriteRegister = { addr, value -> viewModel.writeRegister(addr, value) },
                onRefresh = { viewModel.refreshModbus() }
            )
        }
    }
}

@Composable
fun ConnectionStatusBar(
    state: ConnectionState,
    onConnectClick: () -> Unit,
    onDisconnectClick: () -> Unit
) {
    val (color, text, showConnect, showDisconnect) = when (state) {
        is ConnectionState.Connected -> Color.Green to "Connected" to false to true
        is ConnectionState.Connecting -> Color.Orange to "Connecting..." to false to false
        is ConnectionState.Error -> Color.Red to "Error: ${state.message}" to true to false
        ConnectionState.Disconnected -> Color.Gray to "Disconnected" to true to false
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f))
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = when (state) {
                        is ConnectionState.Connected -> Icons.Default.Wifi
                        is ConnectionState.Connecting -> Icons.Default.Wifi
                        is ConnectionState.Error -> Icons.Default.WifiOff
                        ConnectionState.Disconnected -> Icons.Default.WifiOff
                    },
                    contentDescription = "",
                    tint = color
                )
                Text(text = text, color = color, fontWeight = FontWeight.Medium)
            }

            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showConnect) {
                    Button(onClick = onConnectClick) { Text("Connect") }
                }
                if (showDisconnect) {
                    Button(onClick = onDisconnectClick, colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Red.copy(alpha = 0.1f),
                        contentColor = Color.Red
                    )) { Text("Disconnect") }
                }
            }
        }
    }
}

@Composable
fun CameraSection(
    cameraState: CameraState?,
    cameras: List<CameraConfig>,
    activeCameraId: String?,
    onCameraSelected: (String?) -> Unit,
    lifecycle: Lifecycle
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Camera selector
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Camera", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                androidx.compose.material3.DropdownMenuButton(
                    text = activeCameraId ?: "Select Camera",
                    items = cameras.map { it.name },
                    onItemClick = { onCameraSelected(it) }
                )
            }

            // Camera player
            cameraState?.let { state ->
                when (state) {
                    is CameraState.Playing -> {
                        CameraPlayerView(
                            source = /* get source from repository */ null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        )
                    }
                    is CameraState.Connecting, is CameraState.Buffering -> {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.material3.CircularProgressIndicator()
                            if (state is CameraState.Buffering) {
                                Text("Buffering ${(state.progress * 100).toInt()}%")
                            } else {
                                Text("Connecting...")
                            }
                        }
                    }
                    is CameraState.Error -> {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .background(MaterialTheme.colorScheme.errorContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.foundation.layout.Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = "", tint = MaterialTheme.colorScheme.error)
                                Text("Camera Error", fontWeight = FontWeight.Bold)
                                Text(state.message, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                    else -> {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Camera", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 8.dp))
                            Text("No camera selected", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } ?: {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Camera", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 8.dp))
                    Text("No camera configured", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun ModbusSection(
    connectionState: ConnectionState,
    points: List<ModbusPoint>,
    values: Map<Int, ModbusValue>,
    onWriteCoil: (Int, Boolean) -> Unit,
    onWriteRegister: (Int, Int) -> Unit,
    onRefresh: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Modbus Dashboard", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Button(onClick = onRefresh) { Text("Refresh") }
            }

            ModbusDashboard(
                points = points,
                values = values,
                connected = connectionState is ConnectionState.Connected,
                onWriteCoil = onWriteCoil,
                onWriteRegister = onWriteRegister
            )
        }
    }
}

// Simple dialog for Modbus config - will be expanded in SettingsScreen
@Composable
fun showModbusConfigDialog(viewModel: MainViewModel) {
    // TODO: Implement dialog or navigate to settings
}

// Simple dropdown menu button - placeholder
@Composable
fun DropdownMenuButton(
    text: String,
    items: List<String>,
    onItemClick: (String) -> Unit
) {
    Text(text = text) // Placeholder
}