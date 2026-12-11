package com.obddash.obd

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdParserTest {

    @Test
    fun `data bytes with spaces`() {
        val bytes = ObdParser.dataBytes("41 0C 1A F8\r\r", 0x0C)
        assertEquals(1, bytes.size)
        assertArrayEquals(intArrayOf(0x1A, 0xF8), bytes[0])
    }

    @Test
    fun `data bytes with spaces off and echo on`() {
        val bytes = ObdParser.dataBytes("010C\r410C1AF8\r", 0x0C)
        assertArrayEquals(intArrayOf(0x1A, 0xF8), bytes.single())
    }

    @Test
    fun `data bytes from several ECUs`() {
        val bytes = ObdParser.dataBytes("41 0D 32\r41 0D 33\r", 0x0D)
        assertEquals(listOf(0x32, 0x33), bytes.map { it[0] })
    }

    @Test
    fun `no data gives no bytes`() {
        assertTrue(ObdParser.dataBytes("NO DATA", 0x0C).isEmpty())
        assertTrue(ObdParser.dataBytes("", 0x0C).isEmpty())
        assertTrue(ObdParser.dataBytes("41 0C", 0x0C).isEmpty())
    }

    @Test
    fun `reply for a different pid is ignored`() {
        assertTrue(ObdParser.dataBytes("41 0D 32", 0x0C).isEmpty())
    }

    @Test
    fun `decodes rpm speed and coolant`() {
        assertEquals(1726f, ObdParser.value(Pid.RPM, "41 0C 1A F8")!!, 0.01f)
        assertEquals(50f, ObdParser.value(Pid.SPEED, "41 0D 32")!!, 0.01f)
        assertEquals(90f, ObdParser.value(Pid.COOLANT, "41 05 82")!!, 0.01f)
        assertEquals(100f, ObdParser.value(Pid.THROTTLE, "41 11 FF")!!, 0.01f)
    }

    @Test
    fun `value is null when the reply is too short`() {
        assertNull(ObdParser.value(Pid.RPM, "41 0C 1A"))
        assertNull(ObdParser.value(Pid.SPEED, "NO DATA"))
    }

    @Test
    fun `supported pid bitmask`() {
        val supported = ObdParser.supported("41 00 BE 1F A8 13", 0x00)
        val expected = setOf(
            0x01, 0x03, 0x04, 0x05, 0x06, 0x07, 0x0C, 0x0D, 0x0E, 0x0F, 0x10, 0x11, 0x13, 0x15, 0x1C, 0x1F, 0x20,
        )
        assertEquals(expected, supported)
    }

    @Test
    fun `supported pids are offset by the base`() {
        assertEquals(setOf(0x21, 0x40), ObdParser.supported("41 20 80 00 00 01", 0x20))
    }

    @Test
    fun `vin from CAN multi-frame reply`() {
        val raw = "014\r0: 49 02 01 31 44 34\r1: 47 50 30 30 52 35 35\r2: 42 31 32 33 34 35 36\r"
        assertEquals("1D4GP00R55B123456", ObdParser.vin(raw))
    }

    @Test
    fun `vin from older protocol reply`() {
        val raw = "49 02 01 00 00 00 31\r49 02 02 44 34 47 50\r49 02 03 30 30 52 35\r" +
            "49 02 04 35 42 31 32\r49 02 05 33 34 35 36\r"
        assertEquals("1D4GP00R55B123456", ObdParser.vin(raw))
    }

    @Test
    fun `vin is null without a full answer`() {
        assertNull(ObdParser.vin("NO DATA"))
        assertNull(ObdParser.vin("49 02 01 31 44 34"))
    }

    @Test
    fun `battery voltage`() {
        assertEquals(12.6f, ObdParser.voltage("12.6V")!!, 0.001f)
        assertEquals(14.1f, ObdParser.voltage("ATRV\r14.1V\r")!!, 0.001f)
        assertNull(ObdParser.voltage("?"))
    }

    @Test
    fun `pid commands and bitmask codes`() {
        assertEquals("010C", Pid.RPM.command)
        assertEquals(Pid.SPEED, Pid.byCode[0x0D])
        assertTrue(Pid.isBitmask(0x20))
        assertTrue(!Pid.isBitmask(0x21))
    }
}
