package com.example.farmbot.ui.presets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.farmbot.data.ArmPosition
import com.example.farmbot.data.Preset
import com.example.farmbot.data.PresetRepository
import com.example.farmbot.data.PresetRunner
import com.example.farmbot.data.RobotRepository
import com.example.farmbot.data.reason
import com.example.farmbot.protocol.AckResult
import com.example.farmbot.protocol.ArmCommand
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Everything the Presets screen shows
data class PresetsUiState(
    val presets: List<Preset> = emptyList(),
    val position: ArmPosition = ArmPosition(),
    val runningPresetId: String? = null,
    val lastPresetRun: String? = null,
    val buttonsEnabled: Boolean = false,
    val hint: String? = null, // why the presets are off
)

class PresetsViewModel(
    private val robot: RobotRepository,
    private val presetRepository: PresetRepository,
    private val presetRunner: PresetRunner,
) : ViewModel() {

    // Why a preset cannot start now; null if it can
    private val lock = combine(
        robot.isConnected,
        robot.activeDirection,
        robot.vehicleStopping,
        robot.armBusy,
    ) { connected, direction, stopping, armBusy ->
        when {
            !connected -> "Not connected"
            direction != null -> "Stop the vehicle to run a preset"
            stopping -> "Waiting for the vehicle to stop…"
            // A preset starts with the arm still, so its steps fit in the queue of 10
            armBusy -> "Wait for the arm to end its moves"
            else -> null
        }
    }

    // What the runner says, as one value
    private val run = combine(presetRunner.running, presetRunner.lastRun) { running, lastRun -> running to lastRun }

    val uiState: StateFlow<PresetsUiState> =
        combine(presetRepository.presets, robot.position, run, lock) { presets, position, (running, lastRun), lock ->
            PresetsUiState(
                presets = presets,
                position = position,
                runningPresetId = running?.id,
                lastPresetRun = if (running != null) "${running.name} (running…)" else lastRun,
                buttonsEnabled = lock == null && running == null,
                hint = if (running != null) null else lock, // "Last preset run" already says it is running
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PresetsUiState())

    fun run(preset: Preset) {
        if (uiState.value.buttonsEnabled) {
            presetRunner.run(preset)
        }
    }

    fun delete(preset: Preset) {
        presetRepository.delete(preset.id)
    }

    fun reset() {
        if (!uiState.value.buttonsEnabled) {
            return
        }
        viewModelScope.launch {
            val result = robot.sendArm(ArmCommand.RESET)
            if (result != AckResult.ACCEPTED) {
                robot.showMessage("RESET not sent: ${result.reason()}")
            }
        }
    }
}
