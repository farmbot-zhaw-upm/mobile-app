package com.example.farmbot.data

import com.example.farmbot.protocol.ArmCommand

// Where the arm is. The ESP32 does not say it, so the app works it out from the moves that ended (P5).
enum class ArmPose { UNKNOWN, REST, UP, DOWN }

enum class GripperState { UNKNOWN, OPEN, CLOSED }

data class ArmPosition(
    val pose: ArmPose = ArmPose.UNKNOWN,
    val gripper: GripperState = GripperState.UNKNOWN,
)

// The position after one move has ended
fun ArmPosition.after(command: ArmCommand): ArmPosition = when (command) {
    ArmCommand.OPEN -> copy(gripper = GripperState.OPEN)
    ArmCommand.CLOSE -> copy(gripper = GripperState.CLOSED)
    ArmCommand.PRESS_DOWN -> copy(pose = ArmPose.DOWN)
    ArmCommand.MOVE_UP -> copy(pose = ArmPose.UP)
    // RESET folds the arm back to rest; the contract does not say what the gripper does
    ArmCommand.RESET -> ArmPosition(pose = ArmPose.REST, gripper = GripperState.UNKNOWN)
}
