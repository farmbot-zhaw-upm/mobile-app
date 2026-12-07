package com.example.farmbot.ui.connect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.farmbot.data.RobotRepository
import com.example.farmbot.link.BleRobotLink
import com.example.farmbot.link.BluetoothProblem
import com.example.farmbot.link.ScannedDevice
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Where the user is in getting connected. FarmBotApp shows the screen that matches it.
enum class ConnectStep { CHOOSING, CONNECTING, FAILED, CONNECTED }

// Everything screens 1, 2 and 3 show
data class ConnectUiState(
    val devices: List<ScannedDevice> = emptyList(),
    val isScanning: Boolean = false,
    val problem: BluetoothProblem? = null,
    val selectedDevice: ScannedDevice? = null,
    val step: ConnectStep = ConnectStep.CHOOSING,
)

// One ViewModel for the three connection screens and the Disconnect button of the top bar.
// It belongs to the Activity, not to one screen, because it outlives all of them.
class ConnectionViewModel(
    private val robot: RobotRepository,
    private val bluetooth: BleRobotLink,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        // If the app reopens while still connected, it goes straight to the tabs
        ConnectUiState(step = if (robot.isConnected.value) ConnectStep.CONNECTED else ConnectStep.CHOOSING),
    )
    val uiState: StateFlow<ConnectUiState> = _uiState.asStateFlow()

    // Messages for the snackbar, from anywhere in the app
    val messages: Flow<String> = robot.messages

    private var connectJob: Job? = null

    init {
        // A connection that drops takes the app back to the list (the repository tells the user why)
        viewModelScope.launch {
            var wasConnected = robot.isConnected.value
            robot.isConnected.collect { connected ->
                if (wasConnected && !connected && _uiState.value.step == ConnectStep.CONNECTED) {
                    _uiState.update { it.copy(step = ConnectStep.CHOOSING) }
                }
                wasConnected = connected
            }
        }
    }

    fun requiredPermissions(): Array<String> = bluetooth.requiredPermissions()

    fun needsPermissions(): Boolean = bluetooth.problem() == BluetoothProblem.NO_PERMISSION

    fun scan() {
        if (_uiState.value.isScanning) {
            return
        }
        _uiState.update { it.copy(isScanning = true, problem = bluetooth.problem()) }
        viewModelScope.launch {
            val devices = robot.scan()
            _uiState.update { it.copy(devices = devices, isScanning = false, problem = bluetooth.problem()) }
        }
    }

    fun connect(device: ScannedDevice) {
        if (_uiState.value.step == ConnectStep.CONNECTING) {
            return
        }
        _uiState.update { it.copy(selectedDevice = device, step = ConnectStep.CONNECTING) }
        connectJob = viewModelScope.launch {
            val connected = robot.connect(device.address, device.name)
            _uiState.update { it.copy(step = if (connected) ConnectStep.CONNECTED else ConnectStep.FAILED) }
        }
    }

    fun retry() {
        _uiState.value.selectedDevice?.let { device -> connect(device) }
    }

    fun cancelConnect() {
        connectJob?.cancel()
        // In case the connection was made just before the tap
        robot.disconnectInBackground()
        _uiState.update { it.copy(step = ConnectStep.CHOOSING) }
    }

    fun backToList() {
        _uiState.update { it.copy(step = ConnectStep.CHOOSING) }
    }

    // The Disconnect button of the top bar
    fun disconnect() {
        robot.disconnectInBackground()
        _uiState.update { it.copy(step = ConnectStep.CHOOSING) }
    }

    // The Activity is closing for good (Back on the Arm tab): the app lets go of the robot
    override fun onCleared() {
        robot.disconnectInBackground()
    }
}
