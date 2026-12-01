package com.example.farmbot.ui.navigation

object Routes {
    const val CONNECT = "connect"
    const val CONNECTING = "connecting"
    const val CONNECTION_FAILED = "connection_failed"
    const val ARM = "arm"
    const val PRESETS = "presets"
    const val PRESET_EDITOR = "preset_editor"
    const val VEHICLE = "vehicle"
    const val STATUS = "status"

    val TABS = listOf(ARM, PRESETS, VEHICLE, STATUS)
}