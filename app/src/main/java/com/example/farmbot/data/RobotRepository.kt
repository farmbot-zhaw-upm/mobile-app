package com.example.farmbot.data

import com.example.farmbot.link.MOVE_TIME_MS
import com.example.farmbot.link.RobotLink
import com.example.farmbot.link.STOP_TIME_MS
import com.example.farmbot.link.ScannedDevice
import com.example.farmbot.protocol.AckResult
import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.protocol.ArmState
import com.example.farmbot.protocol.RobotEvent
import com.example.farmbot.protocol.VehicleCommand
import com.example.farmbot.protocol.parseEvent
import com.example.farmbot.protocol.toBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// The only class that talks to RobotLink. It keeps what several screens share:
// the arm state and position, the direction of the vehicle and the sensor values.
// Everything here runs on the main thread, so two coroutines never change it at the same time.
class RobotRepository(private val link: RobotLink, private val scope: CoroutineScope) {

    val isConnected: StateFlow<Boolean> = link.isConnected

    // Name of the robot the app is connected to; null when there is none
    private val _deviceName = MutableStateFlow<String?>(null)
    val deviceName: StateFlow<String?> = _deviceName.asStateFlow()

    // null until the ESP32 says it
    private val _armState = MutableStateFlow<ArmState?>(null)
    val armState: StateFlow<ArmState?> = _armState.asStateFlow()

    // true while the arm has moves to end: the ones the ESP32 accepted and has not finished yet
    private val _armBusy = MutableStateFlow(false)
    val armBusy: StateFlow<Boolean> = _armBusy.asStateFlow()

    // Arm and gripper, worked out from the moves that ended (P5)
    private val _position = MutableStateFlow(ArmPosition())
    val position: StateFlow<ArmPosition> = _position.asStateFlow()

    // The direction the vehicle is driving in; null when it is stopped
    private val _activeDirection = MutableStateFlow<VehicleCommand?>(null)
    val activeDirection: StateFlow<VehicleCommand?> = _activeDirection.asStateFlow()

    // true for the 0.5 s after STOP, while the ESP32 still rejects arm commands (contract §6.2)
    private val _vehicleStopping = MutableStateFlow(false)
    val vehicleStopping: StateFlow<Boolean> = _vehicleStopping.asStateFlow()

    // The last command the ESP32 accepted, arm or vehicle
    private val _lastCommand = MutableStateFlow<String?>(null)
    val lastCommand: StateFlow<String?> = _lastCommand.asStateFlow()

    // The last value of each sensor, by key: {"force": 12}
    private val _sensors = MutableStateFlow<Map<String, Int>>(emptyMap())
    val sensors: StateFlow<Map<String, Int>> = _sensors.asStateFlow()

