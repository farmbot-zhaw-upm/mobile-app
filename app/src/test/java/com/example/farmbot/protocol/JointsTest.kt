package com.example.farmbot.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JointsTest {

    @Test
    fun theFrameHasTheOrderOfTheFirmware() {
        val angles = mapOf(
            Joint.GRIPPER to 1, Joint.ROTATION to 2, Joint.WRIST to 3,
            Joint.ELBOW to 4, Joint.SHOULDER to 5, Joint.BASE to 180,
        )
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5, 180.toByte(), 0), poseFrame(angles))
    }

    @Test
    fun keysOfStatus() {
        assertEquals(Joint.SHOULDER, jointForKey("shoulder"))
        assertNull(jointForKey("battery"))
    }
}
