package com.example.farmbot.data

import com.example.farmbot.protocol.ArmCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Keeps the text in a variable instead of SharedPreferences
class MemoryPresetStorage(var text: String? = null) : PresetStorage {
    override fun load(): String? = text

    override fun save(text: String) {
        this.text = text
    }
}

class PresetRepositoryTest {

    private val wave = Preset(id = "wave", name = "Wave", steps = listOf(ArmCommand.OPEN, ArmCommand.CLOSE))

    @Test
    fun theFirstTimeThereAreTheTwoOfTheMockup() {
        val repository = PresetRepository(MemoryPresetStorage())
        assertEquals(DEFAULT_PRESETS, repository.presets.value)
    }

    @Test
    fun aNewPresetGoesAtTheEndAndIsKept() {
        val storage = MemoryPresetStorage()
        PresetRepository(storage).save(wave)
        // A new repository, like when the app opens again
        assertEquals(DEFAULT_PRESETS + wave, PresetRepository(storage).presets.value)
    }

    @Test
    fun anEditedPresetKeepsItsPlace() {
        val repository = PresetRepository(MemoryPresetStorage())
        repository.save(DEFAULT_PRESETS[0].copy(name = "Grab"))
        assertEquals("Grab", repository.presets.value[0].name)
        assertEquals(2, repository.presets.value.size)
    }

    @Test
    fun deletingThemAllLeavesNone() {
        val storage = MemoryPresetStorage()
        val repository = PresetRepository(storage)
        DEFAULT_PRESETS.forEach { repository.delete(it.id) }
        assertTrue(PresetRepository(storage).presets.value.isEmpty())
    }

    @Test
    fun jsonGoesAndComesBack() {
        val presets = DEFAULT_PRESETS + wave
        assertEquals(presets, presetsFromJson(presetsToJson(presets)))
    }

    @Test
    fun textThatIsNotAListGivesNull() {
        assertNull(presetsFromJson("not json"))
        assertNull(presetsFromJson("""{"id":"x"}"""))
    }

    @Test
    fun unknownStepsAreLeftOut() {
        val text = """[{"id":"x","name":"X","steps":["OPEN","JUMP","CLOSE"]},{"name":"no id"}]"""
        assertEquals(listOf(Preset("x", "X", listOf(ArmCommand.OPEN, ArmCommand.CLOSE))), presetsFromJson(text))
    }

    @Test
    fun brokenTextGivesTheDefaults() {
        assertEquals(DEFAULT_PRESETS, PresetRepository(MemoryPresetStorage("garbage")).presets.value)
    }
}
