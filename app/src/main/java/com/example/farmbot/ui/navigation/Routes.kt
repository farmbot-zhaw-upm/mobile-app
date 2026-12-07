package com.example.farmbot.ui.navigation

import com.example.farmbot.ui.presets.PRESET_ID_ARG

object Routes {
    const val CONNECT = "connect"
    const val CONNECTING = "connecting"
    const val CONNECTION_FAILED = "connection_failed"
    const val ARM = "arm"
    const val PRESETS = "presets"
    const val VEHICLE = "vehicle"
    const val STATUS = "status"

    // The editor takes the id of the preset to edit; with no id it builds a new one
    const val PRESET_EDITOR = "preset_editor?$PRESET_ID_ARG={$PRESET_ID_ARG}"

    // The four routes that show the top bar and the bottom bar
    val TABS = listOf(ARM, PRESETS, VEHICLE, STATUS)

    // The three screens before connecting
    val CONNECT_FLOW = listOf(CONNECT, CONNECTING, CONNECTION_FAILED)

    // The route to open the editor with: presetEditor(null) for a new preset
    fun presetEditor(presetId: String?): String =
        if (presetId == null) "preset_editor" else "preset_editor?$PRESET_ID_ARG=$presetId"
}
