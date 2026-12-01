package com.example.farmbot.protocol

enum class ArmCommand { OPEN, CLOSE, PRESS_DOWN, MOVE_UP, RESET }

enum class VehicleCommand { FORWARD, BACKWARD, TURN_LEFT, TURN_RIGHT, STOP }

const val MAX_PRESET_STEPS = 10
