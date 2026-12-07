package com.example.farmbot.ui.status

import org.junit.Assert.assertEquals
import org.junit.Test

class SensorsTest {

    @Test
    fun knownSensorsFirstWithTheirUnitThenTheOthers() {
        val rows = sensorRows(mapOf("zeta" to 1, "light" to 5, "distance" to 12, "alpha" to 2))
        assertEquals(
            listOf(
                StatusRow("Distance to object", "12 cm"),
                StatusRow("Light (LDR)", "5"),
                StatusRow("alpha", "2"),
                StatusRow("zeta", "1"),
            ),
            rows,
        )
    }
}
