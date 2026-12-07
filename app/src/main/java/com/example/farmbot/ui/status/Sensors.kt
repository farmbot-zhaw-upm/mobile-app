package com.example.farmbot.ui.status

// Phase 7: how to show each sensor the ESP32 sends on EVT, by its key: {"distance": 12}.
// The keys are not agreed with the IoT team yet; these are the ones the app expects.
// A key that is not here still shows, with the key as its name and no unit.
private data class SensorInfo(val label: String, val unit: String)

private val KNOWN_SENSORS = linkedMapOf(
    "distance" to SensorInfo(label = "Distance to object", unit = "cm"),
    "force" to SensorInfo(label = "Grip force", unit = ""),
    "light" to SensorInfo(label = "Light (LDR)", unit = ""),
)

// The known sensors first, in the order above; then the others, by key
fun sensorRows(sensors: Map<String, Int>): List<StatusRow> {
    val known = KNOWN_SENSORS.mapNotNull { (key, info) ->
        val value = sensors[key] ?: return@mapNotNull null
        StatusRow(label = info.label, value = if (info.unit.isEmpty()) "$value" else "$value ${info.unit}")
    }
    val others = sensors.keys
        .filter { it !in KNOWN_SENSORS }
        .sorted()
        .map { key -> StatusRow(label = key, value = "${sensors.getValue(key)}") }
    return known + others
}
