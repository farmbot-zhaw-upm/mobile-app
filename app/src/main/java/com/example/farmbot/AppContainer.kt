package com.example.farmbot

import android.content.Context
import android.content.pm.ApplicationInfo
import com.example.farmbot.data.PresetRepository
import com.example.farmbot.data.PresetRunner
import com.example.farmbot.data.PresetStorage
import com.example.farmbot.data.RobotRepository
import com.example.farmbot.link.BleRobotLink
import com.example.farmbot.link.CombinedRobotLink
import com.example.farmbot.link.FakeRobotLink
import com.example.farmbot.link.RobotLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

// Builds each piece of the app once and hands the same one to every screen (11A).
class AppContainer(context: Context) {

    // For work that must outlive a screen: listening to the ESP32, running a preset.
    // On the main thread, like the ViewModels, so the repository is only changed from one thread.
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Bluetooth; the Connect screen also asks it for permissions and problems
    val bluetooth = BleRobotLink(context)

    // Only the real ESP32 now. Set it to true to list the pretend ESP32 again, for a demo without hardware.
    // It only works in debug builds (the ones IntelliJ installs).
    private val showSimulatedEsp32 = false

    private val isDebugBuild = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private val link: RobotLink =
        if (showSimulatedEsp32 && isDebugBuild) {
            CombinedRobotLink(bluetooth, FakeRobotLink(appScope), appScope)
        } else {
            bluetooth
        }

    val robotRepository = RobotRepository(link, appScope)

    val presetRepository = PresetRepository(SharedPreferencesPresetStorage(context))

    val presetRunner = PresetRunner(robotRepository, appScope)
}

// The presets as one text in SharedPreferences (13B)
private class SharedPreferencesPresetStorage(context: Context) : PresetStorage {
    private val preferences = context.getSharedPreferences("presets", Context.MODE_PRIVATE)

    override fun load(): String? = preferences.getString(KEY, null)

    override fun save(text: String) {
        preferences.edit().putString(KEY, text).apply()
    }

    private companion object {
        const val KEY = "presets_json"
    }
}
