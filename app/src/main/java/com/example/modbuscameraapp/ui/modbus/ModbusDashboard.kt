package com.example.modbuscameraapp.ui.modbus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.ToggleOff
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
import com.example.modbuscameraapp.data.modbus.ModbusPoint
import com.example.modbuscameraapp.data.modbus.ModbusValue
import com.example.modbuscameraapp.data.modbus.RegisterType

@Composable
fun ModbusDashboard(
    points: List<ModbusPoint>,
    values: Map<Int, ModbusValue>,
    connected: Boolean,
    onWriteCoil: (Int, Boolean) -> Unit,
    onWriteRegister: (Int, Int) -> Unit
) {
    val groupedPoints = points.groupBy { it.type }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Holding Registers (Read/Write)
        if (groupedPoints[RegisterType.HOLDING_REGISTER]?.isNotEmpty() == true) {
            PointGroupCard(
                title = "Holding Registers (R/W)",
                icon = Icons.Default.ToggleOn,
                points = groupedPoints[RegisterType.HOLDING_REGISTER]!!,
                values = values,
                connected = connected,
                onWriteRegister = onWriteRegister
            )
        }

        // Input Registers (Read Only)
        if (groupedPoints[RegisterType.INPUT_REGISTER]?.isNotEmpty() == true) {
            PointGroupCard(
                title = "Input Registers (Read Only)",
                icon = Icons.Default.ToggleOn,
                points = groupedPoints[RegisterType.INPUT_REGISTER]!!,
                values = values,
                connected = connected,
                readOnly = true
            )
        }

        // Coils (Read/Write)
        if (groupedPoints[RegisterType.COIL]?.isNotEmpty() == true) {
            PointGroupCard(
                title = "Coils (R/W)",
                icon = Icons.Default.PowerOff,
                points = groupedPoints[RegisterType.COIL]!!,
                values = values,
                connected = connected,
                onWriteCoil = onWriteCoil
            )
        }

        // Discrete Inputs (Read Only)
        if (groupedPoints[RegisterType.DISCRETE_INPUT]?.isNotEmpty() == true) {
            PointGroupCard(
                title = "Discrete Inputs (Read Only)",
                icon = Icons.Default.PowerOff,
                points = groupedPoints[RegisterType.DISCRETE_INPUT]!!,
                values = values,
                connected = connected,
                readOnly = true
            )
        }
    }
}

@Composable
fun PointGroupCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    points: List<ModbusPoint>,
    values: Map<Int, ModbusValue>,
    connected: Boolean,
    readOnly: Boolean = false,
    onWriteCoil: ((Int, Boolean) -> Unit)? = null,
    onWriteRegister: ((Int, Int) -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (connected) androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow
            else androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHighest
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = "", tint = androidx.compose.material3.MaterialTheme.colorScheme.primary)
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(end = 8.dp))
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                if (!connected) {
                    Text("Disconnected", color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }

            // Points list
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(points) { point ->
                    PointRow(
                        point = point,
                        value = values[point.address],
                        connected = connected && !readOnly,
                        onWriteCoil = onWriteCoil,
                        onWriteRegister = onWriteRegister
                    )
                }
            }
        }
    }
}

@Composable
fun PointRow(
    point: ModbusPoint,
    value: ModbusValue?,
    connected: Boolean,
    onWriteCoil: ((Int, Boolean) -> Unit)?,
    onWriteRegister: ((Int, Int) -> Unit)?
) {
    val displayValue = value?.displayValue ?: "—"
    val isCoil = point.type == com.example.modbuscameraapp.data.modbus.RegisterType.COIL
    val isDiscrete = point.type == com.example.modbuscameraapp.data.modbus.RegisterType.DISCRETE_INPUT
    val currentBool = value?.rawValue?.let { it != 0 } ?: false

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer
        ),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left side: name, address, unit
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(point.name, fontWeight = FontWeight.Medium)
                    if (point.unit.isNotBlank()) {
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(start = 8.dp))
                        Text(point.unit, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
                Text("Addr: ${point.address} (${point.type.name})", fontSize = 11.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Right side: value + control
            if (isCoil || isDiscrete) {
                // Boolean control
                Switch(
                    checked = currentBool,
                    onCheckedChange = if (connected && !isDiscrete) { newValue ->
                        onWriteCoil?.invoke(point.address, newValue)
                    } else null,
                    enabled = connected && !isDiscrete
                )
            } else {
                // Numeric value with slider/input for holding registers
                if (point.type == com.example.modbuscameraapp.data.modbus.RegisterType.HOLDING_REGISTER && connected) {
                    // Slider for analog values
                    var sliderValue by remember { mutableStateOf(value?.engineeringValue ?: 0f) }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(displayValue, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(16.dp))
                        Slider(
                            modifier = Modifier.fillMaxWidth(),
                            value = sliderValue,
                            onValueChange = { newVal ->
                                sliderValue = newVal
                                val raw = point.toRawValue(newVal)
                                onWriteRegister?.invoke(point.address, raw)
                            },
                            valueRange = 0f..100f, // Default range, should be configurable
                            enabled = true
                        )
                    }
                } else {
                    // Read-only display
                    Text(displayValue, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}