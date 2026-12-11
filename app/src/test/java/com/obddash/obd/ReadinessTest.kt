package com.obddash.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadinessTest {

    @Test
    fun `petrol car with one code and evap incomplete`() {
        val r = Readiness.parseHex("81 07 65 04")!!
        assertTrue(r.milOn)
        assertEquals(1, r.dtcCount)
        assertFalse(r.diesel)
        assertEquals(
            listOf("Misfire", "Fuel system", "Components", "Catalyst", "Evaporative system", "Oxygen sensor", "Oxygen sensor heater"),
            r.monitors.map { it.name },
        )
        assertEquals(listOf("Evaporative system"), r.incomplete.map { it.name })
        assertEquals(6, r.completeCount)
        assertFalse(r.allComplete)
    }

    @Test
    fun `everything complete`() {
        val r = Readiness.parseHex("00 07 65 00")!!
        assertFalse(r.milOn)
        assertEquals(0, r.dtcCount)
        assertTrue(r.allComplete)
    }

    @Test
    fun `diesel uses compression monitor names and skips reserved bits`() {
        val r = Readiness.parseHex("00 0F FF 00")!!
        assertTrue(r.diesel)
        val nonContinuous = r.monitors.filterNot { it.continuous }.map { it.name }
        assertEquals(
            listOf("NMHC catalyst", "NOx / SCR aftertreatment", "Boost pressure", "Exhaust gas sensor", "Particulate filter", "EGR / VVT system"),
            nonContinuous,
        )
    }

    @Test
    fun `replies from two ECUs are merged`() {
        val ecm = intArrayOf(0x81, 0x07, 0x01, 0x00)
        val tcm = intArrayOf(0x01, 0x07, 0x01, 0x01)
        val r = Readiness.parse(listOf(ecm, tcm))!!
        assertTrue(r.milOn)
        assertEquals(2, r.dtcCount)
        // Catalyst is incomplete because one ECU that supports it hasn't finished it.
        assertFalse(r.monitors.first { it.name == "Catalyst" }.complete)
    }

    @Test
    fun `short or missing replies give null`() {
        assertNull(Readiness.parse(emptyList()))
        assertNull(Readiness.parse(listOf(intArrayOf(0x81, 0x07))))
        assertNull(Readiness.parseHex(""))
    }
}
