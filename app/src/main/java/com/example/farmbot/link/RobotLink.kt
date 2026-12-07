package com.example.farmbot.link

import com.example.farmbot.protocol.AckResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

// A robot found by the scan
data class ScannedDevice(val name: String, val address: String)

// What the app needs from the ESP32. In phase 2 a pretend ESP32 answers; in phase 4, Bluetooth.
interface RobotLink {
    // true while there is a connection
    val isConnected: StateFlow<Boolean>

    // Each EVT notification as it arrives, still as bytes
    val notifications: Flow<ByteArray>

    // Looks for robots for a while and returns the ones it found
    suspend fun scan(): List<ScannedDevice>

    // true if the connection worked
    suspend fun connect(address: String): Boolean

    // Writes one command on CMD and waits for the ESP32's answer
    suspend fun write(data: ByteArray): AckResult

    suspend fun disconnect()
}
