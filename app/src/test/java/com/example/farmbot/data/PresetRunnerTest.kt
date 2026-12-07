package com.example.farmbot.data

import com.example.farmbot.link.FAKE_ADDRESS
import com.example.farmbot.link.FakeRobotLink
import com.example.farmbot.link.MOVE_TIME_MS
import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.protocol.VehicleCommand
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PresetRunnerTest {

    private val pickUp = DEFAULT_PRESETS[0] // OPEN, PRESS_DOWN, CLOSE, MOVE_UP
    private val release = DEFAULT_PRESETS[1]

    // A runner on a pretend ESP32, already connected
    private suspend fun TestScope.connectedRunner(): Pair<RobotRepository, PresetRunner> {
        val repository = RobotRepository(FakeRobotLink(backgroundScope), backgroundScope)
        repository.connect(FAKE_ADDRESS)
        runCurrent()
        return Pair(repository, PresetRunner(repository, backgroundScope))
    }

    @Test
    fun runsEveryStepAndEndsOnIdle() = runTest {
        val (repository, runner) = connectedRunner()
        runner.run(pickUp)
        runCurrent()
        assertEquals(pickUp, runner.running.value)
        delay(4 * MOVE_TIME_MS + 500)
        assertNull(runner.running.value)
        assertEquals("Pick_Up", runner.lastRun.value)
        assertEquals(ArmPosition(ArmPose.UP, GripperState.CLOSED), repository.position.value)
    }

    @Test
    fun onlyOnePresetAtATime() = runTest {
        val (_, runner) = connectedRunner()
        runner.run(pickUp)
        runner.run(release)
        assertEquals(pickUp, runner.running.value)
    }

    @Test
    fun stopsWhenTheVehicleMoves() = runTest {
        val (repository, runner) = connectedRunner()
        repository.sendVehicle(VehicleCommand.FORWARD)
        runner.run(pickUp)
        delay(200)
        assertNull(runner.running.value)
        assertEquals("Pick_Up (stopped)", runner.lastRun.value)
        assertEquals(
            "Pick_Up stopped at step 1 (OPEN): the arm and the vehicle cannot move at the same time",
            repository.messages.first(),
        )
    }

    @Test
    fun stopsWhenTheQueueIsFull() = runTest {
        val (repository, runner) = connectedRunner()
        repeat(11) { repository.sendArm(ArmCommand.CLOSE) } // 1 moving and 10 waiting
        runner.run(release)
        delay(200)
        assertEquals("Release (stopped)", runner.lastRun.value)
    }
}
