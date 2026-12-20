package com.game.maths

import org.junit.Assert.*
import org.junit.Test

class OrbitFrameClockTest {
    @Test fun refreshRateNeverChangesTheSimulation() {
        for (kind in OrbitKind.entries) for (fps in listOf(20, 24, 30, 60, 90, 120, 144)) {
            val clock = OrbitFrameClock(kind)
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
        val clock = OrbitFrameClock(OrbitKind.SIEGE)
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

    @Test fun aSlowDrawCannotSkipAContactAndThenPlayItsSoundAtRest() {
        for (lead in listOf(0L, 24L, 49L)) {
            val game = PetGame(1, 8, "")
            game.enter(PetStop.SWORD)
            game.earn()
            val move = game.forecast(PetAction.POKE)
            val turn = PetTurn(PetAction.POKE, null, game.intent, move, game.targetHp)
            assertTrue(turn.counters && move.taken > 0)
            val before = game.hp
            game.move(PetAction.POKE)
            assertEquals(GameCue.SWIPE, game.cues.take())
            val clock = OrbitFrameClock(OrbitKind.PET)
            assertEquals(0, clock.advance(lead * 1_000_000))
            val contacts = mutableListOf<Int>()
            repeat(PetGame.FRAMES) {
                val ticks = clock.advance(200_000_000L)
                assertEquals(1, ticks)
                repeat(ticks) { game.advance() }
                val sound = game.cues.take()
                if (sound != null) {
                    contacts += game.frame
                    val target = game.frame == PET_CONTACT
                    val attacker = if (target) game.active else game.target
                    assertEquals(GameCue.petHit(attacker.type), sound)
                    assertTrue(turn.pose(game.frame + clock.fraction, target).hurt)
                }
            }
            assertEquals(listOf(PET_CONTACT, PET_RETURN_HIT), contacts)
            assertEquals(before - move.taken, game.hp)
            assertEquals(1, game.turns)
            assertFalse(game.running)
        }
    }

    @Test fun lateDrawsPreserveFootstepsAndVolleysWithoutSlowingRealTimeGames() {
        for (kind in OrbitKind.entries) {
            val clock = OrbitFrameClock(kind)
            assertEquals(0, clock.advance(36_000_000L))
            val count = clock.advance(450_000_000L)
            when (kind) {
                OrbitKind.SIEGE, OrbitKind.BEACON -> assertEquals(4, count)
                OrbitKind.TRIBE -> assertEquals(2, count)
                else -> assertEquals(1, count)
            }
            // Don't carry a second backlog to the next otherwise normal draw.
            assertEquals(1, clock.advance(16_000_000L))
            assertEquals(.04f, clock.fraction, .00001f)
        }
    }
}
