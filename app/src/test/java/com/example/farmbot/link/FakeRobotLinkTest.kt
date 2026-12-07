package com.example.farmbot.link

import com.example.farmbot.protocol.AckResult
import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.protocol.VehicleCommand
import com.example.farmbot.protocol.toBytes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

// The test cases of the contract (§12), against the pretend ESP32.
// Inside runTest the clock is fake: delay(6_000) takes no real time.
@OptIn(ExperimentalCoroutinesApi::class)
class FakeRobotLinkTest {

    private val busy = """{"arm":"busy"}"""
    private val done = """{"arm":"done"}"""
    private val idle = """{"arm":"idle"}"""

    // A connected pretend ESP32, and the list where its notifications are written down as text
    private suspend fun TestScope.connectedLink(): Pair<FakeRobotLink, MutableList<String>> {
        val link = FakeRobotLink(backgroundScope)
        val received = mutableListOf<String>()
        backgroundScope.launch {
            link.notifications.collect { bytes -> received.add(bytes.decodeToString()) }
        }
        link.connect(FAKE_ADDRESS)
        runCurrent()
        return Pair(link, received)
    }

    @Test
    fun stateOnConnect() = runTest {
        val (_, received) = connectedLink()
        assertEquals(listOf(idle), received)
    }

    @Test
    fun case1_open() = runTest {
        val (link, received) = connectedLink()
        assertEquals(AckResult.ACCEPTED, link.write(ArmCommand.OPEN.toBytes()))
        delay(MOVE_TIME_MS + 1_000)
        assertEquals(listOf(idle, busy, done, idle), received)
    }

    @Test
    fun case2_pressDown() = runTest {
        val (link, received) = connectedLink()
        assertEquals(AckResult.ACCEPTED, link.write(ArmCommand.PRESS_DOWN.toBytes()))
        delay(MOVE_TIME_MS + 1_000)
        assertEquals(listOf(idle, busy, done, idle), received)
    }

    @Test
    fun case3_endOfLineIsIgnored() = runTest {
        val (link, received) = connectedLink()
        assertEquals(AckResult.ACCEPTED, link.write("OPEN\r\n".toByteArray()))
        delay(MOVE_TIME_MS + 1_000)
        assertEquals(listOf(idle, busy, done, idle), received)
    }

    @Test
    fun case4_unknownWord() = runTest {
        val (link, received) = connectedLink()
        assertEquals(AckResult.UNKNOWN_COMMAND, link.write("JUMP".toByteArray()))
        assertEquals(listOf(idle), received)
    }

    @Test
    fun case5_onlyCapitals() = runTest {
        val (link, received) = connectedLink()
        assertEquals(AckResult.UNKNOWN_COMMAND, link.write("open".toByteArray()))
        assertEquals(listOf(idle), received)
    }

    @Test
    fun case6_queueFull() = runTest {
        val (link, _) = connectedLink()
        // The first move leaves the queue as it starts, so 1 + 10 fit
        repeat(11) {
            assertEquals(AckResult.ACCEPTED, link.write(ArmCommand.OPEN.toBytes()))
        }
        assertEquals(AckResult.QUEUE_FULL, link.write(ArmCommand.OPEN.toBytes()))
    }

    @Test
    fun case7_vehicleGoesAndStops() = runTest {
        val (link, received) = connectedLink()
        assertEquals(AckResult.ACCEPTED, link.write(VehicleCommand.FORWARD.toBytes()))
        assertEquals(AckResult.ACCEPTED, link.write(VehicleCommand.STOP.toBytes()))
        assertEquals(listOf(idle), received) // no news from the arm
    }

    @Test
    fun case8_noVehicleWhileTheArmMoves() = runTest {
        val (link, _) = connectedLink()
        link.write(ArmCommand.OPEN.toBytes())
        link.write(ArmCommand.CLOSE.toBytes())
        assertEquals(AckResult.ARM_VEHICLE_CONFLICT, link.write(VehicleCommand.FORWARD.toBytes()))
        delay(2 * MOVE_TIME_MS + 1_000) // the two moves end
        assertEquals(AckResult.ACCEPTED, link.write(VehicleCommand.FORWARD.toBytes()))
    }

    @Test
    fun case8_noArmWhileTheVehicleMoves() = runTest {
        val (link, _) = connectedLink()
        link.write(VehicleCommand.FORWARD.toBytes())
        assertEquals(AckResult.ARM_VEHICLE_CONFLICT, link.write(ArmCommand.OPEN.toBytes()))
        link.write(VehicleCommand.STOP.toBytes())
        // The arm still has to wait 0.5 s after STOP
        assertEquals(AckResult.ARM_VEHICLE_CONFLICT, link.write(ArmCommand.OPEN.toBytes()))
        delay(STOP_TIME_MS)
        assertEquals(AckResult.ACCEPTED, link.write(ArmCommand.OPEN.toBytes()))
    }

    @Test
    fun case9_disconnectEmptiesTheQueue() = runTest {
        val (link, received) = connectedLink()
        repeat(3) { link.write(ArmCommand.OPEN.toBytes()) }
        link.disconnect()
        delay(MOVE_TIME_MS) // the move in progress ends
        received.clear()
        link.connect(FAKE_ADDRESS)
        runCurrent()
        // idle and not busy: the other two moves were dropped
        assertEquals(listOf(idle), received)
    }

    @Test
    fun case9_disconnectStopsTheVehicle() = runTest {
        val (link, _) = connectedLink()
        link.write(VehicleCommand.FORWARD.toBytes())
        link.disconnect()
        link.connect(FAKE_ADDRESS)
        assertEquals(AckResult.ACCEPTED, link.write(ArmCommand.OPEN.toBytes()))
    }

    @Test
    fun case10_sensor() = runTest {
        val (link, received) = connectedLink()
        link.sendSensor("force", 12)
        runCurrent()
        assertEquals(listOf(idle, """{"force":12}"""), received)
    }
}
