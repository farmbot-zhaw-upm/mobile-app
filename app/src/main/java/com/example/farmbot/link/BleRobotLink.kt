package com.example.farmbot.link

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.farmbot.protocol.AckResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

// What stops the phone from looking for the robot
enum class BluetoothProblem { NOT_SUPPORTED, NO_PERMISSION, BLUETOOTH_OFF, LOCATION_OFF }

// The GATT service of the firmware (components/bluetooth_LE/nimble_gatt.c)
val SERVICE_UUID: UUID = UUID.fromString("4f1c0001-7b2e-4d9a-9c3e-2a5b8e7d1f60")
val CMD_UUID: UUID = UUID.fromString("4f1c0002-7b2e-4d9a-9c3e-2a5b8e7d1f60") // write with response
val STATUS_UUID: UUID = UUID.fromString("4f1c0003-7b2e-4d9a-9c3e-2a5b8e7d1f60") // notify

// Standard descriptor that turns the notifications of a characteristic on
val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

// The name the firmware advertises
const val ROBOT_NAME = "ESP32"

const val BLE_SCAN_TIME_MS = 4_000L
const val BLE_CONNECT_TIMEOUT_MS = 10_000L
const val BLE_STEP_TIMEOUT_MS = 5_000L // each step after connecting: MTU, services, notifications
const val BLE_WRITE_TIMEOUT_MS = 2_000L // the repository gives up after 1 s anyway
const val BLE_MTU = 185

// The ATT code "invalid attribute value length", which the firmware uses for unknown commands
const val ATT_INVALID_LENGTH = 0x0D

// A command for the log: the word if it is text, else its bytes in hex (pose frames)
private fun describe(data: ByteArray): String =
    if (data.all { it in 0x20..0x7E }) data.decodeToString() else data.joinToString(" ") { "%02X".format(it) }

// Tag of the Bluetooth lines in Logcat. In IntelliJ: Logcat, filter tag:FarmBotBle
const val BLE_LOG_TAG = "FarmBotBle"

private fun bleLog(text: String) {
    Log.i(BLE_LOG_TAG, text)
}

// Logs why the connection set-up stopped and gives false
private fun bleFail(reason: String): Boolean {
    bleLog("connect failed: $reason")
    return false
}

// The real ESP32 over Bluetooth Low Energy (phase 4).
// Android answers on its own threads, so each answer completes a CompletableDeferred
// that the coroutine waiting for it reads.
@SuppressLint("MissingPermission") // problem() checks the permissions before anything runs
class BleRobotLink(context: Context) : RobotLink {

    private val context = context.applicationContext
    private val adapter: BluetoothAdapter? = this.context.getSystemService(BluetoothManager::class.java)?.adapter

    private val _isConnected = MutableStateFlow(false)
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    // STATUS notifications, in the order they arrive
    private val events = Channel<ByteArray>(Channel.UNLIMITED)
    override val notifications: Flow<ByteArray> = events.receiveAsFlow()

    @Volatile
    private var gatt: BluetoothGatt? = null

    @Volatile
    private var cmd: BluetoothGattCharacteristic? = null

    // One Bluetooth operation at a time: Android refuses a second one while the first is running
    private val mutex = Mutex()

    // The answer of the operation in progress: a status code, 0 = success
    @Volatile
    private var pending: CompletableDeferred<Int>? = null

    // The value of the last read of STATUS
    @Volatile
    private var readValue: ByteArray? = null

