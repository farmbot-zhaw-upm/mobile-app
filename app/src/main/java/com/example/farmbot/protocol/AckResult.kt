package com.example.farmbot.protocol

// The ESP32's answer to one write on CMD (contract §7.1).
// attCode is the code of the Bluetooth write response; null when nothing came back.
enum class AckResult(val attCode: Int?) {
    ACCEPTED(0x00),
    QUEUE_FULL(0x11),
    UNKNOWN_COMMAND(0x80),
    ARM_VEHICLE_CONFLICT(0x81),
    NO_RESPONSE(null);

    companion object {
        // Phase 4: turns the code of a Bluetooth write response into an AckResult.
        // A code the contract does not list gives null.
        fun fromAttCode(code: Int): AckResult? = entries.firstOrNull { it.attCode == code }
    }
}
