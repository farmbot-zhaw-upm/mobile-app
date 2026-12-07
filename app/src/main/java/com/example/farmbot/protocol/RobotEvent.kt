package com.example.farmbot.protocol

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

// The arm states the ESP32 notifies on EVT
enum class ArmState { BUSY, DONE, IDLE }

// One piece of news from the ESP32, already read from its JSON
sealed interface RobotEvent {
    // {"arm":"busy"}, {"arm":"done"} or {"arm":"idle"}
    data class Arm(val state: ArmState) : RobotEvent

    // Any other key with a whole number, for example {"force":12}
    data class Sensor(val key: String, val value: Int) : RobotEvent
}

// "busy", "done" or "idle"; anything else gives null
private fun readArm(value: JsonElement): RobotEvent? {
    val text = (value as? JsonPrimitive)?.contentOrNull ?: return null
    val state = ArmState.entries.firstOrNull { it.name.lowercase() == text } ?: return null
    return RobotEvent.Arm(state)
}

// A whole number; anything else gives null
private fun readSensor(key: String, value: JsonElement): RobotEvent? {
    val number = (value as? JsonPrimitive)?.intOrNull ?: return null
    return RobotEvent.Sensor(key, number)
}

// The key of the arm state in the EVT notifications: {"arm":"busy"}
private const val ARM_KEY = "arm"

// Reads one EVT notification. Whatever it does not understand is left out,
// so a new key or a broken message never crashes the app.
fun parseEvent(bytes: ByteArray): List<RobotEvent> {
    // The firmware of December 2026 answers a read of STATUS with plain text: IDLE
    val plain = ArmState.entries.firstOrNull { it.name == bytes.decodeToString().trim().uppercase() }
    if (plain != null) {
        return listOf(RobotEvent.Arm(plain))
    }
    val element = try {
        Json.parseToJsonElement(bytes.decodeToString())
    } catch (e: SerializationException) {
        return emptyList() // not JSON at all
    }
    val fields = element as? JsonObject ?: return emptyList() // JSON, but not { ... }

    val events = mutableListOf<RobotEvent>()
    for ((key, value) in fields) {
        val event = if (key == ARM_KEY) readArm(value) else readSensor(key, value)
        if (event != null) {
            events.add(event)
        }
    }
    return events
}
