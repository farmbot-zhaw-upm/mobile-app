package com.example.farmbot.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandsTest {

    @Test
    fun commandIsItsWordInAscii() {
        assertEquals("OPEN", ArmCommand.OPEN.toBytes().decodeToString())
        assertEquals("TURN_LEFT", VehicleCommand.TURN_LEFT.toBytes().decodeToString())
    }

    @Test
    fun everyCommandFitsInOneWrite() {
        // Without asking for a bigger MTU, one write carries 20 bytes at most (contract §4.3)
        for (command in ArmCommand.entries) {
            assertTrue(command.toBytes().size <= 20)
        }
        for (command in VehicleCommand.entries) {
            assertTrue(command.toBytes().size <= 20)
        }
        assertEquals(10, ArmCommand.PRESS_DOWN.toBytes().size)
    }
}
