package com.example.farmbot.ui.presets

import androidx.lifecycle.SavedStateHandle
import com.example.farmbot.data.DEFAULT_PRESETS
import com.example.farmbot.data.MemoryPresetStorage
import com.example.farmbot.data.PresetRepository
import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.protocol.MAX_PRESET_STEPS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetEditorViewModelTest {

    private val presets = PresetRepository(MemoryPresetStorage())

    @Test
    fun aNewPresetIsSavedAtTheEnd() {
        val editor = PresetEditorViewModel(SavedStateHandle(), presets)
        assertTrue(editor.uiState.value.isNew)
        editor.changeName("Wave")
        editor.addStep(ArmCommand.OPEN)
        editor.addStep(ArmCommand.CLOSE)
        assertTrue(editor.save())
        assertEquals("Wave", presets.presets.value.last().name)
        assertEquals(DEFAULT_PRESETS.size + 1, presets.presets.value.size)
    }

    @Test
    fun editingKeepsTheId() {
        val release = DEFAULT_PRESETS[1]
        val editor = PresetEditorViewModel(SavedStateHandle(mapOf(PRESET_ID_ARG to release.id)), presets)
        assertEquals("Release", editor.uiState.value.name)
        editor.moveStep(from = 0, to = 2)
        assertTrue(editor.save())
        assertEquals(
            listOf(ArmCommand.OPEN, ArmCommand.MOVE_UP, ArmCommand.PRESS_DOWN),
            presets.find(release.id)?.steps,
        )
    }

    @Test
    fun noMoreThanTenSteps() {
        val editor = PresetEditorViewModel(SavedStateHandle(), presets)
        repeat(MAX_PRESET_STEPS + 2) { editor.addStep(ArmCommand.OPEN) }
        assertEquals(MAX_PRESET_STEPS, editor.uiState.value.steps.size)
        assertFalse(editor.uiState.value.canAddStep)
    }

    @Test
    fun itNeedsANameAndOneStep() {
        val editor = PresetEditorViewModel(SavedStateHandle(), presets)
        editor.changeName("   ")
        editor.addStep(ArmCommand.OPEN)
        assertFalse(editor.save())
        editor.changeName("Grab")
        editor.removeStep(0)
        assertFalse(editor.save())
    }
}
