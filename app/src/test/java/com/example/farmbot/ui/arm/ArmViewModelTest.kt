package com.example.farmbot.ui.arm

import com.example.farmbot.MainDispatcherRule
import com.example.farmbot.data.GripperState
import com.example.farmbot.data.PresetRunner
import com.example.farmbot.data.RobotRepository
import com.example.farmbot.link.FAKE_ADDRESS
import com.example.farmbot.link.FakeRobotLink
import com.example.farmbot.link.MOVE_TIME_MS
import com.example.farmbot.link.STOP_TIME_MS
import com.example.farmbot.protocol.ArmCommand
import com.example.farmbot.protocol.Joint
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ArmViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private class Setup(val robot: RobotRepository, val viewModel: ArmViewModel) {
        val state get() = viewModel.uiState.value
    }

    // An Arm screen on display, with the pretend ESP32 connected
    private suspend fun TestScope.armScreen(): Setup {
        val robot = RobotRepository(FakeRobotLink(backgroundScope), backgroundScope)
        val viewModel = ArmViewModel(robot, PresetRunner(robot, backgroundScope))
        backgroundScope.launch { viewModel.uiState.collect {} } // the screen reading the state
        robot.connect(FAKE_ADDRESS)
        runCurrent()
        return Setup(robot, viewModel)
    }

    @Test
    fun aCommandShowsSendingThenTheAnswer() = runTest {
        val screen = armScreen()
        screen.viewModel.send(ArmCommand.OPEN)
        runCurrent()
        assertEquals(CommandFeedback.SENDING, screen.state.sent.feedback)
        assertFalse(screen.state.buttonsEnabled)
        delay(100)
        assertEquals(CommandFeedback.CONFIRMED, screen.state.sent.feedback)
        assertTrue(screen.state.buttonsEnabled)
        delay(MOVE_TIME_MS)
        assertEquals(GripperState.OPEN, screen.state.position.gripper)
    }

    @Test
    fun buttonsWaitForTheVehicleAndHalfASecondMore() = runTest {
        val screen = armScreen()
        screen.robot.sendVehicle(VehicleCommand.FORWARD)
        runCurrent()
        assertFalse(screen.state.buttonsEnabled)
        assertEquals("Stop the vehicle to use the arm", screen.state.hint)
        screen.robot.sendVehicle(VehicleCommand.STOP)
        runCurrent()
        assertFalse(screen.state.buttonsEnabled)
        delay(STOP_TIME_MS + 10)
        assertTrue(screen.state.buttonsEnabled)
    }

    @Test
    fun aRejectedCommandSaysWhy() = runTest {
        val screen = armScreen()
        repeat(11) { screen.robot.sendArm(ArmCommand.CLOSE) } // 1 moving and 10 waiting
        runCurrent()
        screen.viewModel.send(ArmCommand.OPEN)
        delay(100)
        assertEquals(CommandFeedback.REJECTED, screen.state.sent.feedback)
        assertEquals("the arm already has 10 moves waiting", screen.state.sent.detail)
    }

    @Test
    fun theMotorPanelWaitsForTheSixAngles() = runTest {
        val screen = armScreen() // the pretend ESP32 never sends angles
        assertFalse(screen.state.jointsEnabled)
        assertEquals("Press RESET first: the app needs the six angles", screen.state.jointHint)
        screen.viewModel.sendJoint(Joint.ELBOW, 90)
        runCurrent()
        assertEquals(CommandFeedback.NONE, screen.state.sent.feedback) // nothing was sent
    }
}
