package com.example.farmbot.ui.vehicle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.farmbot.data.PresetRunner
import com.example.farmbot.data.RobotRepository
import com.example.farmbot.protocol.VehicleCommand
import com.example.farmbot.ui.common.CommandFeedback
import com.example.farmbot.ui.common.CommandStatus
import com.example.farmbot.ui.common.toStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Everything the Vehicle screen shows
data class VehicleUiState(
    val activeDirection: VehicleCommand? = null,
    val sent: CommandStatus<VehicleCommand> = CommandStatus(),
    val directionsEnabled: Boolean = false,
    val hint: String? = null, // why the directions are off
)

// UC1: one tap per direction; the ESP32 keeps the vehicle going until another direction or STOP
class VehicleViewModel(
    private val robot: RobotRepository,
    private val presetRunner: PresetRunner,
) : ViewModel() {

    // The last command sent from this screen
    private val sent = MutableStateFlow(CommandStatus<VehicleCommand>())

    // Counts the taps, so that the answer of an older tap does not overwrite a newer one
    // (STOP can be tapped while a direction is still waiting for its answer)
    private var tapCount = 0

    // Why the directions cannot be used now; null if they can
    private val lock = combine(robot.isConnected, robot.armBusy, presetRunner.running) { connected, armBusy, preset ->
        when {
            !connected -> "Not connected"
            preset != null -> "Running ${preset.name}…"
            // The ESP32 would answer 0x81 (contract §6.2)
            armBusy -> "The arm is moving: the directions come back when it ends"
            else -> null
        }
    }

    val uiState: StateFlow<VehicleUiState> =
        combine(robot.activeDirection, sent, lock) { direction, sent, lock ->
            VehicleUiState(
                activeDirection = direction,
                sent = sent,
                directionsEnabled = lock == null && sent.feedback != CommandFeedback.SENDING,
                hint = lock,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VehicleUiState())

    // Another direction is sent straight away, with no STOP in between.
    // The direction that is already active sends nothing.
    fun drive(direction: VehicleCommand) {
        val state = uiState.value
        if (!state.directionsEnabled || direction == state.activeDirection || direction == VehicleCommand.STOP) {
            return
        }
        send(direction)
    }

    // STOP is never off
    fun stop() {
        send(VehicleCommand.STOP)
    }

    private fun send(command: VehicleCommand) {
        tapCount++
        val tap = tapCount
        sent.value = CommandStatus(command, CommandFeedback.SENDING)
        viewModelScope.launch {
            val status = robot.sendVehicle(command).toStatus(command)
            if (tap == tapCount) {
                sent.value = status
            }
        }
    }
}
