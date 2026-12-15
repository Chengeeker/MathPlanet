package com.game.maths

import com.game.maths.DefensePlant.*
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlantStackTest {
    private val fields = listOf(DefenseBattlefield.DAY_POOL, DefenseBattlefield.ROOFTOP)

    private fun cannon(field: DefenseBattlefield) = DefenseEngine(Random(7), field).apply {
        start()
        plants.clear()
        for (col in 3..4) {
            plants += DefensePlantUnit(if (field.hasPool) LILYPAD else FLOWERPOT, 2, col)
            plants += DefensePlantUnit(KERNEL, 2, col)
        }
        grantSun(COB.cost)
        select(COB)
        tapCell(2, 4)
        assertEquals(3, plants.single { it.type == COB }.col)
        assertTrue(plants.none { it.type == KERNEL })
    }

    private fun DefenseEngine.assertBasesIntact() {
        val base = if (battlefield.hasPool) LILYPAD else FLOWERPOT
        val supports = plants.filter { it.row == 2 && it.type == base }
        assertEquals(battlefield.name, listOf(3, 4), supports.map { it.col }.sorted())
        assertTrue(battlefield.name, supports.all { it.health == base.health })
    }

    @Test fun shovelingEitherHalfRemovesOnlyTheCannon() {
        for (field in fields) for (col in 3..4) {
            val game = cannon(field)
            game.toggleShovel()
            game.tapCell(2, col)
            assertTrue("$field col=$col", game.plants.none { it.type == COB })
            game.assertBasesIntact()
        }
    }

    @Test fun approachingFromTheRightBitesTheCannonBeforeItsSupport() {
        for (field in fields) {
            val game = cannon(field)
            game.specialEnemy(if (field.hasPool) ZombieKind.DUCK else ZombieKind.DRIFTER, 2, 4.8f)
            repeat(2) { game.step(100L, DefenseDifficulty.RELAXED) }
            assertEquals(field.name, COB.health - 20, game.plants.single { it.type == COB }.health)
            game.assertBasesIntact()
        }
    }

    // A projectile already in flight targets a tile, even if its occupant was upgraded.
    private fun DefenseEngine.landBall(col: Int) {
        zombieShots += DefenseZombieShot(2, 8, 2, col, remainingMs = 100L, damage = 50)
        step(100L, DefenseDifficulty.RELAXED)
        assertTrue(zombieShots.isEmpty())
    }

    @Test fun aBallLandingOnEitherHalfHitsTheSameCannon() {
        for (field in fields) for (col in 3..4) {
            val game = cannon(field)
            game.landBall(col)
            assertEquals("$field col=$col", COB.health - 50, game.plants.single { it.type == COB }.health)
            game.assertBasesIntact()
        }
    }

    @Test fun umbrellaCoverageUsesTheLandingTileOnTheRightHalf() {
        for (col in listOf(2, 5)) {
            val game = cannon(DefenseBattlefield.ROOFTOP)
            game.plants += DefensePlantUnit(FLOWERPOT, 1, col)
            game.plants += DefensePlantUnit(UMBRELLA, 1, col)
            game.landBall(4)
            val damage = if (col == 5) 0 else 50
            assertEquals("umbrella col=$col", COB.health - damage, game.plants.single { it.type == COB }.health)
            game.assertBasesIntact()
        }
    }
}
