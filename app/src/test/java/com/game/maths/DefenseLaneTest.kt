package com.game.maths

import com.game.maths.DefensePlant.*
import com.game.maths.ZombieKind.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class DefenseLaneTest {
    private fun game(field: DefenseBattlefield = DefenseBattlefield.DAY_LAWN) =
        DefenseEngine(Random(7), field).apply { start() }

    private fun DefenseEngine.ticks(n: Int = 1) {
        repeat(n) { step(100L, DefenseDifficulty.RELAXED) }
    }

    @Test fun highSpikeClearsTheFrontEnemyThenCactusContractsAndResumesGroundFire() {
        val g = game()
        val cactus = DefensePlantUnit(CACTUS, 1, 1, elapsedMs = CACTUS.intervalMs)
        g.plants += cactus
        val front = g.specialEnemy(DRIFTER, 1, 4f)
        val air = g.specialEnemy(BALLOON, 1, 6f)
        g.ticks()
        assertTrue(cactus.stretch > 0f && cactus.stretch < 1f)
        assertTrue(g.shots.isEmpty())
        g.ticks(3)
        assertEquals(1f, cactus.stretch, 0f)
        val spike = g.shots.single()
        assertTrue(spike.highSpike)
        assertTrue(spike.plantMuzzle().y < spike.copy(highSpike = false).plantMuzzle().y)
        g.ticks(10)
        assertEquals(DRIFTER.health, front.health)
        assertFalse(air.airborne)
        assertTrue(air.fallingMs > 0L)
        assertEquals(BALLOON.health, air.health)
        g.ticks(14)
        assertEquals(0f, cactus.stretch, 0f)
        assertEquals(0L, air.fallingMs)
        assertEquals(DRIFTER.shape, air.bodyShape)
        assertTrue(front.health < DRIFTER.health)
    }

    @Test fun lowSpikeCannotChangeAltitudeOrHitTheNextLane() {
        val g = game()
        val cactus = DefensePlantUnit(CACTUS, 1, 2, elapsedMs = CACTUS.intervalMs)
        g.plants += cactus
        g.specialEnemy(BALLOON, 1, .9f)
        g.specialEnemy(BALLOON, 2, 5f)
        val ground = g.specialEnemy(DRIFTER, 1, 6f)
        g.ticks()
        assertEquals(0f, cactus.stretch, 0f)
        val late = g.specialEnemy(BALLOON, 1, 4f)
        g.ticks(9)
        assertTrue(late.airborne)
        assertEquals(DRIFTER.health - CACTUS.damage, ground.health)
    }

    @Test fun landedZombieCanBeShotAndBitesWhileBloverOnlyRemovesFlyingOnes() {
        val g = game()
        val wall = DefensePlantUnit(WALL, 1, 3)
        g.plants += wall
        val landed = g.specialEnemy(BALLOON, 1, 3.6f)
        g.shots += DefenseShot(1, 3.4f, 20, false, targetKind = PlantKind.CACTUS, highSpike = true)
        g.ticks(6)
        g.specialEnemy(BALLOON, 2, 8f)
        g.plants += DefensePlantUnit(BLOVER, 0, 1)
        g.shots += DefenseShot(1, 3.1f, 20, false)
        g.ticks(3)
        assertEquals(landed, g.zombies.single())
        assertEquals(BALLOON.health - 20, landed.health)
        assertTrue(wall.health < WALL.health)
    }

    @Test fun cattailPrioritizesAirOverOtherLanesAndPoolLandingIsFatal() {
        val g = game(DefenseBattlefield.DAY_POOL)
        g.plants += DefensePlantUnit(CATTAIL, 2, 2, elapsedMs = CATTAIL.intervalMs)
        g.specialEnemy(DRIFTER, 1, 2.6f)
        val balloon = g.specialEnemy(BALLOON, 3, 6f)
        g.ticks()
        assertEquals(2, g.shots.count { it.homing && it.targetId == balloon.id })
        assertTrue(g.shots.last().delayMs > 0L)
        g.ticks(13)
        assertFalse(balloon in g.zombies)
    }

    @Test fun regularMinerIsUndergroundFromItsFirstFrameAndTurnsWithoutStartingTheMower() {
        val g = game()
        val rear = DefensePlantUnit(SUN, 1, 0)
        g.plants += rear
        g.plants += DefensePlantUnit(PEA, 1, 3)
        g.plants += DefensePlantUnit(SPIKEWEED, 1, 5)
        val miner = g.specialEnemy(DIGGER, 1, 9.1f)
        assertTrue(miner.underground)
        repeat(104) {
            val prev = miner.x
            g.ticks()
            assertTrue(miner.underground && miner.x < prev && prev - miner.x < .1f)
            assertTrue(g.shots.isEmpty())
        }
        assertEquals(miner.spawnHealth, miner.totalHealth)
        g.ticks()
        assertTrue(!miner.underground && miner.emergingMs > 0L)
        assertEquals(.2f, miner.x, .001f)
        g.ticks(49)
        assertTrue(miner.returning)
        assertEquals(SUN.health, rear.health)
        g.ticks(5)
        assertTrue(rear.health < SUN.health)
        assertTrue(1 in g.mowerRows)
    }

    @Test fun magnetPullsThePickAcrossLanesAndMinerKeepsGoingLeftFromHere() {
        val g = game()
        g.plants += DefensePlantUnit(MAGNET, 0, 2, awake = true)
        val miner = g.specialEnemy(DIGGER, 2, 5.5f)
        g.ticks()
        assertFalse(miner.underground)
        assertEquals(5.5f, miner.x, .001f)
        assertTrue(miner.equipmentRemoved)
        g.ticks(13)
        assertTrue(!miner.returning && miner.x < 5.5f && miner.x > 5f)
    }

    @Test fun armedMineHitsBuriedMinerButGroundContactAndFlyingBalloonsDoNotInteract() {
        val g = game()
        g.plants += DefensePlantUnit(MINE, 1, 4, armed = true)
        val balloon = g.specialEnemy(BALLOON, 1, 4.5f)
        g.specialEnemy(DIGGER, 1, 4.5f)
        g.ticks()
        assertEquals(balloon, g.zombies.single())
        assertTrue(g.plants.isEmpty())
        for (plant in listOf(HYPNO, CHOMPER, SQUASH, SPIKEWEED, TANGLE)) {
            val h = game()
            h.plants += DefensePlantUnit(plant, 1, 3, awake = true)
            val air = h.specialEnemy(BALLOON, 1, 4.2f)
            val buried = h.specialEnemy(DIGGER, 1, 4.2f)
            h.ticks(12)
            for (unit in listOf(air, buried)) {
                assertTrue(plant.name, unit in h.zombies && unit.isEnemy)
                assertEquals(plant.name, unit.spawnHealth, unit.totalHealth)
            }
            assertEquals(plant, h.plants.single().type)
        }
    }

    @Test fun dancersReplaceOnlyMissingNeighborsAndNeverSummonIntoThePool() {
        val g = game(DefenseBattlefield.DAY_POOL)
        val lead = g.specialEnemy(DANCER, 1, 6f)
        repeat(2) {
            lead.specialMs = 7_900L
            g.ticks()
            assertEquals(3, g.zombies.count { it.type == BACKUP })
            assertTrue(g.zombies.none { it.row == 2 })
        }
        val removed = g.zombies.first { it.row == 0 }
        removed.health = 0
        lead.specialMs = 7_900L
        g.ticks()
        assertEquals(3, g.zombies.count { it.type == BACKUP })
        assertTrue(g.zombies.single { it.row == 0 }.id != removed.id)
    }
}
