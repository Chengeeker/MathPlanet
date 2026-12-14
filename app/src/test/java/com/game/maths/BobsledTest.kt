package com.game.maths

import com.game.maths.ZombieKind.BOBSLED
import com.game.maths.ZombieKind.DRIFTER
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class BobsledTest {
    private fun game(): DefenseEngine {
        val level = checkNotNull(GardenLevels.get("MINI_13"))
        return DefenseEngine(Random(17), level.field, gardenLevel = level).apply { start() }
    }

    private fun DefenseEngine.tick(ms: Long = 100L) = step(ms, DefenseDifficulty.RELAXED)

    @Test fun sledChallengeUsesTheActualIceTrailAndDismountsBeforeTheCleaner() {
        val g = game()
        repeat(350) { g.tick() }
        val row = g.zombies.single { it.type == BOBSLED }.row
        assertTrue(g.zombies.any { it.type == ZombieKind.ZAMBONI && it.row == row })
        repeat(72) { g.tick() }
        assertTrue(row in g.mowerRows)
        assertEquals(listOf(0, 1, 2, 3), g.zombies.filter { it.row == row && it.sledSeat >= 0 }.map { it.sledSeat })
        assertFalse(g.finished)
        assertEquals(0, g.garden!!.kills)
    }

    @Test fun breakingTheSledTransfersHealthStatusAndBudgetWithoutAFreeKill() {
        val g = game()
        val sled = g.specialEnemy(BOBSLED, 0, 6f)
        sled.spawnBudgetCost = 3
        g.shots += DefenseShot(0, 5.95f, 320, true, pierces = true)
        g.tick(10)
        assertEquals(listOf(0, 1, 2, 3), g.zombies.map { it.sledSeat })
        assertEquals(4, g.zombies.distinctBy { it.id }.size)
        assertTrue(g.zombies.all { it.type == DRIFTER && it.armor == 0 && it.slowedMs > 0 })
        assertEquals(listOf(170, 190, 190, 190), g.zombies.map { it.health })
        assertEquals(3, g.zombies.sumOf { it.spawnBudgetCost })
        assertEquals(0, g.garden!!.kills)
        g.tick(10)
        assertEquals(170, g.zombies.first().health)
        g.shots.clear()
        g.nutImpact(g.zombies.first(), NutKind.NORMAL)
        g.tick()
        assertEquals(1, g.garden!!.kills)
        assertEquals(listOf(1, 2, 3), g.zombies.map { it.sledSeat })
    }

    @Test fun leavingIceReleasesFourWalkersWhoCanStopAndBiteIndependently() {
        val g = game()
        val wall = DefensePlantUnit(DefensePlant.WALL, 0, 4)
        g.plants += wall
        g.specialEnemy(BOBSLED, 0, 5.22f)
        g.tick()
        assertEquals(4, g.zombies.size)
        assertEquals(760, g.zombies.sumOf { it.totalHealth })
        assertTrue(g.zombies.zipWithNext().all { (a, b) -> b.x - a.x > .45f })
        val lastX = g.zombies.last().x
        repeat(12) { g.tick() }
        assertTrue(g.zombies.first().biting)
        assertTrue(wall.health < DefensePlant.WALL.health)
        assertTrue(g.zombies.last().x < lastX)
        assertFalse(g.zombies.last().biting)
    }

    @Test fun expiringIceKeepsStunnedPassengersFrozenAndDoesNotRespawnThem() {
        val g = game()
        g.specialEnemy(BOBSLED, 0, 5.6f).stunnedMs = 1_000
        g.iceTrails[0 to 5] = g.elapsedMs + 200
        g.tick()
        assertEquals(BOBSLED, g.zombies.single().type)
        g.tick()
        assertEquals(4, g.zombies.size)
        val positions = g.zombies.map { it.x }
        g.tick()
        assertEquals(positions, g.zombies.map { it.x })
        assertTrue(g.zombies.all { it.stunnedMs > 0 })
    }

    @Test fun rowBlastAndCleanerRemoveTheIntactTeamWithoutGhostWalkers() {
        val g = game()
        g.specialEnemy(BOBSLED, 0, 7f)
        g.plants += DefensePlantUnit(DefensePlant.JALAPENO, 0, 1)
        repeat(12) { g.tick() }
        assertTrue(g.zombies.isEmpty())
        assertTrue(g.iceTrails.keys.none { it.first == 0 })
        assertEquals(1, g.garden!!.kills)
        g.iceTrails[1 to 0] = g.elapsedMs + 2_000
        g.specialEnemy(BOBSLED, 1, .35f)
        repeat(5) { g.tick() }
        assertTrue(g.zombies.isEmpty())
        assertFalse(1 in g.mowerRows)
        assertEquals(1, g.garden!!.kills)
    }
}
