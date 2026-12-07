package com.example.farmbot.ui.presets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.example.farmbot.data.Preset
import com.example.farmbot.data.PresetRepository
import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.protocol.MAX_PRESET_STEPS
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Everything the editor shows
data class PresetEditorUiState(
    val isNew: Boolean = true,
    val name: String = "",
    val steps: List<ArmCommand> = emptyList(),
) {
    val canAddStep: Boolean get() = steps.size < MAX_PRESET_STEPS
    val canSave: Boolean get() = name.isNotBlank() && steps.isNotEmpty()
}

// The longest name; longer ones do not fit in the tile
const val MAX_PRESET_NAME_LENGTH = 20

// Screen 6. The route carries the id of the preset to edit, or nothing for a new one.
class PresetEditorViewModel(
    savedStateHandle: SavedStateHandle,
    private val presetRepository: PresetRepository,
) : ViewModel() {

    // The preset being edited; null for a new one
    private val original: Preset? =
        savedStateHandle.get<String>(PRESET_ID_ARG)?.let { id -> presetRepository.find(id) }

    private val _uiState = MutableStateFlow(
        PresetEditorUiState(
            isNew = original == null,
            name = original?.name ?: "",
            steps = original?.steps ?: emptyList(),
        ),
    )
    val uiState: StateFlow<PresetEditorUiState> = _uiState.asStateFlow()

    fun changeName(name: String) {
        _uiState.value = _uiState.value.copy(name = name.take(MAX_PRESET_NAME_LENGTH))
    }

    fun addStep(command: ArmCommand) {
        val state = _uiState.value
        if (state.canAddStep) {
            _uiState.value = state.copy(steps = state.steps + command)
        }
    }

    fun removeStep(index: Int) {
        val state = _uiState.value
        _uiState.value = state.copy(steps = state.steps.filterIndexed { i, _ -> i != index })
    }

    fun moveStep(from: Int, to: Int) {
        val steps = _uiState.value.steps.toMutableList()
        if (from !in steps.indices || to !in steps.indices) {
            return
        }
        val moved = steps.removeAt(from)
        steps.add(to, moved)
        _uiState.value = _uiState.value.copy(steps = steps)
    }

    // true if it was saved; the screen then goes back
    fun save(): Boolean {
        val state = _uiState.value
        if (!state.canSave) {
            return false
        }
        presetRepository.save(
            Preset(
                id = original?.id ?: presetRepository.newId(),
                name = state.name.trim(),
                steps = state.steps,
            ),
        )
        return true
    }
}

// Name of the argument in the route: preset_editor?presetId=…
const val PRESET_ID_ARG = "presetId"
