package com.game.maths

import com.game.maths.ZombieKind.GIANT
import com.game.maths.ZombieKind.IMP
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefenseGiantTest {
    private fun game(field: DefenseBattlefield = DefenseBattlefield.DAY_LAWN) =
        DefenseEngine(Random(7), field).apply { start() }

    private fun DefenseEngine.advance(ms: Long) {
        var left = ms
        while (left > 0L) {
            val dt = minOf(left, 100L)
            step(dt, DefenseDifficulty.RELAXED)
            left -= dt
        }
    }

    // Resolve damage through the combat loop, including deaths on the release frame.
    private fun DefenseEngine.hit(giant: DefenseZombieUnit, damage: Int) {
        shots += DefenseShot(giant.row, giant.x, damage, false)
        advance(1L)
    }

    @Test fun onePointAboveHalfWaitsAndExactlyHalfStartsOneThrow() {
        val g = game()
        val giant = g.specialEnemy(GIANT, 2, 7f)
        g.hit(giant, GIANT.health / 2 - 1)
        g.advance(GIANT_WINDUP_MS)
        assertEquals(0L, giant.throwMs)
        assertFalse(giant.summoned)

        g.hit(giant, 1)
        assertEquals(GIANT.health / 2, giant.health)
        assertEquals(GIANT_WINDUP_MS, giant.throwMs)
        val start = giant.x
        g.advance(GIANT_WINDUP_MS - 1L)
        assertEquals(1L, giant.throwMs)
        assertFalse(giant.summoned)
        assertTrue(g.zombies.none { it.type == IMP })
        g.advance(1L)
        val imp = g.zombies.single { it.type == IMP }
        assertTrue(giant.summoned)
        assertEquals(0L, giant.throwMs)
        assertEquals(giant.row, imp.row)
        assertEquals(start + .4f, imp.jumpStartX, .001f)
        assertTrue(imp.x < start)
        assertEquals(IMP_FLIGHT_MS, imp.jumpingMs)
        assertEquals(IMP_FLIGHT_MS, imp.jumpDurationMs)

        g.hit(giant, 20)
        g.advance(2 * GIANT_WINDUP_MS + IMP_FLIGHT_MS)
        assertEquals(0L, giant.throwMs)
        assertEquals(imp.id, g.zombies.single { it.type == IMP }.id)
    }

    @Test fun oneHeavyHitCanCrossHalfHealthAndStillTriggerTheThrow() {
        val g = game()
        val giant = g.specialEnemy(GIANT, 2, 7f)
        g.hit(giant, DefensePlant.CHERRY.damage)
        assertTrue(giant.health in 1 until GIANT.health / 2)
        g.advance(GIANT_WINDUP_MS)
        assertTrue(giant.summoned)
        assertEquals(1, g.zombies.count { it.type == IMP })
    }

    @Test fun scaledGiantUsesItsOwnStartingHealth() {
        val g = game()
        val giant = DefenseZombieUnit(100, GIANT, 2, 7f, health = GIANT.health / 4)
        g.zombies += giant
        g.advance(GIANT_WINDUP_MS)
        assertFalse(giant.summoned)
        assertEquals(0L, giant.throwMs)
        g.hit(giant, giant.spawnHealth / 2)
        g.advance(GIANT_WINDUP_MS)
        assertTrue(giant.summoned)
    }

    @Test fun giantCanThrowFromTheSixthColumnButNotTheFifth() {
        for (x in listOf(4.99f, 5f)) {
            val g = game()
            val giant = g.specialEnemy(GIANT, 2, x)
            g.hit(giant, GIANT.health / 2)
            g.advance(GIANT_WINDUP_MS)
            assertEquals(x >= 5f, giant.summoned)
            assertEquals(x >= 5f, g.zombies.any { it.type == IMP })
        }
    }

    @Test fun roofLandingIsOneColumnToTheRightOfLawnLanding() {
        for (field in listOf(DefenseBattlefield.DAY_LAWN, DefenseBattlefield.ROOFTOP)) {
            val g = game(field)
            val giant = g.specialEnemy(GIANT, 2, 7.5f)
            g.hit(giant, GIANT.health / 2)
            g.advance(GIANT_WINDUP_MS)
            val imp = g.zombies.single { it.type == IMP }
            assertEquals(if (field.roof) 3.5f else 2.5f, imp.x, .001f)
        }
    }

    @Test fun lethalFirstHitNeverStartsAThrow() {
        val g = game()
        val giant = g.specialEnemy(GIANT, 2, 7f)
        g.hit(giant, giant.health)
        g.advance(GIANT_WINDUP_MS)
        assertFalse(giant.summoned)
        assertTrue(g.zombies.isEmpty())
    }

    @Test fun killingTheGiantJustBeforeReleaseCancelsTheThrow() {
        val g = game()
        val giant = g.specialEnemy(GIANT, 2, 7f)
        g.hit(giant, GIANT.health / 2)
        g.advance(GIANT_WINDUP_MS - 1L)
        assertEquals(1L, giant.throwMs)
        g.hit(giant, giant.health)
        g.advance(IMP_FLIGHT_MS)
        assertFalse(giant.summoned)
        assertTrue(g.zombies.isEmpty())
    }

    @Test fun freezePausesTheWindupAndThawResumesIt() {
        val g = game()
        val giant = g.specialEnemy(GIANT, 2, 7f)
        g.hit(giant, GIANT.health / 2)
        g.advance(200L)
        val remaining = giant.throwMs
        assertTrue(remaining in 1L until GIANT_WINDUP_MS)
        giant.stunnedMs = 1_000L
        g.advance(1_000L)
        assertEquals(remaining, giant.throwMs)
        assertTrue(g.zombies.none { it.type == IMP })
        g.advance(remaining)
        assertTrue(giant.summoned)
        assertEquals(1, g.zombies.count { it.type == IMP })
    }

    @Test fun releasedImpDoesNotBiteInFlightAndActsIndependentlyAfterLanding() {
        val g = game()
        val giant = g.specialEnemy(GIANT, 2, 7f)
        g.hit(giant, GIANT.health / 2)
        g.advance(GIANT_WINDUP_MS)
        val imp = g.zombies.single { it.type == IMP }
        val landing = imp.x
        val wall = DefensePlantUnit(DefensePlant.WALL, imp.row, landing.toInt())
        g.plants += wall
        g.hit(giant, giant.health)
        assertFalse(giant in g.zombies)
        g.advance(imp.jumpingMs - 1L)
        assertEquals(1L, imp.jumpingMs)
        assertFalse(imp.biting)
        assertEquals(DefensePlant.WALL.health, wall.health)
        assertEquals(landing, imp.x, .001f)
        g.advance(401L)
        assertEquals(0L, imp.jumpingMs)
        assertTrue(imp in g.zombies && wall.health < DefensePlant.WALL.health)
        g.plants.remove(wall)
        g.advance(300L)
        assertTrue(imp.x < landing)
    }
}
