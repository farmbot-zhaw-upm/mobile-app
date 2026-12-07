package com.example.farmbot.ui.arm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.farmbot.data.ArmPosition
import com.example.farmbot.data.PresetRunner
import com.example.farmbot.data.RobotRepository
import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.ui.common.CommandFeedback
import com.example.farmbot.ui.common.CommandStatus
import com.example.farmbot.ui.common.toStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Everything the Arm screen shows
data class ArmUiState(
    val position: ArmPosition = ArmPosition(),
    val sent: CommandStatus<ArmCommand> = CommandStatus(),
    val buttonsEnabled: Boolean = false,
    val hint: String? = null, // why the buttons are off
)

class ArmViewModel(
    private val robot: RobotRepository,
    private val presetRunner: PresetRunner,
) : ViewModel() {

    // The last command sent from this screen
    private val sent = MutableStateFlow(CommandStatus<ArmCommand>())

    // Why the arm cannot take commands now; null if it can
    private val lock = combine(
        robot.isConnected,
        robot.activeDirection,
        robot.vehicleStopping,
        presetRunner.running,
    ) { connected, direction, stopping, preset ->
        when {
            !connected -> "Not connected"
            // The ESP32 would answer 0x81 (contract §6.2)
            direction != null -> "Stop the vehicle to use the arm"
            stopping -> "Waiting for the vehicle to stop…"
            preset != null -> "Running ${preset.name}…"
            else -> null
        }
    }

    val uiState: StateFlow<ArmUiState> = combine(robot.position, sent, lock) { position, sent, lock ->
        ArmUiState(
            position = position,
            sent = sent,
            // While a command waits for its answer, the buttons wait too
            buttonsEnabled = lock == null && sent.feedback != CommandFeedback.SENDING,
            hint = lock,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ArmUiState())

    // The moves queue up in the ESP32, so a command can be sent while the arm is still moving
    fun send(command: ArmCommand) {
        if (!uiState.value.buttonsEnabled) {
            return
        }
        sent.value = CommandStatus(command, CommandFeedback.SENDING)
        viewModelScope.launch {
            sent.value = robot.sendArm(command).toStatus(command)
        }
    }
}
