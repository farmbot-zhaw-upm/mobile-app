package com.example.farmbot.link

import com.example.farmbot.protocol.AckResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn

// Name of the pretend ESP32 in the list of the Connect screen
const val SIMULATED_NAME = "Simulated ESP32"

// The real robot over Bluetooth plus the pretend ESP32, so the app also works without hardware
// (in the emulator, or before the firmware is ready). The scan lists both; connect() picks one.
class CombinedRobotLink(
    private val real: RobotLink,
    private val simulated: FakeRobotLink,
    scope: CoroutineScope,
) : RobotLink {

    // The link of the robot the app connected to last
    private var active: RobotLink = real

    override val isConnected: StateFlow<Boolean> =
        combine(real.isConnected, simulated.isConnected) { realOn, simulatedOn -> realOn || simulatedOn }
            .stateIn(scope, SharingStarted.Eagerly, false)

    // Only the active link sends anything, so both can go into one flow
    override val notifications: Flow<ByteArray> = merge(real.notifications, simulated.notifications)

    // Both scans run at the same time
    override suspend fun scan(): List<ScannedDevice> = coroutineScope {
        val realDevices = async { real.scan() }
        val simulatedDevices = simulated.scan().map { it.copy(name = SIMULATED_NAME) }
        simulatedDevices + realDevices.await()
    }

    override suspend fun connect(address: String): Boolean {
        active = if (address == FAKE_ADDRESS) simulated else real
        return active.connect(address)
    }

    override suspend fun write(data: ByteArray): AckResult = active.write(data)

    override suspend fun disconnect() {
        active.disconnect()
    }
}
