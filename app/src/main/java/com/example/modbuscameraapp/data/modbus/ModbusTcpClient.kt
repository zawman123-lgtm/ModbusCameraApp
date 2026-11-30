package com.example.modbuscameraapp.data.modbus

import com.ghgande.j2mod.modbus.Modbus
import com.ghgande.j2mod.modbus.io.ModbusTCPTransaction
import com.ghgande.j2mod.modbus.msg.*
import com.ghgande.j2mod.modbus.net.TCPMasterConnection
import com.ghgande.j2mod.modbus.procimg.Register
import com.ghgande.j2mod.modbus.procimg.SimpleRegister
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit

/**
 * Modbus TCP Client using j2mod library
 * Thread-safe, uses coroutines for async operations
 */
class ModbusTcpClient(
    private val config: ModbusConfig,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private var connection: TCPMasterConnection? = null
    private var isConnected = false

    /**
     * Establish connection to Modbus TCP server
     */
    suspend fun connect(): ModbusResult<Unit> = withContext(dispatcher) {
        try {
            disconnect() // Ensure clean state

            val address = InetSocketAddress(config.ip, config.port)
            connection = TCPMasterConnection(address)
            connection?.connect()

            // Set timeout
            connection?.setTimeout(config.timeoutMs)

            isConnected = true
            ModbusResult.Success(Unit)
        } catch (e: Exception) {
            isConnected = false
            ModbusResult.Failure("Connection failed: ${e.message}", e)
        }
    }

    /**
     * Disconnect from Modbus server
     */
    suspend fun disconnect(): ModbusResult<Unit> = withContext(dispatcher) {
        try {
            connection?.close()
            connection = null
            isConnected = false
            ModbusResult.Success(Unit)
        } catch (e: Exception) {
            ModbusResult.Failure("Disconnect failed: ${e.message}", e)
        }
    }

    /**
     * Check if connected
     */
    fun isConnectedSync(): Boolean = isConnected && (connection?.isConnected == true)

    /**
     * Read Holding Registers (Function Code 0x03)
     */
    suspend fun readHoldingRegisters(startAddress: Int, quantity: Int): ModbusResult<IntArray> = withContext(dispatcher) {
        executeWithRetry { readRegistersInternal(startAddress, quantity, ReadHoldingRegistersRequest::class.java) }
    }

    /**
     * Read Input Registers (Function Code 0x04)
     */
    suspend fun readInputRegisters(startAddress: Int, quantity: Int): ModbusResult<IntArray> = withContext(dispatcher) {
        executeWithRetry { readRegistersInternal(startAddress, quantity, ReadInputRegistersRequest::class.java) }
    }

    /**
     * Read Coils (Function Code 0x01)
     */
    suspend fun readCoils(startAddress: Int, quantity: Int): ModbusResult<BooleanArray> = withContext(dispatcher) {
        executeWithRetry { readCoilsInternal(startAddress, quantity) }
    }

    /**
     * Read Discrete Inputs (Function Code 0x02)
     */
    suspend fun readDiscreteInputs(startAddress: Int, quantity: Int): ModbusResult<BooleanArray> = withContext(dispatcher) {
        executeWithRetry { readDiscreteInputsInternal(startAddress, quantity) }
    }

    /**
     * Write Single Register (Function Code 0x06)
     */
    suspend fun writeSingleRegister(address: Int, value: Int): ModbusResult<Unit> = withContext(dispatcher) {
        executeWithRetry {
            ensureConnected()
            val request = WriteSingleRegisterRequest(address, SimpleRegister(value))
            request.unitID = config.slaveId
            val transaction = createTransaction(request)
            transaction.execute()
            val response = transaction.response as WriteSingleRegisterResponse
            if (response.isException) {
                throw Exception("Modbus exception: ${response.exceptionMessage}")
            }
            Unit
        }
    }

    /**
     * Write Multiple Registers (Function Code 0x10)
     */
    suspend fun writeMultipleRegisters(startAddress: Int, values: IntArray): ModbusResult<Unit> = withContext(dispatcher) {
        executeWithRetry {
            ensureConnected()
            val registers = values.map { SimpleRegister(it) }.toTypedArray()
            val request = WriteMultipleRegistersRequest(startAddress, registers)
            request.unitID = config.slaveId
            val transaction = createTransaction(request)
            transaction.execute()
            val response = transaction.response as WriteMultipleRegistersResponse
            if (response.isException) {
                throw Exception("Modbus exception: ${response.exceptionMessage}")
            }
            Unit
        }
    }

    /**
     * Write Single Coil (Function Code 0x05)
     */
    suspend fun writeSingleCoil(address: Int, value: Boolean): ModbusResult<Unit> = withContext(dispatcher) {
        executeWithRetry {
            ensureConnected()
            val request = WriteCoilRequest(address, value)
            request.unitID = config.slaveId
            val transaction = createTransaction(request)
            transaction.execute()
            val response = transaction.response as WriteCoilResponse
            if (response.isException) {
                throw Exception("Modbus exception: ${response.exceptionMessage}")
            }
            Unit
        }
    }

    /**
     * Write Multiple Coils (Function Code 0x0F)
     */
    suspend fun writeMultipleCoils(startAddress: Int, values: BooleanArray): ModbusResult<Unit> = withContext(dispatcher) {
        executeWithRetry {
            ensureConnected()
            val request = WriteMultipleCoilsRequest(startAddress, values)
            request.unitID = config.slaveId
            val transaction = createTransaction(request)
            transaction.execute()
            val response = transaction.response as WriteMultipleCoilsResponse
            if (response.isException) {
                throw Exception("Modbus exception: ${response.exceptionMessage}")
            }
            Unit
        }
    }

    /**
     * Read multiple points of different types in batch
     */
    suspend fun readPoints(points: List<ModbusPoint>): ModbusReadResult = withContext(dispatcher) {
        val results = mutableListOf<ModbusValue>()
        var allSuccess = true
        var errorMsg: String? = null

        // Group by type for efficient batch reads
        val grouped = points.groupBy { it.type }

        for ((type, typePoints) in grouped) {
            val sortedPoints = typePoints.sortedBy { it.address }
            val startAddr = sortedPoints.first().address
            val endAddr = sortedPoints.last().address
            val quantity = endAddr - startAddr + 1

            try {
                when (type) {
                    RegisterType.HOLDING_REGISTER -> {
                        val values = readHoldingRegistersSync(startAddr, quantity)
                            .getOrElse { intArrayOf() }
                        mapValuesToPoints(sortedPoints, startAddr, values, results)
                    }
                    RegisterType.INPUT_REGISTER -> {
                        val values = readInputRegistersSync(startAddr, quantity)
                            .getOrElse { intArrayOf() }
                        mapValuesToPoints(sortedPoints, startAddr, values, results)
                    }
                    RegisterType.COIL -> {
                        val values = readCoilsSync(startAddr, quantity)
                            .getOrElse { booleanArrayOf() }
                        mapCoilValuesToPoints(sortedPoints, startAddr, values, results)
                    }
                    RegisterType.DISCRETE_INPUT -> {
                        val values = readDiscreteInputsSync(startAddr, quantity)
                            .getOrElse { booleanArrayOf() }
                        mapCoilValuesToPoints(sortedPoints, startAddr, values, results)
                    }
                }
            } catch (e: Exception) {
                allSuccess = false
                errorMsg = "Failed to read ${type.name}: ${e.message}"
            }
        }

        ModbusReadResult(results, allSuccess, errorMsg)
    }

    // Private helper methods

    private fun ensureConnected() {
        if (!isConnectedSync()) {
            throw IllegalStateException("Not connected to Modbus server")
        }
    }

    private fun createTransaction(request: ModbusRequest): ModbusTCPTransaction {
        val transaction = ModbusTCPTransaction(connection!!)
        transaction.request = request
        return transaction
    }

    private inline fun <reified T : ModbusRequest> readRegistersInternal(
        startAddress: Int,
        quantity: Int,
        requestClass: Class<T>
    ): IntArray {
        ensureConnected()
        val request = requestClass.getConstructor(Int::class.java, Int::class.java)
            .newInstance(startAddress, quantity)
        request.unitID = config.slaveId
        val transaction = createTransaction(request)
        transaction.execute()

        val response = when (request) {
            is ReadHoldingRegistersRequest -> transaction.response as ReadHoldingRegistersResponse
            is ReadInputRegistersRequest -> transaction.response as ReadInputRegistersResponse
            else -> throw IllegalArgumentException("Unsupported request type")
        }

        if (response.isException) {
            throw Exception("Modbus exception: ${response.exceptionMessage}")
        }

        return response.registers.map { it.value }.toIntArray()
    }

    private fun readCoilsInternal(startAddress: Int, quantity: Int): BooleanArray {
        ensureConnected()
        val request = ReadCoilsRequest(startAddress, quantity)
        request.unitID = config.slaveId
        val transaction = createTransaction(request)
        transaction.execute()
        val response = transaction.response as ReadCoilsResponse
        if (response.isException) {
            throw Exception("Modbus exception: ${response.exceptionMessage}")
        }
        return BooleanArray(quantity) { i -> response.isCoilSet(i) }
    }

    private fun readDiscreteInputsInternal(startAddress: Int, quantity: Int): BooleanArray {
        ensureConnected()
        val request = ReadDiscreteInputsRequest(startAddress, quantity)
        request.unitID = config.slaveId
        val transaction = createTransaction(request)
        transaction.execute()
        val response = transaction.response as ReadDiscreteInputsResponse
        if (response.isException) {
            throw Exception("Modbus exception: ${response.exceptionMessage}")
        }
        return BooleanArray(quantity) { i -> response.isDiscreteInputSet(i) }
    }

    // Synchronous versions for internal batch reading
    private fun readHoldingRegistersSync(startAddress: Int, quantity: Int): ModbusResult<IntArray> {
        try {
            val values = readRegistersInternal(startAddress, quantity, ReadHoldingRegistersRequest::class.java)
            ModbusResult.Success(values)
        } catch (e: Exception) {
            ModbusResult.Failure(e.message!!, e)
        }
    }

    private fun readInputRegistersSync(startAddress: Int, quantity: Int): ModbusResult<IntArray> {
        try {
            val values = readRegistersInternal(startAddress, quantity, ReadInputRegistersRequest::class.java)
            ModbusResult.Success(values)
        } catch (e: Exception) {
            ModbusResult.Failure(e.message!!, e)
        }
    }

    private fun readCoilsSync(startAddress: Int, quantity: Int): ModbusResult<BooleanArray> {
        try {
            val values = readCoilsInternal(startAddress, quantity)
            ModbusResult.Success(values)
        } catch (e: Exception) {
            ModbusResult.Failure(e.message!!, e)
        }
    }

    private fun readDiscreteInputsSync(startAddress: Int, quantity: Int): ModbusResult<BooleanArray> {
        try {
            val values = readDiscreteInputsInternal(startAddress, quantity)
            ModbusResult.Success(values)
        } catch (e: Exception) {
            ModbusResult.Failure(e.message!!, e)
        }
    }

    private fun mapValuesToPoints(
        points: List<ModbusPoint>,
        baseAddress: Int,
        values: IntArray,
        results: MutableList<ModbusValue>
    ) {
        for (point in points) {
            val index = point.address - baseAddress
            if (index in values.indices) {
                results.add(ModbusValue(point, values[index]))
            }
        }
    }

    private fun mapCoilValuesToPoints(
        points: List<ModbusPoint>,
        baseAddress: Int,
        values: BooleanArray,
        results: MutableList<ModbusValue>
    ) {
        for (point in points) {
            val index = point.address - baseAddress
            if (index in values.indices) {
                val rawValue = if (values[index]) 1 else 0
                results.add(ModbusValue(point, rawValue))
            }
        }
    }

    private suspend fun <T> executeWithRetry(block: () -> T): ModbusResult<T> {
        var lastException: Exception? = null

        repeat(config.retryCount) { attempt ->
            try {
                if (!isConnectedSync()) {
                    val connResult = connect()
                    if (connResult is ModbusResult.Failure) {
                        lastException = connResult.exception ?: Exception(connResult.error)
                        continue
                    }
                }
                val result = block()
                return ModbusResult.Success(result)
            } catch (e: Exception) {
                lastException = e
                // Try to reconnect on next attempt
                disconnect()
            }
        }

        return ModbusResult.Failure(
            "Failed after ${config.retryCount} attempts: ${lastException?.message}",
            lastException
        )
    }
}