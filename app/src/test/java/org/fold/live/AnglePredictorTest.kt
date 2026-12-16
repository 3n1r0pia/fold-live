package org.fold.live

import org.junit.Assert.*
import org.junit.Test

class AnglePredictorTest {
    @Test fun offChangesNothing() {
        val p = AnglePredictor()
        for (t in 0L..400L step 8) assertEquals(40f + (t / 40) * 3f, p.target(40f + (t / 40) * 3f, t, 0), 0f)
    }
    @Test fun steadyMovementLeadsBetweenReadings() {
        val p = AnglePredictor()
        var last = 0f
        // 3 degrees every 40 ms = 75 deg/s, read every 8 ms.
        for (t in 0L..400L step 8) {
            val raw = 30f + (t / 40) * 3f
            val out = p.target(raw, t, 1)
            assertTrue("never behind the reading", out >= raw - 0.001f)
            assertTrue("lead is capped", out - raw <= AnglePredictor.MAX_LEAD + 0.001f)
            assertTrue("never goes backwards while moving", out >= last - 0.001f)
            last = out
        }
        assertTrue("moves between two readings", p.target(30f + 10 * 3f, 416, 1) > 30f + 10 * 3f)
    }
    @Test fun stoppedHingeSettlesOnTheLastReading() {
        val p = AnglePredictor()
        for (t in 0L..200L step 8) p.target(30f + (t / 40) * 3f, t, 1)
        val rest = 30f + (200 / 40) * 3f
        assertEquals(rest, p.target(rest, 200 + 200, 1), 0.001f)
    }
    @Test fun reversalDropsTheLeadAtOnce() {
        val p = AnglePredictor()
        for (t in 0L..200L step 8) p.target(30f + (t / 40) * 3f, t, 1)
        val before = 30f + 5 * 3f
        val out = p.target(before - 3f, 240, 1)
        assertTrue("goes the new way", out <= before - 3f + 1.5f)
    }
    @Test fun jumpsAndMissingReadingsAreNotPredicted() {
        val p = AnglePredictor()
        p.target(10f, 0, 1)
        assertEquals(100f, p.target(100f, 40, 1), 0f)
        assertTrue(p.target(Float.NaN, 80, 1).isNaN())
    }
}
