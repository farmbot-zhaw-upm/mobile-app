package com.example.farmbot.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AckResultTest {

    @Test
    fun knownCodes() {
        assertEquals(AckResult.ACCEPTED, AckResult.fromAttCode(0x00))
        assertEquals(AckResult.QUEUE_FULL, AckResult.fromAttCode(0x11))
        assertEquals(AckResult.UNKNOWN_COMMAND, AckResult.fromAttCode(0x80))
        assertEquals(AckResult.ARM_VEHICLE_CONFLICT, AckResult.fromAttCode(0x81))
    }

    @Test
    fun unknownCodeGivesNull() {
        assertNull(AckResult.fromAttCode(0x42))
    }
}
