package com.example

import com.example.data.OptionalObdManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class Phase2ObdAndSwcTest {

    @Test
    fun `parses elm327 rpm coolant voltage and dtc responses accurately`() {
        val rpm = OptionalObdManager.parseRpm("41 0C 21 98")
        assertEquals(2150, rpm)

        val temp = OptionalObdManager.parseCoolantTemp("41 05 81")
        assertEquals(89, temp)

        val volts = OptionalObdManager.parseVoltage("14.2V")
        assertNotNull(volts)
        assertEquals(14.2f, volts!!, 0.05f)

        val dtcs = OptionalObdManager.parseDtcResponse("43 01 33 04 20")
        assertEquals(listOf("P0133", "P0420"), dtcs)
    }
}