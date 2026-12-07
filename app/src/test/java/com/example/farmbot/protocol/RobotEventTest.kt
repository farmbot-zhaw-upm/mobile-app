package com.example.farmbot.protocol

import org.junit.Assert.assertEquals
import org.junit.Test

class RobotEventTest {

    // Reads a notification written as text, to keep the tests short
    private fun parse(text: String): List<RobotEvent> = parseEvent(text.toByteArray())

    @Test
    fun armStates() {
        assertEquals(listOf(RobotEvent.Arm(ArmState.BUSY)), parse("""{"arm":"busy"}"""))
        assertEquals(listOf(RobotEvent.Arm(ArmState.DONE)), parse("""{"arm":"done"}"""))
        assertEquals(listOf(RobotEvent.Arm(ArmState.IDLE)), parse("""{"arm":"idle"}"""))
    }

    @Test
    fun sensorReading() {
        assertEquals(listOf(RobotEvent.Sensor("force", 12)), parse("""{"force":12}"""))
    }

    @Test
    fun twoKeysInOneMessage() {
        assertEquals(
            listOf(RobotEvent.Arm(ArmState.IDLE), RobotEvent.Sensor("force", 3)),
            parse("""{"arm":"idle","force":3}"""),
        )
    }

    @Test
    fun whatItDoesNotUnderstandIsLeftOut() {
        assertEquals(emptyList<RobotEvent>(), parse("""{"arm":"jumping"}"""))
        assertEquals(emptyList<RobotEvent>(), parse("""{"mode":"auto"}"""))
        assertEquals(emptyList<RobotEvent>(), parse("""{"arm":"""))
        assertEquals(emptyList<RobotEvent>(), parse("hello"))
        assertEquals(emptyList<RobotEvent>(), parse("idle please"))
        assertEquals(emptyList<RobotEvent>(), parse("[1, 2]"))
    }

    @Test
    fun plainTextOfTheCurrentFirmware() {
        assertEquals(listOf(RobotEvent.Arm(ArmState.IDLE)), parse("IDLE"))
        assertEquals(listOf(RobotEvent.Arm(ArmState.BUSY)), parse(" busy\n"))
    }
}
