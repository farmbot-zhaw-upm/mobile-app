package com.example.farmbot.ui.arm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.farmbot.data.ArmPosition
import com.example.farmbot.data.PresetRunner
import com.example.farmbot.data.RobotRepository
import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.protocol.JOINT_MAX_DEG
import com.example.farmbot.protocol.JOINT_MIN_DEG
import com.example.farmbot.protocol.Joint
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
    // The last command sent from this screen, as the pill shows it: "OPEN" or "Elbow 90°"
    val sent: CommandStatus<String> = CommandStatus(),
    val buttonsEnabled: Boolean = false,
    val hint: String? = null, // why the buttons are off
    // The six motor angles; null until the app knows them
    val jointAngles: Map<Joint, Int>? = null,
    val jointsEnabled: Boolean = false,
    val jointHint: String? = null, // why the motor panel is off
)

class ArmViewModel(
    private val robot: RobotRepository,
    private val presetRunner: PresetRunner,
) : ViewModel() {

    // The last command sent from this screen
    private val sent = MutableStateFlow(CommandStatus<String>())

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

    val uiState: StateFlow<ArmUiState> =
        combine(robot.position, sent, lock, robot.jointAngles) { position, sent, lock, angles ->
            // While a command waits for its answer, the buttons wait too
            val free = lock == null && sent.feedback != CommandFeedback.SENDING
            ArmUiState(
                position = position,
                sent = sent,
                buttonsEnabled = free,
                hint = lock,
                jointAngles = angles,
                jointsEnabled = free && angles != null,
                // The firmware always gets the six angles, so the app must know them first
                jointHint = if (lock == null && angles == null) "Press RESET first: the app needs the six angles" else null,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ArmUiState())

    // The moves queue up in the ESP32, so a command can be sent while the arm is still moving
    fun send(command: ArmCommand) {
        if (!uiState.value.buttonsEnabled) {
            return
        }
        sent.value = CommandStatus(command.name, CommandFeedback.SENDING)
        viewModelScope.launch {
            sent.value = robot.sendArm(command).toStatus(command.name)
        }
    }

    // Moves one motor to an angle from 0 to 180
    fun sendJoint(joint: Joint, degrees: Int) {
        if (!uiState.value.jointsEnabled || degrees !in JOINT_MIN_DEG..JOINT_MAX_DEG) {
            return
        }
        val name = "${joint.label} $degrees°"
        sent.value = CommandStatus(name, CommandFeedback.SENDING)
        viewModelScope.launch {
            sent.value = robot.sendJoint(joint, degrees).toStatus(name)
        }
    }
}
