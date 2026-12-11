package com.obddash.trips

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DrivingScoreTest {

    private fun score(samples: List<Pair<Float?, Float?>>, redline: Float = 6500f): Pair<DrivingScore?, ScoreCalc> {
        val calc = ScoreCalc(redline)
        samples.forEachIndexed { i, (speed, rpm) -> calc.add(i.toFloat(), speed, rpm) }
        return calc.result(calc.distanceKm) to calc
    }

    private fun steady(seconds: Int, speed: Float = 60f, rpm: Float = 2000f) = List(seconds) { speed to rpm }

    /** Speed changing by [step] km/h a second (6 km/h/s ≈ 1.7 m/s², well inside normal driving). */
    private fun ramp(from: Int, to: Int, step: Int = 6) =
        (if (from < to) (from..to step step) else (from downTo to step step)).map { it.toFloat() to 2000f }

    @Test
    fun `smooth drive scores 100`() {
        val (s, calc) = score(steady(120))
        assertEquals(100, s!!.score)
        assertEquals(0, s.hardBrakes)
        assertEquals(0, s.hardAccels)
        assertEquals(2.0, calc.distanceKm, 0.05) // 119 s at 60 km/h
        assertEquals("Smooth", s.rating)
    }

    @Test
    fun `under a minute is not scored`() {
        assertNull(score(steady(50)).first)
    }

    @Test
    fun `a hard stop counts once however long it lasts`() {
        // 60 → 40 → 20 → 0 km/h: about -5.6 m/s² for three seconds in a row.
        val samples = steady(60) + listOf(40f to 1500f, 20f to 1200f, 0f to 800f) + ramp(0, 60) + steady(60)
        val (s, calc) = score(samples)
        assertEquals(1, s!!.hardBrakes)
        assertEquals(94, s.score)
        assertEquals(DrivingEvent.Kind.HARD_BRAKE, calc.events.single().kind)
    }

    @Test
    fun `hard acceleration costs 4 points`() {
        val samples = steady(60, speed = 0f, rpm = 800f).take(5) + listOf(15f to 3000f, 30f to 3500f) + steady(80)
        val (s, _) = score(samples)
        assertEquals(1, s!!.hardAccels)
        assertEquals(96, s.score)
    }

    @Test
    fun `gentle acceleration is not an event`() {
        val ramp = (0..60 step 6).map { it.toFloat() to 2000f } // ~1.7 m/s²
        val (s, _) = score(ramp + steady(80))
        assertEquals(0, s!!.hardAccels)
    }

    @Test
    fun `time at high revs costs a point per 10 s`() {
        // 0.75 × 6500 = 4875 rpm threshold; 100 s above it.
        val samples = steady(20) + steady(100, rpm = 5000f)
        val (s, _) = score(samples)
        assertEquals(100, s!!.highRpmSeconds)
        assertEquals(90, s.score)
    }

    @Test
    fun `idling over 20 percent is penalised`() {
        // Half the trip stopped with the engine running: (50 − 20) / 2 = 15 points.
        val samples = steady(51) + ramp(60, 0) + steady(60, speed = 0f, rpm = 800f)
        val (s, _) = score(samples)
        assertEquals(0, s!!.hardBrakes)
        assertEquals(50, s.idlePercent)
        assertEquals(85, s.score)
    }

    @Test
    fun `gaps in the log are not read as acceleration`() {
        val calc = ScoreCalc(6500f)
        for (t in 0 until 70) calc.add(t.toFloat(), 0f, 800f)
        calc.add(80f, 100f, 3000f) // 10 s gap: lost connection, not a 0–100 launch
        for (t in 81 until 150) calc.add(t.toFloat(), 100f, 3000f)
        assertEquals(0, calc.result(calc.distanceKm)!!.hardAccels)
    }

    @Test
    fun `missing speed readings are tolerated`() {
        val samples = List(90) { (if (it % 3 == 0) null else 50f) to 2000f }
        val (s, _) = score(samples)
        assertEquals(100, s!!.score)
    }

    @Test
    fun `long trips are not punished for more chances to brake`() {
        // Each hard stop costs 6 points × 10 km / trip distance once the trip is past 10 km.
        val stop = listOf(40f to 1500f, 20f to 1200f, 0f to 800f, 0f to 800f, 20f to 1500f, 40f to 2000f, 60f to 2000f)
        val samples = steady(1200, speed = 100f) + stop + steady(60, speed = 60f)
        val (s, calc) = score(samples)
        assertEquals(1, s!!.hardBrakes)
        val expected = (100 - 6 * 10.0 / calc.distanceKm).toInt()
        assertEquals(expected.toFloat(), s.score.toFloat(), 1f)
    }

    @Test
    fun `json round trip`() {
        val s = DrivingScore(score = 76, hardAccels = 3, hardBrakes = 4, highRpmSeconds = 13, idleSeconds = 200, totalSeconds = 1000)
        assertEquals(s, DrivingScore.fromJson(s.toJson()))
        assertEquals(20, s.idlePercent)
        assertEquals("Good", s.rating)
    }
}
