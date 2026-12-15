package com.example.farmbot.ui.status

// Phase 7: how to show each value the ESP32 sends on STATUS, by its key: {"battery": 80}.
// battery and picked come from the firmware of December 2026; the others are expected later.
// A key that is not here still shows, with the key as its name and no unit.
// (The six motor angles do not show here: the Arm tab shows them.)
private data class SensorInfo(val label: String, val unit: String, val yesNo: Boolean = false)

private val KNOWN_SENSORS = linkedMapOf(
    "battery" to SensorInfo(label = "Battery", unit = "%"),
    "picked" to SensorInfo(label = "Object in gripper", unit = "", yesNo = true),
    "distance" to SensorInfo(label = "Distance to object", unit = "cm"),
    "force" to SensorInfo(label = "Grip force", unit = ""),
    "light" to SensorInfo(label = "Light (LDR)", unit = ""),
)

// The known sensors first, in the order above; then the others, by key
fun sensorRows(sensors: Map<String, Int>): List<StatusRow> {
    val known = KNOWN_SENSORS.mapNotNull { (key, info) ->
        val value = sensors[key] ?: return@mapNotNull null
        val text = when {
            info.yesNo -> if (value != 0) "Yes" else "No"
            info.unit.isEmpty() -> "$value"
            else -> "$value ${info.unit}"
        }
        StatusRow(label = info.label, value = text)
    }
    val others = sensors.keys
        .filter { it !in KNOWN_SENSORS }
        .sorted()
        .map { key -> StatusRow(label = key, value = "${sensors.getValue(key)}") }
    return known + others
}
