package com.game.maths

import org.junit.Assert.*
import org.junit.Test

class OrbitFrameClockTest {
    @Test fun refreshRateNeverChangesTheSimulation() {
        for (fps in listOf(24, 30, 60, 90, 120, 144)) {
            val clock = OrbitFrameClock()
            var prev = 0L
            var ticks = 0
            for (frame in 1..fps * 3) {
                val now = frame * 1_000_000_000L / fps
                ticks += clock.advance(now - prev)
                assertTrue(clock.fraction >= 0f && clock.fraction < 1f)
                assertEquals(now.toDouble() / OrbitFrameClock.STEP_NS, ticks.toDouble() + clock.fraction, .00001)
                prev = now
            }
            assertEquals(60, ticks)
        }
    }

    @Test fun pauseKeepsTheLastPoseAndANewActionStartsFromRest() {
        val clock = OrbitFrameClock()
        assertEquals(0, clock.advance(37_500_000))
        assertEquals(.75f, clock.fraction, 1e-6f)
        assertEquals(0, clock.advance(-1))
        assertEquals(1, clock.advance(12_500_000))
        assertEquals(0f, clock.fraction, 1e-6f)
        assertEquals(0, clock.advance(49_999_999))
        assertTrue(clock.fraction < 1f)
        assertEquals(4, clock.advance(1_000_000_000))
        clock.clear()
        assertEquals(0f, clock.fraction, 1e-6f)
        assertEquals(0, clock.advance(1))
    }
}
