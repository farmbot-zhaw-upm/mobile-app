package com.example.farmbot.data

import com.example.farmbot.protocol.ArmCommand
import org.junit.Assert.assertEquals
import org.junit.Test

class ArmPositionTest {

    @Test
    fun eachMoveChangesItsPart() {
        val start = ArmPosition()
        assertEquals(ArmPosition(gripper = GripperState.OPEN), start.after(ArmCommand.OPEN))
        assertEquals(ArmPosition(gripper = GripperState.CLOSED), start.after(ArmCommand.CLOSE))
        assertEquals(ArmPosition(pose = ArmPose.DOWN), start.after(ArmCommand.PRESS_DOWN))
        assertEquals(ArmPosition(pose = ArmPose.UP), start.after(ArmCommand.MOVE_UP))
    }

    @Test
    fun resetGoesToRestAndForgetsTheGripper() {
        val closedUp = ArmPosition(ArmPose.UP, GripperState.CLOSED)
        assertEquals(ArmPosition(ArmPose.REST, GripperState.UNKNOWN), closedUp.after(ArmCommand.RESET))
    }
}