    // The permissions the scan and the connection need on this phone
    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    // null when the phone is ready to look for the robot
    fun problem(): BluetoothProblem? {
        val adapter = adapter
        if (adapter == null || !context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) {
            return BluetoothProblem.NOT_SUPPORTED
        }
        val missing = requiredPermissions().any { permission ->
            ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
        }
        if (missing) {
            return BluetoothProblem.NO_PERMISSION
        }
        if (!adapter.isEnabled) {
            return BluetoothProblem.BLUETOOTH_OFF
        }
        // Up to Android 11 the scan finds nothing, and says nothing, with the location off
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && !isLocationOn()) {
            return BluetoothProblem.LOCATION_OFF
        }
        return null
    }

    private fun isLocationOn(): Boolean =
        context.getSystemService(LocationManager::class.java)?.isLocationEnabled ?: false

    override suspend fun scan(): List<ScannedDevice> {
        if (problem() != null) {
            return emptyList()
        }
        val scanner = adapter?.bluetoothLeScanner ?: return emptyList()
        val found = LinkedHashMap<String, ScannedDevice>() // by address, so each robot shows once
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val name = result.scanRecord?.deviceName ?: ROBOT_NAME
                bleLog("scan found $name ${result.device.address} rssi=${result.rssi}")
                synchronized(found) {
                    found[result.device.address] = ScannedDevice(name = name, address = result.device.address)
                }
            }
        }
        // The robot is the device called ESP32, or the one with the FarmBot service if it gets renamed
        val filters = listOf(
            ScanFilter.Builder().setDeviceName(ROBOT_NAME).build(),
            ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build(),
        )
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            bleLog("scan started")
            scanner.startScan(filters, settings, callback)
        } catch (e: IllegalStateException) {
            return emptyList() // Bluetooth was turned off a moment ago
        }
        try {
            delay(BLE_SCAN_TIME_MS)
        } finally {
            try {
                scanner.stopScan(callback)
            } catch (e: IllegalStateException) {
                // Bluetooth was turned off during the scan: there is nothing to stop
            }
        }
        return synchronized(found) { found.values.toList() }.also { bleLog("scan ended: ${it.size} robot(s)") }
    }

    override suspend fun connect(address: String): Boolean {
        if (problem() != null) {
            return false
        }
        val device = try {
            adapter?.getRemoteDevice(address)
        } catch (e: IllegalArgumentException) {
            null // not a valid address
        } ?: return false
        closeGatt()
        val ready = try {
            mutex.withLock { setUp(device) }
        } catch (e: CancellationException) {
            closeGatt() // the user tapped Cancel
            throw e
        }
        if (ready) {
            _isConnected.value = true
        } else {
            closeGatt()
        }
        return ready
    }

    // Connects, asks for a bigger MTU, finds the service and turns the STATUS notifications on.
    // When they are on, the firmware sends the arm state (contract).
    private suspend fun setUp(device: BluetoothDevice): Boolean {
        val connected = runOperation(BLE_CONNECT_TIMEOUT_MS) {
            gatt = openGatt(device)
            gatt != null
        }
        val gatt = gatt
        if (connected != BluetoothGatt.GATT_SUCCESS || gatt == null) {
            return bleFail("no connection (status $connected)")
        }
        // A bigger MTU helps the sensor messages; if the ESP32 says no, the default one is enough
        runOperation(BLE_STEP_TIMEOUT_MS) { gatt.requestMtu(BLE_MTU) }
        if (runOperation(BLE_STEP_TIMEOUT_MS) { gatt.discoverServices() } != BluetoothGatt.GATT_SUCCESS) {
            return bleFail("services not discovered")
        }
        val service = gatt.getService(SERVICE_UUID) ?: return bleFail("no FarmBot service $SERVICE_UUID")
        val command = service.getCharacteristic(CMD_UUID) ?: return bleFail("no CMD characteristic")
        val status = service.getCharacteristic(STATUS_UUID) ?: return bleFail("no STATUS characteristic")
        val cccd = status.getDescriptor(CCCD_UUID) ?: return bleFail("STATUS has no 0x2902 descriptor")
        if (!gatt.setCharacteristicNotification(status, true)) {
            return bleFail("notifications refused")
        }
        val enabled = runOperation(BLE_STEP_TIMEOUT_MS) {
            writeDescriptor(gatt, cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        }
        if (enabled != BluetoothGatt.GATT_SUCCESS) {
            return bleFail("notifications not turned on (status $enabled)")
        }
        // The firmware of December 2026 notifies nothing when they turn on, so the app also
        // reads STATUS once (it answers IDLE). If the read fails, the app goes on without it.
        readValue = null
        if (runOperation(BLE_STEP_TIMEOUT_MS) { gatt.readCharacteristic(status) } == BluetoothGatt.GATT_SUCCESS) {
            readValue?.let { value -> events.trySend(value) }
        }
        cmd = command
        bleLog("connected and ready")
        return true
    }

    override suspend fun write(data: ByteArray): AckResult = mutex.withLock {
        val gatt = gatt
        val command = cmd
        if (gatt == null || command == null || !_isConnected.value) {
            return@withLock AckResult.NO_RESPONSE
        }
        val status = runOperation(BLE_WRITE_TIMEOUT_MS) { writeCommand(gatt, command, data) }
        bleLog("write ${describe(data)} -> status $status")
        if (status == null) {
            return@withLock AckResult.NO_RESPONSE
        }
        if (status == BluetoothGatt.GATT_SUCCESS) {
            AckResult.ACCEPTED
        } else {
            // 0x11, 0x80 and 0x81 come from the ESP32 (contract §7.1).
            // The firmware of December 2026 answers 0x0D to a command it does not know.
            // Any other code is a Bluetooth failure.
            if (status == ATT_INVALID_LENGTH) AckResult.UNKNOWN_COMMAND else AckResult.fromAttCode(status) ?: AckResult.NO_RESPONSE
        }
    }

    override suspend fun disconnect() {
        closeGatt()
    }

    // Starts one operation and waits for its answer. null if it could not start or took too long.
    private suspend fun runOperation(timeoutMs: Long, start: () -> Boolean): Int? {
        val answer = CompletableDeferred<Int>()
        pending = answer
        if (!start()) {
            pending = null
            return null
        }
        val status = withTimeoutOrNull(timeoutMs) { answer.await() }
        pending = null
        return status
    }

    private fun closeGatt() {
        val old = gatt
        gatt = null
        cmd = null
        if (old != null) {
            old.disconnect()
            old.close() // after close() Android sends no more answers, so nobody would wake the wait up
        }
        pending?.complete(BluetoothGatt.GATT_FAILURE)
        _isConnected.value = false
    }

    // Android 17 marks this call as old, but it works on every version the app supports (11 and later)
    @Suppress("DEPRECATION")
    private fun openGatt(device: BluetoothDevice): BluetoothGatt? =
        device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)

    // The two ways of writing: the new one from Android 13, the old one before
    @Suppress("DEPRECATION")
    private fun writeCommand(gatt: BluetoothGatt, command: BluetoothGattCharacteristic, data: ByteArray): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(command, data, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) ==
                BluetoothStatusCodes.SUCCESS
        } else {
            command.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            command.value = data
            gatt.writeCharacteristic(command)
        }

    @Suppress("DEPRECATION")
    private fun writeDescriptor(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, value: ByteArray): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, value) == BluetoothStatusCodes.SUCCESS
        } else {
            descriptor.value = value
            gatt.writeDescriptor(descriptor)
        }

    // Android's answers, on one of its own threads
    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            bleLog("connection state $newState (2 = connected, 0 = disconnected), status $status")
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                pending?.complete(BluetoothGatt.GATT_SUCCESS)
                return
            }
            // The connection failed or dropped: whoever is waiting gets a failure
            pending?.complete(if (status == BluetoothGatt.GATT_SUCCESS) BluetoothGatt.GATT_FAILURE else status)
            if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                gatt.close()
                if (this@BleRobotLink.gatt == gatt) {
                    this@BleRobotLink.gatt = null
                    cmd = null
                }
                _isConnected.value = false
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            bleLog("MTU $mtu, status $status")
            pending?.complete(status)
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            pending?.complete(status)
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            pending?.complete(status)
        }

        // The answer to a read of STATUS, from Android 13
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            readValue = value
            bleLog("read STATUS: ${value.decodeToString()} (status $status)")
            pending?.complete(status)
        }

        // The answer to a read of STATUS, up to Android 12
        @Deprecated("Android 12 and earlier")
        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            readValue = characteristic.value?.copyOf()
            bleLog("read STATUS: ${readValue?.decodeToString()} (status $status)")
            pending?.complete(status)
        }

        // The ESP32's answer to a write on CMD
        override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
            pending?.complete(status)
        }

        // A notification on STATUS, from Android 13
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (characteristic.uuid == STATUS_UUID) {
                bleLog("notification: ${value.decodeToString()}")
                events.trySend(value)
            }
        }

        // A notification on STATUS, up to Android 12
        @Deprecated("Android 12 and earlier")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            val value = characteristic.value ?: return
            if (characteristic.uuid == STATUS_UUID) {
                bleLog("notification: ${value.decodeToString()}")
                events.trySend(value.copyOf())
            }
        }
    }
}
