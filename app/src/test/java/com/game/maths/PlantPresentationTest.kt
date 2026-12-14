package com.game.maths

import com.game.maths.DefensePlant.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class PlantPresentationTest {
    private fun night() = DefenseEngine(Random(17), DefenseBattlefield.NIGHT_LAWN).apply { start() }
    private fun DefenseEngine.advance(ms: Int) = repeat(ms/10) { step(10L, DefenseDifficulty.RELAXED) }

    @Test fun gloomCoversAllNineCellsButNoFourthColumnOrFourthRow() {
        val p = DefensePlantUnit(GLOOM, 2, 4)
        for (r in 0..4) for (c in 0..8) for (offset in listOf(.01f,.5f,.99f)) {
            val z = DefenseZombieUnit(1, ZombieKind.DRIFTER, r, c+offset)
            assertEquals(r in 1..3 && c in 3..5, p.inNineCells(z))
        }
    }

    @Test fun gloomHitsFourTimesAndDoesNotHitUnreachableOrFriendlyUnits() {
        val g = night()
        val plant = DefensePlantUnit(GLOOM, 2, 4, awake = true, elapsedMs = 1890L)
        g.plants += plant
        val enemy = g.specialEnemy(ZombieKind.DRIFTER, 1, 5.88f)
        val air = g.specialEnemy(ZombieKind.BALLOON, 3, 5.22f)
        val ally = g.specialEnemy(ZombieKind.DRIFTER, 3, 3.1f).apply { friendly = true }
        val outside = g.specialEnemy(ZombieKind.DRIFTER, 0, 4.5f)
        g.advance(10)
        assertEquals(170, enemy.health)
        g.advance(720)
        assertEquals(110, enemy.health)
        assertEquals(0, plant.fumesLeft)
        for (z in listOf(air, ally, outside)) assertEquals(z.type.health, z.health)
        g.advance(1000)
        assertEquals(110, enemy.health)
    }

    @Test fun sunCapGrowthUsesAwakeTimeAndChangesBothRewardAndAppearance() {
        val g = night()
        val p = DefensePlantUnit(SUNSHROOM, 1, 3, ageMs=119_950L, elapsedMs=23_990L, awake=true)
        g.plants += p
        g.advance(10)
        assertFalse(p.mature)
        assertEquals(if (g.stars.last().largeSun) 75 else 15, g.stars.last().value)
        p.awake = false
        g.advance(100)
        assertFalse(p.mature)
        p.awake = true
        p.elapsedMs = 23_960
        g.advance(40)
        assertTrue(p.mature)
        assertEquals(if (g.stars.last().largeSun) 75 else 25, g.stars.last().value)
    }

    @Test fun shyCapStandsUpAsSoonAsTheLastThreatIsGone() {
        val g = night()
        val p = DefensePlantUnit(SCAREDY, 1, 2, awake=true)
        g.plants += p
        g.specialEnemy(ZombieKind.DRIFTER, 2, 3.88f)
        g.advance(10)
        assertTrue(p.frightened)
        g.zombies.clear()
        g.advance(10)
        assertFalse(p.frightened)
    }

    @Test fun doubleSharesOneMouthAndTheRearShooterHasItsOwnHeight() {
        fun mouth(t: DefensePlant, i: Int, d: Float = 1f) = DefenseShot(1, 3f, 20, false,
            sourceType = t, burstIndex = i, direction = d).plantMuzzle()
        assertEquals(mouth(DOUBLE,0),mouth(DOUBLE,1))
        assertTrue(mouth(SPLITPEA,0,-1f).y < mouth(SPLITPEA,0).y)
        assertTrue(mouth(FUME,0).y < -.4f)
        assertTrue(mouth(PUFF,0).x < .60f)
    }
}
