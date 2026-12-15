package com.example.farmbot.protocol

// The six motors of the arm, in the order of the 7-byte pose frame of the firmware
// (protocol.c, parse_binary): [0] gripper [1] rotation [2] wrist [3] elbow [4] shoulder [5] base [6] flags.
// key is the name of the angle in the STATUS JSON: {"gripper":160,"rotation":69,…}
enum class Joint(val key: String, val label: String) {
    GRIPPER("gripper", "Gripper"),
    ROTATION("rotation", "Rotation"),
    WRIST("wrist", "Wrist"),
    ELBOW("elbow", "Elbow"),
    SHOULDER("shoulder", "Shoulder"),
    BASE("base", "Base"),
}

// The angles the firmware accepts (servo_pwm.h: SERVO_ANGLE_MAX_DEG)
const val JOINT_MIN_DEG = 0
const val JOINT_MAX_DEG = 180

// Length of the binary pose frame (arm.h: CMD_BYTES_LENGTH)
const val POSE_FRAME_LENGTH = 7

// The joint whose STATUS key this is; null for any other key (battery, picked…)
fun jointForKey(key: String): Joint? = Joint.entries.firstOrNull { it.key == key }

// The 7 bytes the firmware reads as a pose: the six angles in Joint order, then flags = 0.
// The firmware always moves the six motors; a motor that keeps its angle does not move.
fun poseFrame(angles: Map<Joint, Int>): ByteArray {
    require(angles.size == Joint.entries.size) { "the frame needs the six angles" }
    val frame = ByteArray(POSE_FRAME_LENGTH)
    for (joint in Joint.entries) {
        frame[joint.ordinal] = angles.getValue(joint).coerceIn(JOINT_MIN_DEG, JOINT_MAX_DEG).toByte()
    }
    frame[POSE_FRAME_LENGTH - 1] = 0 // flags: not used by the firmware yet
    return frame
}
