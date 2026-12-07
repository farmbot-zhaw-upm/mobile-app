package com.example.farmbot.ui.common

import com.example.farmbot.data.reason
import com.example.farmbot.protocol.AckResult

enum class CommandFeedback { NONE, SENDING, CONFIRMED, REJECTED, NO_RESPONSE }

// What the pill shows: the last command, how it went and, if it failed, why
data class CommandStatus<T>(
    val command: T? = null,
    val feedback: CommandFeedback = CommandFeedback.NONE,
    val detail: String? = null,
)

fun AckResult.toFeedback(): CommandFeedback = when (this) {
    AckResult.ACCEPTED -> CommandFeedback.CONFIRMED
    AckResult.NO_RESPONSE -> CommandFeedback.NO_RESPONSE
    AckResult.QUEUE_FULL, AckResult.UNKNOWN_COMMAND, AckResult.ARM_VEHICLE_CONFLICT -> CommandFeedback.REJECTED
}

// The pill for the answer of the ESP32 to command
fun <T> AckResult.toStatus(command: T): CommandStatus<T> = CommandStatus(
    command = command,
    feedback = toFeedback(),
    detail = if (this == AckResult.ACCEPTED) null else reason(),
)
