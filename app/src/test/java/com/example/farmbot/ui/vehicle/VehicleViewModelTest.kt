package com.example.farmbot.ui.vehicle

import com.example.farmbot.MainDispatcherRule
import com.example.farmbot.data.DEFAULT_PRESETS
import com.example.farmbot.data.PresetRunner
import com.example.farmbot.data.RobotRepository
import com.example.farmbot.link.FAKE_ADDRESS
import com.example.farmbot.link.FakeRobotLink
import com.example.farmbot.link.MOVE_TIME_MS
import com.example.farmbot.protocol.VehicleCommand
import com.example.farmbot.ui.common.CommandFeedback
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// The checks of 3.8, on the ViewModel: what the Vehicle screen would show
@OptIn(ExperimentalCoroutinesApi::class)
class VehicleViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private class Setup(val robot: RobotRepository, val runner: PresetRunner, val viewModel: VehicleViewModel) {
        val state get() = viewModel.uiState.value
    }

    // A Vehicle screen on display, with the pretend ESP32 connected
    private suspend fun TestScope.vehicleScreen(): Setup {
        val robot = RobotRepository(FakeRobotLink(backgroundScope), backgroundScope)
        val runner = PresetRunner(robot, backgroundScope)
        val viewModel = VehicleViewModel(robot, runner)
        backgroundScope.launch { viewModel.uiState.collect {} } // the screen reading the state
        robot.connect(FAKE_ADDRESS)
        runCurrent()
        return Setup(robot, runner, viewModel)
    }

    @Test
    fun oneTapDrivesUntilStop() = runTest {
        val screen = vehicleScreen()
        screen.viewModel.drive(VehicleCommand.FORWARD)
        delay(100)
        assertEquals(VehicleCommand.FORWARD, screen.state.activeDirection)
        assertEquals(CommandFeedback.CONFIRMED, screen.state.sent.feedback)
        screen.viewModel.stop()
        delay(100)
        assertNull(screen.state.activeDirection)
    }

    @Test
    fun anotherDirectionNeedsNoStop() = runTest {
        val screen = vehicleScreen()
        screen.viewModel.drive(VehicleCommand.FORWARD)
        delay(100)
        screen.viewModel.drive(VehicleCommand.TURN_LEFT)
        delay(100)
        assertEquals(VehicleCommand.TURN_LEFT, screen.state.activeDirection)
        assertFalse(screen.robot.vehicleStopping.value) // no STOP was sent in between
    }

    @Test
    fun theActiveDirectionSendsNothing() = runTest {
        val screen = vehicleScreen()
        screen.viewModel.drive(VehicleCommand.FORWARD)
        delay(100)
        screen.viewModel.drive(VehicleCommand.FORWARD)
        runCurrent()
        assertEquals(CommandFeedback.CONFIRMED, screen.state.sent.feedback) // not SENDING again
    }

    @Test
    fun directionsAreOffWhileAPresetRuns() = runTest {
        val screen = vehicleScreen()
        screen.runner.run(DEFAULT_PRESETS[0])
        runCurrent()
        assertFalse(screen.state.directionsEnabled)
        screen.viewModel.drive(VehicleCommand.FORWARD)
        delay(100)
        assertNull(screen.state.activeDirection)
        delay(4 * MOVE_TIME_MS + 1_000) // the preset ends
        assertTrue(screen.state.directionsEnabled)
    }

    @Test
    fun stopWorksEvenWhileThePresetRuns() = runTest {
        val screen = vehicleScreen()
        screen.runner.run(DEFAULT_PRESETS[0])
        runCurrent()
        screen.viewModel.stop()
        delay(100)
        assertEquals(VehicleCommand.STOP, screen.state.sent.command)
        assertEquals(CommandFeedback.CONFIRMED, screen.state.sent.feedback)
    }
}
