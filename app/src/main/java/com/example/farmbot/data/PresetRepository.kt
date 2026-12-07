package com.example.farmbot.data

import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.protocol.MAX_PRESET_STEPS
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.util.UUID

// Where the presets are kept as text. On the phone, SharedPreferences (13B); in the tests, a variable.
interface PresetStorage {
    // null if nothing was ever saved
    fun load(): String?

    fun save(text: String)
}

// The saved presets. Each change is written at once, so nothing is lost if the app closes.
class PresetRepository(private val storage: PresetStorage) {

    private val _presets = MutableStateFlow(storage.load()?.let { presetsFromJson(it) } ?: DEFAULT_PRESETS)
    val presets: StateFlow<List<Preset>> = _presets.asStateFlow()

    fun find(id: String): Preset? = _presets.value.firstOrNull { it.id == id }

    // Changes the preset with the same id, or adds it at the end if it is new
    fun save(preset: Preset) {
        val current = _presets.value
        val updated = if (current.any { it.id == preset.id }) {
            current.map { if (it.id == preset.id) preset else it }
        } else {
            current + preset
        }
        store(updated)
    }

    fun delete(id: String) {
        store(_presets.value.filter { it.id != id })
    }

    fun newId(): String = UUID.randomUUID().toString()

    private fun store(presets: List<Preset>) {
        _presets.value = presets
        storage.save(presetsToJson(presets))
    }
}

// The two presets of the mockup, there the first time the app opens
val DEFAULT_PRESETS = listOf(
    Preset(
        id = "default-pick-up",
        name = "Pick_Up",
        steps = listOf(ArmCommand.OPEN, ArmCommand.PRESS_DOWN, ArmCommand.CLOSE, ArmCommand.MOVE_UP),
    ),
    Preset(
        id = "default-release",
        name = "Release",
        steps = listOf(ArmCommand.PRESS_DOWN, ArmCommand.OPEN, ArmCommand.MOVE_UP),
    ),
)

// [{"id":"…","name":"Pick_Up","steps":["OPEN","PRESS_DOWN"]}, …]
fun presetsToJson(presets: List<Preset>): String = buildJsonArray {
    for (preset in presets) {
        addJsonObject {
            put("id", preset.id)
            put("name", preset.name)
            putJsonArray("steps") {
                for (step in preset.steps) {
                    add(step.name)
                }
            }
        }
    }
}.toString()

// Reads what presetsToJson wrote. Text that is not a list gives null;
// a preset without id or name, or a step the app does not know, is left out.
fun presetsFromJson(text: String): List<Preset>? {
    val list = try {
        Json.parseToJsonElement(text).jsonArray
    } catch (e: IllegalArgumentException) {
        return null // not JSON, or JSON but not a list
    }
    return list.mapNotNull { element ->
        val fields = element as? JsonObject ?: return@mapNotNull null
        val id = (fields["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
        val name = (fields["name"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
        val steps = (fields["steps"] as? JsonArray).orEmpty()
            .mapNotNull { step ->
                val word = (step as? JsonPrimitive)?.contentOrNull
                ArmCommand.entries.firstOrNull { it.name == word }
            }
            .take(MAX_PRESET_STEPS)
        Preset(id = id, name = name, steps = steps)
    }
}
