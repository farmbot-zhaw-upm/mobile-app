package com.example.farmbot.data

import com.example.farmbot.protocol.ArmCommand

data class Preset(
    val id: String,
    val name: String,
    val steps: List<ArmCommand>,
)