package com.obddash.trips

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TripStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun trip(id: Long, km: Double = 10.0) = Trip(
        id = id, endMs = id + 600_000, distanceKm = km, movingSeconds = 540, maxSpeedKmh = 90f, maxRpm = 3200f,
        fuelLiters = 0.6, demo = false, score = DrivingScore(88, 1, 0, 0, 30, 600), pricePerLiter = 1.86,
    )

    @Test
    fun `trips survive a reload, newest first`() {
        val dir = tmp.newFolder("trips")
        TripStore(dir).apply {
            upsert(trip(1_000))
            upsert(trip(3_000))
            upsert(trip(2_000))
        }
        assertEquals(listOf(3_000L, 2_000L, 1_000L), TripStore(dir).load().map { it.id })
        assertEquals(trip(2_000), TripStore(dir).load()[1])
    }

    @Test
    fun `upsert replaces a trip with the same id`() {
        val store = TripStore(tmp.newFolder("trips"))
        store.upsert(trip(1_000, km = 1.0))
        val trips = store.upsert(trip(1_000, km = 5.0))
        assertEquals(1, trips.size)
        assertEquals(5.0, trips.single().distanceKm, 0.0)
    }

    @Test
    fun `delete removes the trip and its log`() {
        val store = TripStore(tmp.newFolder("trips"))
        store.upsert(trip(1_000))
        store.csvFile(1_000).writeText("time\n")
        assertTrue(store.delete(1_000).isEmpty())
        assertFalse(store.csvFile(1_000).exists())
    }

    @Test
    fun `a missing or corrupt index loads as no trips`() {
        val dir = tmp.newFolder("trips")
        assertTrue(TripStore(dir).load().isEmpty())
        File(dir, "trips.json").writeText("{not json")
        assertTrue(TripStore(dir).load().isEmpty())
    }

    @Test
    fun `trips saved by older versions still load`() {
        val dir = tmp.newFolder("trips")
        File(dir, "trips.json").writeText(
            """[{"id":1,"end":61001,"km":1.5,"moving":50,"maxSpeed":80,"maxRpm":3000,"fuel":null,"demo":false}]"""
        )
        val t = TripStore(dir).load().single()
        assertNull(t.fuelLiters)
        assertNull(t.score)
        assertNull(t.pricePerLiter)
        assertEquals("Petrol", t.fuelLabel)
    }

    @Test
    fun `derived trip figures`() {
        val t = trip(0)
        assertEquals(600, t.durationSeconds)
        assertEquals(66.67, t.avgSpeedKmh, 0.01)
        assertEquals(6.0, t.litersPer100Km!!, 1e-9)
        assertEquals(0.6 * 1.86, t.cost(null)!!, 1e-9)
        assertEquals(0.6 * 1.86, t.cost(9.99)!!, 1e-9) // the price saved with the trip wins
        assertEquals(0.6, t.copy(pricePerLiter = null).cost(1.0)!!, 1e-9)
        assertNull(t.copy(pricePerLiter = null).cost(null))
        assertNull(t.copy(distanceKm = 0.2).litersPer100Km)
    }

    @Test
    fun `reads a trip log with route`() {
        val f = tmp.newFile("trip.csv")
        f.writeText(
            "time,elapsed_s,speed_kmh,rpm,throttle_pct,load_pct,coolant_c,intake_c,maf_gs,fuel_level_pct,battery_v,lat,lon\n" +
                "2026-12-02 08:30:00,0,0.0,800.0,0.0,20.0,40.0,14.0,2.0,65.0,14.10,51.468600,-0.361300\n" +
                "2026-12-02 08:30:01,1,12.5,1500.0,30.0,45.0,40.1,14.0,5.0,65.0,14.12,,\n" +
                "2026-12-02 08:30:02,2,20.0,2000.0" // partly written last line
        )
        val log = TripLog.read(f)!!
        assertEquals(2, log.size)
        assertEquals(12.5f, log.speed[1])
        assertEquals(51.4686, log.lat[0], 1e-9)
        assertTrue(log.lat[1].isNaN())
        assertFalse(log.hasRoute)
    }

    @Test
    fun `reads a log from before routes were recorded`() {
        val f = tmp.newFile("old.csv")
        f.writeText(
            "time,elapsed_s,speed_kmh,rpm,throttle_pct,load_pct,coolant_c,intake_c,maf_gs,fuel_level_pct,battery_v\n" +
                "2026-11-17 14:03:49,0,71.0,3143.2,38.1,42.5,88.0,32.0,16.3,62.0,14.10\n" +
                "2026-11-17 14:03:50,1,84.0,3237.6,68.6,66.9,88.1,32.1,,62.0,\n"
        )
        val log = TripLog.read(f)!!
        assertEquals(2, log.size)
        assertTrue(log.maf[1].isNaN())
        assertTrue(log.battery[1].isNaN())
        assertTrue(log.lat.all { it.isNaN() })
    }

    @Test
    fun `missing or tiny logs give null`() {
        assertNull(TripLog.read(File(tmp.root, "nope.csv")))
        val f = tmp.newFile("one.csv")
        f.writeText("header\n2026-12-02 08:30:00,0,0,800,0,20,40,14,2,65,14.1\n")
        assertNull(TripLog.read(f))
    }
}
