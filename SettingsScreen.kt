package com.example.modbuscameraapp.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.modbuscameraapp.data.modbus.ModbusConfig
import com.example.modbuscameraapp.data.camera.CameraBrand
import com.example.modbuscameraapp.data.camera.CameraConfig
import com.example.modbuscameraapp.data.camera.CameraRepository
import com.example.modbuscameraapp.data.camera.RtspUrlHelper
import com.example.modbuscameraapp.data.camera.StreamType
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.EntryPoints
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

@AndroidEntryPoint
class SettingsActivity : androidx.activity.ComponentActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SettingsScreen()
                }
            }
        }
    }
}

@Composable
fun SettingsScreen() {
    var showModbusConfig by remember { mutableStateOf(true) }
    var showCameraConfig by remember { mutableStateOf(false) }
    var showAddCamera by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Settings", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = { /* finish */ }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        )

        // Tabs
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TabButton("Modbus", showModbusConfig) { showModbusConfig = true; showCameraConfig = false }
            TabButton("Cameras", showCameraConfig) { showCameraConfig = true; showModbusConfig = false }
        }

        Divider()

        // Content
        if (showModbusConfig) {
            ModbusSettingsSection()
        } else {
            CameraSettingsSection(onAddCamera = { showAddCamera = true })
        }
    }
}

@Composable
fun TabButton(text: String, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.TextButton(
        onClick = onClick,
        colors = androidx.compose.material3.TextButtonDefaults.colors(
            contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Text(text, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
fun ModbusSettingsSection() {
    var ip by remember { mutableStateOf("192.168.1.100") }
    var port by remember { mutableStateOf("502") }
    var slaveId by remember { mutableStateOf("1") }
    var timeout by remember { mutableStateOf("5000") }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Modbus TCP Configuration", fontWeight = FontWeight.Bold, fontSize = 18.sp)

                OutlinedTextField(
                    value = ip,
                    onValueChange = { ip = it },
                    label = { Text("IP Address") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it },
                        label = { Text("Port") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = slaveId,
                        onValueChange = { slaveId = it },
                        label = { Text("Slave ID") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    )
                }

                OutlinedTextField(
                    value = timeout,
                    onValueChange = { timeout = it },
                    label = { Text("Timeout (ms)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(onClick = { /* Save config */ }) {
                        Text("Save")
                    }
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(start = 8.dp))
                    Button(onClick = { /* Test connection */ }) {
                        Text("Test Connection")
                    }
                }
            }
        }

        // Points configuration
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Modbus Points Configuration", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Configure register addresses, types, scaling, and units", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { /* Navigate to points editor */ }) {
                    Text("Edit Points")
                }
            }
        }
    }
}

@Composable
fun CameraSettingsSection(onAddCamera: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Add camera button
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            androidx.compose.material3.TextButton(
                onClick = onAddCamera,
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "", tint = MaterialTheme.colorScheme.primary)
                    Text("Add Camera", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Camera list placeholder
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Configured Cameras", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("No cameras configured yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun AddCameraDialog(
    onDismiss: () -> Unit,
    onSave: (CameraConfig) -> Unit
) {
    var name by remember { mutableStateOf("Camera") }
    var brand by remember { mutableStateOf(CameraBrand.CUSTOM) }
    var ip by remember { mutableStateOf("192.168.1.100") }
    var port by remember { mutableStateOf("554") }
    var path by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var useAuth by remember { mutableStateOf(false) }
    var channel by remember { mutableStateOf("1") }
    var streamType by remember { mutableStateOf(StreamType.MAIN) }

    Column(
        modifier = Modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Add Camera", fontWeight = FontWeight.Bold, fontSize = 20.sp)

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Camera Name") },
            modifier = Modifier.fillMaxWidth()
        )

        // Brand dropdown
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            androidx.compose.material3.DropdownMenu(
                selectedValue = brand.name,
                items = CameraBrand.values().map { it.name },
                onItemClick = { brand = CameraBrand.valueOf(it) }
            )

            OutlinedTextField(
                value = ip,
                onValueChange = { ip = it },
                label = { Text("IP Address") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = port,
                onValueChange = { port = it },
                label = { Text("Port") },
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
            )
        }

        OutlinedTextField(
            value = path,
            onValueChange = { path = it },
            label = { Text("Custom Path (optional)") },
            modifier = Modifier.fillMaxWidth()
        )

        androidx.compose.material3.Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            androidx.compose.material3.Switch(
                checked = useAuth,
                onCheckedChange = { useAuth = it }
            )
            Text("Authentication")
        }

        if (useAuth) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    modifier = Modifier.weight(1f),
                    visualTransformation = androidx.compose.material3.PasswordVisualTransformation()
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = channel,
                onValueChange = { channel = it },
                label = { Text("Channel") },
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
            )
            androidx.compose.material3.DropdownMenu(
                selectedValue = streamType.name,
                items = StreamType.values().map { it.name },
                onItemClick = { streamType = StreamType.valueOf(it) }
            )
        }

        // Preview RTSP URL
        val previewUrl = RtspUrlHelper.buildUrl(
            brand = brand,
            ip = ip,
            port = port.toIntOrNull() ?: 554,
            path = path,
            username = username,
            password = password,
            channel = channel.toIntOrNull() ?: 1,
            stream = streamType
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("RTSP URL Preview:", fontWeight = FontWeight.Medium, fontSize = 12.sp)
                Text(previewUrl, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Button(onClick = onDismiss) { Text("Cancel") }
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(start = 8.dp))
            Button(onClick = {
                val config = CameraConfig(
                    name = name,
                    rtspUrl = previewUrl,
                    username = username,
                    password = password,
                    useAuthentication = useAuth
                )
                onSave(config)
                onDismiss()
            }) { Text("Save") }
        }
    }
}