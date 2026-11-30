package com.example.modbuscameraapp.data.modbus

import kotlinx.serialization.Serializable

/**
 * Modbus connection configuration
 */
@Serializable
data class ModbusConfig(
    val ip: String = "192.168.1.100",
    val port: Int = 502,
    val slaveId: Int = 1,
    val timeoutMs: Int = 5000,
    val retryCount: Int = 3
)

/**
 * Modbus register types
 */
enum class RegisterType {
    HOLDING_REGISTER,    // Function code 03 (read) / 06, 16 (write)
    INPUT_REGISTER,      // Function code 04 (read only)
    COIL,                // Function code 01 (read) / 05, 15 (write)
    DISCRETE_INPUT       // Function code 02 (read only)
}

/**
 * A single Modbus register/coil definition
 */
@Serializable
data class ModbusPoint(
    val address: Int,                    // 0-based address
    val name: String,                    // Human-readable name
    val type: RegisterType,
    val unit: String = "",               // e.g., "°C", "%", "V", "A"
    val scale: Float = 1.0f,             // Multiply raw value by this
    val offset: Float = 0.0f,            // Add this after scaling
    val readOnly: Boolean = false,       // If true, write operations ignored
    val description: String = ""
) {
    /**
     * Convert raw Modbus value to engineering value
     */
    fun toEngineeringValue(rawValue: Int): Float {
        return rawValue * scale + offset
    }

    /**
     * Convert engineering value to raw Modbus value
     */
    fun toRawValue(engineeringValue: Float): Int {
        return ((engineeringValue - offset) / scale).roundToInt()
    }
}

/**
 * Value read from a Modbus point
 */
data class ModbusValue(
    val point: ModbusPoint,
    val rawValue: Int,
    val timestamp: Long = System.currentTimeMillis()
) {
    val engineeringValue: Float
        get() = point.toEngineeringValue(rawValue)

    val displayValue: String
        get() = if (point.unit.isNotBlank()) {
            "%.2f %s".format(engineeringValue, point.unit)
        } else {
            engineeringValue.toString()
        }
}

/**
 * Result of a Modbus operation
 */
sealed interface ModbusResult<out T> {
    data class Success<out T>(val data: T) : ModbusResult<T>
    data class Failure(val error: String, val exception: Throwable? = null) : ModbusResult<Nothing>
}

/**
 * Batch read result
 */
data class ModbusReadResult(
    val values: List<ModbusValue>,
    val success: Boolean,
    val errorMessage: String? = null
)

/**
 * Write result
 */
data class ModbusWriteResult(
    val address: Int,
    val success: Boolean,
    val errorMessage: String? = null
)