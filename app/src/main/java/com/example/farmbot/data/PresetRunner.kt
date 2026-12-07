package com.example.farmbot.data

import com.example.farmbot.protocol.AckResult
import com.example.farmbot.protocol.ArmState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Runs a preset: sends each step after the ESP32 confirms the previous one, then waits for idle (§8).
// It lives in the app's scope, so the preset goes on when the user changes tab.
class PresetRunner(private val robot: RobotRepository, private val scope: CoroutineScope) {

    // The preset that is running; null when none is
    private val _running = MutableStateFlow<Preset?>(null)
    val running: StateFlow<Preset?> = _running.asStateFlow()

    // Text for "Last preset run" on the Presets screen
    private val _lastRun = MutableStateFlow<String?>(null)
    val lastRun: StateFlow<String?> = _lastRun.asStateFlow()

    fun run(preset: Preset) {
        if (_running.value != null || preset.steps.isEmpty()) {
            return
        }
        _running.value = preset
        scope.launch {
            try {
                _lastRun.value = runSteps(preset)
            } finally {
                _running.value = null
            }
        }
    }

    // Returns what "Last preset run" shows when the preset ends
    private suspend fun runSteps(preset: Preset): String {
        for ((index, step) in preset.steps.withIndex()) {
            val result = robot.sendArm(step)
            if (result != AckResult.ACCEPTED) {
                if (robot.isConnected.value) {
                    robot.showMessage("${preset.name} stopped at step ${index + 1} (${step.name}): ${result.reason()}")
                }
                return "${preset.name} (stopped)"
            }
        }
        // Every step is in the arm's queue: waits until the arm has done them all
        robot.armBusy.first { busy -> !busy }
        return when {
            !robot.isConnected.value -> "${preset.name} (stopped)"
            robot.armState.value == ArmState.IDLE -> preset.name
            else -> "${preset.name} (end not confirmed)" // the repository already told the user
        }
    }
}
