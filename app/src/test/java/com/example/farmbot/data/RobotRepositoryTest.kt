package com.example.farmbot.data

import com.example.farmbot.link.FAKE_ADDRESS
import com.example.farmbot.link.FakeRobotLink
import com.example.farmbot.link.MOVE_TIME_MS
import com.example.farmbot.link.RobotLink
import com.example.farmbot.link.STOP_TIME_MS
import com.example.farmbot.link.ScannedDevice
import com.example.farmbot.protocol.AckResult
import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.protocol.ArmState
import com.example.farmbot.protocol.VehicleCommand
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RobotRepositoryTest {

    // A repository on a pretend ESP32, already connected
    private suspend fun TestScope.connectedRepository(): Pair<RobotRepository, FakeRobotLink> {
        val link = FakeRobotLink(backgroundScope)
        val repository = RobotRepository(link, backgroundScope)
        repository.connect(FAKE_ADDRESS)
        runCurrent()
        return Pair(repository, link)
    }

    @Test
    fun armStateArrivesOnConnect() = runTest {
        val (repository, _) = connectedRepository()
        assertEquals(ArmState.IDLE, repository.armState.value)
    }

    @Test
    fun armStateFollowsTheMove() = runTest {
        val (repository, _) = connectedRepository()
        assertEquals(AckResult.ACCEPTED, repository.sendArm(ArmCommand.OPEN))
        delay(1_000)
        assertEquals(ArmState.BUSY, repository.armState.value)
        delay(MOVE_TIME_MS)
        assertEquals(ArmState.IDLE, repository.armState.value)
    }

    @Test
    fun noAnswerWithinOneSecondIsNoResponse() = runTest {
        val (repository, link) = connectedRepository()
        link.answersWrites = false
        val start = currentTime
        assertEquals(AckResult.NO_RESPONSE, repository.sendArm(ArmCommand.OPEN))
        assertEquals(ACK_TIMEOUT_MS, currentTime - start)
    }

    @Test
    fun activeDirectionFollowsTheVehicle() = runTest {
        val (repository, _) = connectedRepository()
        repository.sendVehicle(VehicleCommand.FORWARD)
        assertEquals(VehicleCommand.FORWARD, repository.activeDirection.value)
        repository.sendVehicle(VehicleCommand.TURN_LEFT)
        assertEquals(VehicleCommand.TURN_LEFT, repository.activeDirection.value)
        repository.sendVehicle(VehicleCommand.STOP)
        assertNull(repository.activeDirection.value)
    }

    @Test
    fun rejectedDirectionChangesNothing() = runTest {
        val (repository, _) = connectedRepository()
        repository.sendArm(ArmCommand.OPEN)
        assertEquals(AckResult.ARM_VEHICLE_CONFLICT, repository.sendVehicle(VehicleCommand.FORWARD))
        assertNull(repository.activeDirection.value)
    }

    @Test
    fun sensorsKeepTheLastValueOfEachKey() = runTest {
        val (repository, link) = connectedRepository()
        link.sendSensor("force", 12)
        link.sendSensor("distance", 30)
        link.sendSensor("force", 15)
        runCurrent()
        assertEquals(mapOf("force" to 15, "distance" to 30), repository.sensors.value)
    }

    @Test
    fun disconnectForgetsTheState() = runTest {
        val (repository, link) = connectedRepository()
        repository.sendVehicle(VehicleCommand.FORWARD)
        link.sendSensor("force", 12)
        runCurrent()
        repository.disconnect()
        assertFalse(repository.isConnected.value)
        assertNull(repository.armState.value)
        assertNull(repository.activeDirection.value)
        assertEquals(emptyMap<String, Int>(), repository.sensors.value)
    }

    // ---------- Phase 3 ----------

    @Test
    fun positionFollowsTheMovesThatEnd() = runTest {
        val (repository, _) = connectedRepository()
        assertEquals(ArmPosition(), repository.position.value)
        repository.sendArm(ArmCommand.OPEN)
        repository.sendArm(ArmCommand.PRESS_DOWN)
        delay(MOVE_TIME_MS + 100) // the first move has ended
        assertEquals(ArmPosition(ArmPose.UNKNOWN, GripperState.OPEN), repository.position.value)
        delay(MOVE_TIME_MS) // and the second
        assertEquals(ArmPosition(ArmPose.DOWN, GripperState.OPEN), repository.position.value)
    }

    @Test
    fun armIsBusyFromTheAnswerToIdle() = runTest {
        val (repository, _) = connectedRepository()
        assertFalse(repository.armBusy.value)
        repository.sendArm(ArmCommand.OPEN)
        assertTrue(repository.armBusy.value) // straight after the answer, before "busy" arrives
        delay(MOVE_TIME_MS + 100)
        assertFalse(repository.armBusy.value)
    }

    @Test
    fun theArmIsStillBusyBetweenDoneAndIdle() = runTest {
        val link = ScriptedLink()
        val repository = RobotRepository(link, backgroundScope)
        repository.connect("scripted")
        repository.sendArm(ArmCommand.OPEN)
        link.notify("""{"arm":"done"}""")
        runCurrent()
        assertTrue(repository.armBusy.value) // "idle" has not arrived yet
        link.notify("""{"arm":"idle"}""")
        runCurrent()
        assertFalse(repository.armBusy.value)
    }

    @Test
    fun idleCountsTheMovesWhoseDoneGotLost() = runTest {
        val link = ScriptedLink()
        val repository = RobotRepository(link, backgroundScope)
        repository.connect("scripted")
        repository.sendArm(ArmCommand.CLOSE)
        repository.sendArm(ArmCommand.MOVE_UP)
        link.notify("""{"arm":"idle"}""")
        runCurrent()
        assertEquals(ArmPosition(ArmPose.UP, GripperState.CLOSED), repository.position.value)
        assertFalse(repository.armBusy.value)
    }

    @Test
    fun aDoneTheAppDidNotSendForgetsThePosition() = runTest {
        val link = ScriptedLink()
        val repository = RobotRepository(link, backgroundScope)
        repository.connect("scripted")
        repository.sendArm(ArmCommand.OPEN)
        link.notify("""{"arm":"done"}""")
        runCurrent()
        assertEquals(ArmPosition(gripper = GripperState.OPEN), repository.position.value)
        link.notify("""{"arm":"done"}""") // one more than the app sent
        runCurrent()
        assertEquals(ArmPosition(), repository.position.value)
    }

    @Test
    fun anEsp32ThatNeverReportsCountsFiveSecondsPerMove() = runTest {
        val link = ScriptedLink() // like the firmware of December 2026: accepts and says nothing
        val repository = RobotRepository(link, backgroundScope)
        repository.connect("scripted")
        repository.sendArm(ArmCommand.OPEN)
        repository.sendArm(ArmCommand.PRESS_DOWN)
        delay(2 * MOVE_TIME_MS + MOVE_MARGIN_MS - 100)
        assertTrue(repository.armBusy.value)
        delay(200)
        assertFalse(repository.armBusy.value)
        assertEquals(ArmState.IDLE, repository.armState.value)
        assertEquals(ArmPosition(ArmPose.DOWN, GripperState.OPEN), repository.position.value)
        assertEquals("This ESP32 does not report the arm: the app counts 5 s per move", repository.messages.first())
    }

    @Test
    fun theAppStopsWaitingWhenAReportingArmGoesQuiet() = runTest {
        val link = ScriptedLink()
        val repository = RobotRepository(link, backgroundScope)
        repository.connect("scripted")
        repository.sendArm(ArmCommand.OPEN)
        link.notify("""{"arm":"busy"}""") // it reports moves, and then nothing more
        runCurrent()
        delay(MOVE_TIME_MS + MOVE_MARGIN_MS + 100)
        assertFalse(repository.armBusy.value)
        assertNull(repository.armState.value)
        assertEquals(ArmPosition(), repository.position.value)
        assertEquals("The arm did not report the end of its moves", repository.messages.first())
    }

    @Test
    fun theArmWaitsHalfASecondAfterStop() = runTest {
        val (repository, _) = connectedRepository()
        repository.sendVehicle(VehicleCommand.FORWARD)
        repository.sendVehicle(VehicleCommand.STOP)
        assertTrue(repository.vehicleStopping.value)
        assertEquals(AckResult.ARM_VEHICLE_CONFLICT, repository.sendArm(ArmCommand.OPEN))
        delay(STOP_TIME_MS)
        assertFalse(repository.vehicleStopping.value)
        assertEquals(AckResult.ACCEPTED, repository.sendArm(ArmCommand.OPEN))
    }

    @Test
    fun goingToTheBackgroundStopsTheVehicle() = runTest {
        val (repository, _) = connectedRepository()
        repository.sendVehicle(VehicleCommand.FORWARD)
        repository.stopVehicleIfMoving()
        delay(100)
        assertNull(repository.activeDirection.value)
        assertEquals("STOP", repository.lastCommand.value)
    }

    @Test
    fun aDroppedConnectionIsReported() = runTest {
        val link = ScriptedLink()
        val repository = RobotRepository(link, backgroundScope)
        repository.connect("scripted")
        runCurrent()
        link.isConnected.value = false // the robot went out of range
        runCurrent()
        assertEquals("Connection lost", repository.messages.first())
    }

    @Test
    fun disconnectingIsNotReportedAsLost() = runTest {
        val (repository, _) = connectedRepository()
        repository.disconnect()
        runCurrent()
        assertNull(withTimeoutOrNull(1_000) { repository.messages.first() })
    }
}

// A robot the test drives by hand: it accepts every write and only notifies what the test says
private class ScriptedLink : RobotLink {
    override val isConnected = MutableStateFlow(false)
    private val events = Channel<ByteArray>(Channel.UNLIMITED)
    override val notifications: Flow<ByteArray> = events.receiveAsFlow()

    fun notify(json: String) {
        events.trySend(json.toByteArray())
    }

    override suspend fun scan(): List<ScannedDevice> = emptyList()

    override suspend fun connect(address: String): Boolean {
        isConnected.value = true
        return true
    }

    override suspend fun write(data: ByteArray): AckResult = AckResult.ACCEPTED

    override suspend fun disconnect() {
        isConnected.value = false
    }
}
