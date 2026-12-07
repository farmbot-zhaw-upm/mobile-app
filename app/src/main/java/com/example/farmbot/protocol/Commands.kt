package com.example.farmbot.protocol

enum class ArmCommand { OPEN, CLOSE, PRESS_DOWN, MOVE_UP, RESET }

enum class VehicleCommand { FORWARD, BACKWARD, TURN_LEFT, TURN_RIGHT, STOP }

const val MAX_PRESET_STEPS = 10

// The bytes written to CMD: the command word in ASCII (contract §5)
fun ArmCommand.toBytes(): ByteArray = name.toByteArray(Charsets.US_ASCII)

fun VehicleCommand.toBytes(): ByteArray = name.toByteArray(Charsets.US_ASCII)