    // Short texts for the user. They wait in line until a screen shows them.
    private val _messages = Channel<String>(Channel.UNLIMITED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    // Arm moves the ESP32 accepted and has not ended yet, oldest first
    private val pendingMoves = ArrayDeque<ArmCommand>()

    // Ends the wait if the ESP32 never says that the arm finished
    private var watchdog: Job? = null

    // Ends the 0.5 s after STOP
    private var stopTimer: Job? = null

    // true after the user taps Disconnect, so that it is not reported as a lost connection
    private var userDisconnected = false

    // true once the ESP32 has said "busy" or "done" in this connection.
    // The firmware of December 2026 never does: then the app counts 5 s per move.
    private var reportsMoves = false

    // So that the message about counting by time shows only once per connection
    private var toldTimeMode = false

    init {
        // Listens to the ESP32 for as long as the repository exists
        scope.launch {
            link.notifications.collect { bytes ->
                for (event in parseEvent(bytes)) {
                    handle(event)
                }
            }
        }
        // Notices when the connection drops without the user asking
        scope.launch {
            var wasConnected = link.isConnected.value
            link.isConnected.collect { connected ->
                if (wasConnected && !connected) {
                    clearState()
                    if (!userDisconnected) {
                        showMessage("Connection lost")
                    }
                }
                wasConnected = connected
            }
        }
    }

    suspend fun scan(): List<ScannedDevice> = link.scan()

    // name is only kept to show it on Status
    suspend fun connect(address: String, name: String? = null): Boolean {
        userDisconnected = false
        clearState()
        val connected = link.connect(address)
        if (connected) {
            _deviceName.value = name
        }
        return connected
    }

    suspend fun disconnect() {
        userDisconnected = true
        // The firmware stops the vehicle when the app leaves (I4), but saying it costs nothing
        if (_activeDirection.value != null) {
            sendVehicle(VehicleCommand.STOP)
        }
        link.disconnect()
        clearState()
    }

    // For callers that cannot wait: a button, or a screen that is closing for good
    fun disconnectInBackground() {
        scope.launch { disconnect() }
    }

    suspend fun sendArm(command: ArmCommand): AckResult {
        val result = write(command.toBytes())
        if (result == AckResult.ACCEPTED) {
            pendingMoves.addLast(command)
            _lastCommand.value = command.name
            refreshArm()
        }
        return result
    }

    suspend fun sendVehicle(command: VehicleCommand): AckResult {
        val result = write(command.toBytes())
        if (result == AckResult.ACCEPTED) {
            _lastCommand.value = command.name
            if (command == VehicleCommand.STOP) {
                _activeDirection.value = null
                startStopWindow()
            } else {
                _activeDirection.value = command
            }
        }
        return result
    }

    // P7: when the whole app goes to the background with the vehicle moving, it stops
    fun stopVehicleIfMoving() {
        if (_activeDirection.value == null) {
            return
        }
        scope.launch {
            val result = sendVehicle(VehicleCommand.STOP)
            if (result != AckResult.ACCEPTED) {
                showMessage("Could not stop the vehicle: ${result.reason()}")
            }
        }
    }

    fun showMessage(text: String) {
        _messages.trySend(text)
    }

    // Waits for the answer for 1 s at most; after that, NO_RESPONSE
    private suspend fun write(bytes: ByteArray): AckResult =
        withTimeoutOrNull(ACK_TIMEOUT_MS) { link.write(bytes) } ?: AckResult.NO_RESPONSE

    private fun handle(event: RobotEvent) {
        when (event) {
            is RobotEvent.Arm -> handleArm(event.state)
            is RobotEvent.Sensor -> _sensors.value = _sensors.value + (event.key to event.value)
        }
    }

    private fun handleArm(state: ArmState) {
        if (state != ArmState.IDLE) {
            reportsMoves = true
        }
        _armState.value = state
        when (state) {
            ArmState.BUSY -> Unit
            ArmState.DONE -> {
                val move = pendingMoves.removeFirstOrNull()
                // A move the app did not send (from before connecting): the position is no longer known
                _position.value = if (move != null) _position.value.after(move) else ArmPosition()
            }
            ArmState.IDLE -> {
                // Every move has ended; a "done" that got lost on the way still counts
                while (pendingMoves.isNotEmpty()) {
                    _position.value = _position.value.after(pendingMoves.removeFirst())
                }
            }
        }
        refreshArm()
    }

    // The arm is busy while it has moves to end, or until the ESP32 says "idle".
    // After "done" it is still busy: the next move or "idle" comes straight after.
    private fun refreshArm() {
        val state = _armState.value
        val busy = pendingMoves.isNotEmpty() || state == ArmState.BUSY || state == ArmState.DONE
        _armBusy.value = busy
        watchdog?.cancel()
        if (busy) {
            // Each move takes 5 s (contract §7.3); one more second of margin
            val moves = maxOf(pendingMoves.size, 1)
            watchdog = scope.launch {
                delay(moves * MOVE_TIME_MS + MOVE_MARGIN_MS)
                if (reportsMoves) {
                    // The ESP32 reported moves before and now says nothing: something went wrong
                    pendingMoves.clear()
                    _armState.value = null
                    _position.value = ArmPosition()
                    showMessage("The arm did not report the end of its moves")
                } else {
                    // This ESP32 never reports moves: each one counts as ended after its 5 s
                    while (pendingMoves.isNotEmpty()) {
                        _position.value = _position.value.after(pendingMoves.removeFirst())
                    }
                    _armState.value = ArmState.IDLE
                    if (!toldTimeMode) {
                        toldTimeMode = true
                        showMessage("This ESP32 does not report the arm: the app counts 5 s per move")
                    }
                }
                _armBusy.value = false
            }
        }
    }

    private fun startStopWindow() {
        _vehicleStopping.value = true
        stopTimer?.cancel()
        stopTimer = scope.launch {
            delay(STOP_TIME_MS)
            _vehicleStopping.value = false
        }
    }

    // Back to "nothing known": after disconnecting or before a new connection
    private fun clearState() {
        watchdog?.cancel()
        stopTimer?.cancel()
        pendingMoves.clear()
        _deviceName.value = null
        _armState.value = null
        _armBusy.value = false
        _position.value = ArmPosition()
        _activeDirection.value = null
        _vehicleStopping.value = false
        _lastCommand.value = null
        _sensors.value = emptyMap()
        reportsMoves = false
        toldTimeMode = false
    }
}

// The ESP32 has 1 s to answer each write (contract §7.3)
const val ACK_TIMEOUT_MS = 1_000L

// Extra time on top of 5 s per move before the app stops waiting for the arm
const val MOVE_MARGIN_MS = 1_000L

// Why the ESP32 did not take a command, in words for the user
fun AckResult.reason(): String = when (this) {
    AckResult.ACCEPTED -> "accepted"
    AckResult.QUEUE_FULL -> "the arm already has 10 moves waiting"
    AckResult.UNKNOWN_COMMAND -> "the robot did not understand the command"
    AckResult.ARM_VEHICLE_CONFLICT -> "the arm and the vehicle cannot move at the same time"
    AckResult.NO_RESPONSE -> "the robot did not answer"
}
