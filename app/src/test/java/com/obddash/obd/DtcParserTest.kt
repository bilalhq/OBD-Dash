package com.obddash.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DtcParserTest {

    @Test
    fun `non-CAN reply with padding`() {
        assertEquals(listOf("P0133"), DtcParser.parse("43 01 33 00 00 00 00", 0x43, isCan = false))
    }

    @Test
    fun `non-CAN reply over several lines`() {
        val raw = "43 01 33 04 20 01 71\r43 03 00 00 00 00 00\r"
        assertEquals(listOf("P0133", "P0420", "P0171", "P0300"), DtcParser.parse(raw, 0x43, isCan = false))
    }

    @Test
    fun `CAN single frame uses the count byte`() {
        assertEquals(listOf("P0133", "P0420"), DtcParser.parse("43 02 01 33 04 20", 0x43, isCan = true))
    }

    @Test
    fun `CAN multi-frame reply`() {
        val raw = "00A\r0: 43 04 01 33 04 20\r1: C1 23 01 71 00 00 00\r"
        assertEquals(listOf("P0133", "P0420", "U0123", "P0171"), DtcParser.parse(raw, 0x43, isCan = true))
    }

    @Test
    fun `codes from two ECUs are merged without duplicates`() {
        val raw = "43 01 01 33\r43 02 01 33 04 20\r"
        assertEquals(listOf("P0133", "P0420"), DtcParser.parse(raw, 0x43, isCan = true))
    }

    @Test
    fun `pending codes use mode 47`() {
        assertEquals(listOf("P0171"), DtcParser.parse("47 01 01 71", 0x47, isCan = true))
        assertTrue(DtcParser.parse("43 01 01 71", 0x47, isCan = true).isEmpty())
    }

    @Test
    fun `no codes`() {
        assertTrue(DtcParser.parse("NO DATA", 0x43, isCan = true).isEmpty())
        assertTrue(DtcParser.parse("43 00", 0x43, isCan = true).isEmpty())
        assertTrue(DtcParser.parse("", 0x43, isCan = false).isEmpty())
    }

    @Test
    fun `decodes each system letter`() {
        assertEquals("P0133", DtcParser.decode("0133"))
        assertEquals("C0035", DtcParser.decode("4035"))
        assertEquals("B1234", DtcParser.decode("9234"))
        assertEquals("U0100", DtcParser.decode("C100"))
    }

    @Test
    fun `descriptions`() {
        assertEquals("Catalyst efficiency below threshold (bank 1)", Dtc("P0420").description)
        assertEquals("Ignition system or misfire", Dtc("P0399").description)
        assertEquals("Manufacturer-specific powertrain code", Dtc("P1234").description)
        assertEquals("Unknown code", Dtc("X").description)
    }

    @Test
    fun `manufacturer specific codes`() {
        assertTrue(Dtc("P1234").manufacturerSpecific)
        assertTrue(Dtc("B1234").manufacturerSpecific)
        assertFalse(Dtc("P0420").manufacturerSpecific)
        assertFalse(Dtc("U0100").manufacturerSpecific)
    }
}
