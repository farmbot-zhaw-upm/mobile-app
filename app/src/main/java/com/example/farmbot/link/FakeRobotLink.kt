package com.example.farmbot.link

import com.example.farmbot.protocol.AckResult
import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.protocol.MAX_PRESET_STEPS
import com.example.farmbot.protocol.VehicleCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

// The only address the pretend ESP32 answers to
const val FAKE_ADDRESS = "00:00:00:00:00:01"

// Times of the real robot, so the app behaves the same
const val SCAN_TIME_MS = 2_000L
const val CONNECT_TIME_MS = 1_500L
const val WRITE_TIME_MS = 50L
const val MOVE_TIME_MS = 5_000L // the firmware ends each move by time
const val STOP_TIME_MS = 500L // no arm commands until 0.5 s after STOP (contract §6.2)

// A pretend ESP32 that follows the contract, to build and test the app without Bluetooth.
// scope runs the arm's task in the background, like the FreeRTOS task in the firmware.
class FakeRobotLink(private val scope: CoroutineScope) : RobotLink {

    private val _isConnected = MutableStateFlow(false)
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    // EVT: the notifications wait in line until the app reads them
    private val events = Channel<ByteArray>(Channel.UNLIMITED)
    override val notifications: Flow<ByteArray> = events.receiveAsFlow()

    // The arm's queue of 10, like MAX_QUEUE_LENGTH in the firmware
    private val armQueue = Channel<ArmCommand>(MAX_PRESET_STEPS)

    // Moves in the queue plus the one in progress; 0 means the arm is idle
    private var pendingMoves = 0

    // The direction the vehicle is driving in; null when it is stopped
    private var vehicleDirection: VehicleCommand? = null

    // true for the 0.5 s after STOP in which the arm still has to wait (contract §6.2)
    private var vehicleStopping = false
    private var stopTimer: Job? = null

    // Set it to false to make the ESP32 stop answering writes (to test the 1 s limit)
    var answersWrites = true

    init {
        scope.launch { runArm() }
    }

    override suspend fun scan(): List<ScannedDevice> {
        delay(SCAN_TIME_MS)
        return listOf(ScannedDevice(name = "ESP32", address = FAKE_ADDRESS))
    }

    override suspend fun connect(address: String): Boolean {
        delay(CONNECT_TIME_MS)
        if (address != FAKE_ADDRESS) {
            return false
        }
        _isConnected.value = true
        // Agreed with the firmware: the arm state as soon as the app subscribes
        notifyArm(if (pendingMoves == 0) "idle" else "busy")
        return true
    }

    override suspend fun write(data: ByteArray): AckResult {
        if (!answersWrites) {
            awaitCancellation() // waits forever: no answer ever comes
        }
        delay(WRITE_TIME_MS)
        if (!_isConnected.value) {
            return AckResult.NO_RESPONSE
        }
        // The firmware ignores a final \r or \n (contract §5)
        val word = data.decodeToString().trimEnd('\r', '\n')
        val armCommand = ArmCommand.entries.firstOrNull { it.name == word }
        if (armCommand != null) {
            return acceptArm(armCommand)
        }
        val vehicleCommand = VehicleCommand.entries.firstOrNull { it.name == word }
        if (vehicleCommand != null) {
            return acceptVehicle(vehicleCommand)
        }
        return AckResult.UNKNOWN_COMMAND
    }

    override suspend fun disconnect() {
        _isConnected.value = false
        // Like the firmware when the app leaves (I4): the move in progress ends,
        // the ones waiting in the queue are dropped...
        while (armQueue.tryReceive().isSuccess) {
            pendingMoves--
        }
        // ...and the vehicle stops
        vehicleDirection = null
    }

    // A sensor reading: sendSensor("force", 12) notifies {"force":12}
    fun sendSensor(key: String, value: Int) {
        notify("{\"$key\":$value}")
    }

    private fun acceptArm(command: ArmCommand): AckResult {
        if (vehicleDirection != null || vehicleStopping) {
            return AckResult.ARM_VEHICLE_CONFLICT // the vehicle is moving or stopping
        }
        if (armQueue.trySend(command).isFailure) {
            return AckResult.QUEUE_FULL
        }
        pendingMoves++
        return AckResult.ACCEPTED
    }

    private fun acceptVehicle(command: VehicleCommand): AckResult {
        if (command == VehicleCommand.STOP) {
            if (vehicleDirection != null) {
                vehicleDirection = null
                vehicleStopping = true
                stopTimer?.cancel()
                stopTimer = scope.launch {
                    delay(STOP_TIME_MS)
                    vehicleStopping = false
                }
            }
            return AckResult.ACCEPTED // STOP is always accepted
        }
        if (pendingMoves > 0) {
            return AckResult.ARM_VEHICLE_CONFLICT // the arm is not idle
        }
        vehicleDirection = command
        return AckResult.ACCEPTED
    }

    // The arm's task: one move at a time, in queue order, like the firmware
    private suspend fun runArm() {
        for (command in armQueue) {
            notifyArm("busy")
            delay(MOVE_TIME_MS)
            pendingMoves--
            notifyArm("done")
            if (pendingMoves == 0) {
                notifyArm("idle")
            }
        }
    }

    private fun notifyArm(state: String) {
        notify("{\"arm\":\"$state\"}")
    }

    // Like ble_notify_status in the firmware: with no app connected, nothing is sent
    private fun notify(json: String) {
        if (_isConnected.value) {
            events.trySend(json.toByteArray())
        }
    }
}
