package com.obddash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileTest {

    @Test
    fun `redline defaults by fuel and accepts sensible values only`() {
        assertEquals(6500f, Profile().redlineRpm)
        assertEquals(4500f, Profile(fuel = FuelType.DIESEL).redlineRpm)
        assertEquals(7200f, Profile(redline = "7200").redlineRpm)
        assertEquals(6500f, Profile(redline = "500").redlineRpm)
        assertEquals(6500f, Profile(redline = "abc").redlineRpm)
    }

    @Test
    fun `tachometer scale is redline plus headroom rounded up`() {
        assertEquals(8000f, Profile().rpmGaugeMax)
        assertEquals(6000f, Profile(fuel = FuelType.DIESEL).rpmGaugeMax)
        assertEquals(12000f, Profile(redline = "12000").rpmGaugeMax)
    }

    @Test
    fun `fuel price per litre`() {
        assertNull(Profile().pricePerLiter)
        assertNull(Profile(fuelPrice = "0").pricePerLiter)
        assertEquals(1.86, Profile(fuelPrice = "1.86").pricePerLiter!!, 1e-9)
        assertEquals(1.0, Profile(fuelPrice = LITERS_PER_GALLON.toString(), fuelPriceUnit = "gal").pricePerLiter!!, 1e-9)
    }

    @Test
    fun `car title prefers nickname`() {
        assertEquals("Toyota Corolla", Profile(make = "Toyota", model = "Corolla").carTitle)
        assertEquals("Rocket", Profile(nickname = "Rocket", make = "Toyota").carTitle)
        assertEquals("", Profile().carTitle)
    }

    @Test
    fun `initials`() {
        assertEquals("AB", Profile(driverName = "  ada   byron  lovelace").initials)
        assertEquals("", Profile().initials)
    }

    @Test
    fun `json round trip`() {
        val p = Profile(
            driverName = "Ada", nickname = "Rocket", make = "Toyota", model = "Corolla", year = "2018",
            plate = "AB12 CDE", vin = "JTDBR32E0J0123456", fuel = FuelType.LPG, engineLitres = "1.8",
            tankLitres = "50", redline = "6800", fuelPrice = "4.2", fuelPriceUnit = "gal", currency = "£",
        )
        assertEquals(p, Profile.fromJson(p.toJson()))
        assertTrue(Profile().isEmpty)
        assertFalse(p.isEmpty)
    }

    @Test
    fun `vin decoding`() {
        val info = Vin.decode("JTDBR32E0J0123456")!!
        assertEquals("Toyota", info.manufacturer)
        assertEquals(2018, info.modelYear)
        assertEquals("Japan", info.country)
        assertEquals("Volkswagen", Vin.decode("WVWZZZ1KZ6W000001")!!.manufacturer)
    }

    @Test
    fun `invalid vins are rejected`() {
        assertFalse(Vin.isValid("JTDBR32E0J012345"))   // 16 chars
        assertFalse(Vin.isValid("JTDBR32E0J012345O"))  // letter O isn't allowed
        assertNull(Vin.decode("not a vin"))
    }
}
