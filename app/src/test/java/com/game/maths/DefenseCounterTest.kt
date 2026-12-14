package com.game.maths

import com.game.maths.DefensePlant.*
import com.game.maths.ZombieKind.*
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DefenseCounterTest {
    private fun game(field: DefenseBattlefield = DefenseBattlefield.DAY_LAWN) =
        DefenseEngine(Random(7), field).apply { start() }

    private fun DefenseEngine.ticks(count: Int = 1) {
        repeat(count) { step(100L, DefenseDifficulty.RELAXED) }
    }

    @Test fun pumpkinDoesNotHideTallNutFromJumpers() {
        for (type in listOf(VAULT, POGO, DOLPHIN)) {
            val g = game(if (type == DOLPHIN) DefenseBattlefield.DAY_POOL else DefenseBattlefield.DAY_LAWN)
            if (type == DOLPHIN) g.plants += DefensePlantUnit(LILYPAD, 2, 4)
            val wall = DefensePlantUnit(TALLNUT, 2, 4)
            val shell = DefensePlantUnit(PUMPKIN, 2, 4)
            g.plants += wall
            g.plants += shell
            val jumper = g.specialEnemy(type, 2, 5f)
            g.ticks(10)
            assertTrue(type.name, jumper.jumped)
            assertEquals(type.name, 0L, jumper.jumpingMs)
            assertTrue(type.name, jumper.x >= 4f)
            assertTrue(type.name, shell.health < PUMPKIN.health)
            assertEquals(type.name, TALLNUT.health, wall.health)
        }
    }

    @Test fun poleAndPogoClearAnArmedMineInNormalPlay() {
        for (type in listOf(VAULT, POGO)) {
            val g = game()
            val mine = DefensePlantUnit(MINE, 2, 4, armed = true)
            g.plants += mine
            val jumper = g.specialEnemy(type, 2, 5f)
            g.ticks()
            assertTrue(type.name, jumper.jumpingMs > 0)
            g.ticks(8)
            assertTrue(type.name, jumper in g.zombies && jumper.x < 4f)
            assertTrue(type.name, mine in g.plants && mine.armed)
        }
    }

    @Test fun aSingleTargetStartsTheWholeThreepeaterVolleyWithinTheLawn() {
        for (row in listOf(0, 2)) {
            val g = game()
            g.plants += DefensePlantUnit(THREEPEATER, row, 1, elapsedMs = THREEPEATER.intervalMs)
            g.specialEnemy(DRIFTER, row + 1, 7f)
            g.ticks()
            val expected = if (row == 0) listOf(0, 1) else listOf(1, 2, 3)
            assertEquals(expected, g.shots.filter { it.sourceType == THREEPEATER }.map { it.row }.sorted())
        }
    }

    @Test fun snowPeaThawsAtFirstTorchAndOnlyIgnitesAtSecondClearingSlowOnImpact() {
        val g = game()
        g.plants += DefensePlantUnit(SNOW, 2, 0, elapsedMs = SNOW.intervalMs)
        // Plant in reverse order so traversal follows the shot, not placement order.
        g.plants += DefensePlantUnit(TORCHWOOD, 2, 4)
        g.plants += DefensePlantUnit(TORCHWOOD, 2, 2)
        val enemy = g.specialEnemy(DRIFTER, 2, 6.3f).apply { slowedMs = 5_000L }
        g.ticks(6)
        val shot = g.shots.single()
        assertFalse(shot.slows)
        assertFalse(shot.burning)
        assertEquals(SNOW.damage, shot.damage)
        g.ticks(5)
        assertTrue(shot.burning)
        assertEquals(2 * SNOW.damage, shot.damage)
        g.ticks(3)
        assertEquals(DRIFTER.health - 2 * SNOW.damage, enemy.health)
        assertEquals(0L, enemy.slowedMs)
    }

    @Test fun magnetWaitsForAnActualTheftBeforeStartingItsFifteenSecondCooldown() {
        val g = game(DefenseBattlefield.NIGHT_LAWN)
        g.plants += DefensePlantUnit(MAGNET, 2, 3, awake = true)
        g.ticks(5)
        val first = DefensePlantUnit(WALL, 1, 4, laddered = true)
        g.plants += first
        g.ticks()
        assertFalse(first.laddered)
        val next = DefensePlantUnit(TALLNUT, 3, 3, laddered = true)
        g.plants += next
        g.ticks(149)
        assertTrue(next.laddered)
        g.ticks()
        assertFalse(next.laddered)
    }

    @Test fun catapultTargetsThePlantClosestToHomeInItsLane() {
        val g = game()
        g.plants += DefensePlantUnit(WALL, 2, 5)
        g.plants += DefensePlantUnit(WALL, 1, 0)
        g.plants += DefensePlantUnit(SUN, 2, 1)
        g.specialEnemy(CATAPULT, 2, 7f).specialMs = CATAPULT_FIRST_MS
        g.ticks()
        val ball = g.zombieShots.single()
        assertEquals(2, ball.targetRow)
        assertEquals(1, ball.targetCol)
    }

    @Test fun onlyAnUmbrellaCoveringTheLeftmostTargetStopsTheBall() {
        for (col in listOf(1, 3)) {
            val g = game(DefenseBattlefield.ROOFTOP)
            // Isolate the umbrella from the winter melon's separate slow effect.
            val melon = DefensePlantUnit(WINTERMELON, 2, 0, awake = false)
            g.plants += melon
            g.plants += DefensePlantUnit(UMBRELLA, 2, col)
            val truck = g.specialEnemy(CATAPULT, 2, 8.85f)
            g.ticks(54)
            assertTrue(g.zombieShots.isEmpty())
            g.ticks()
            val stop = truck.x
            assertEquals(19, truck.ballsLeft)
            g.ticks(7)
            assertEquals(stop, truck.x, 0f)
            assertEquals(if (col == 1) 300 else 250, melon.health)
        }
    }

    @Test fun emptyTruckResumesMovingAndSpikesStopIt() {
        val g = game()
        g.plants += DefensePlantUnit(WALL, 2, 0)
        val truck = g.specialEnemy(CATAPULT, 2, 6.1f).apply {
            ballsLeft = 1
            specialMs = CATAPULT_INTERVAL_MS
        }
        g.ticks()
        assertEquals(0, truck.ballsLeft)
        g.plants += DefensePlantUnit(SPIKEWEED, 2, 5)
        g.ticks(10)
        assertTrue(truck.x < 6.1f)
        assertFalse(truck in g.zombies)
    }

    @Test fun chomperBitesButCannotSwallowAGiant() {
        val g = game()
        g.plants += DefensePlantUnit(CHOMPER, 2, 3)
        val giant = g.specialEnemy(GIANT, 2, 4.5f)
        g.ticks()
        assertEquals(0L, giant.swallowedMs)
        assertTrue(giant.health in 1 until GIANT.health)
        g.ticks(8)
        assertTrue(giant in g.zombies)
    }

    @Test fun hypnoRequiresTheZombieToEatTheExposedMushroom() {
        val g = game(DefenseBattlefield.NIGHT_LAWN)
        val mushroom = DefensePlantUnit(HYPNO, 2, 3, awake = true)
        val shell = DefensePlantUnit(PUMPKIN, 2, 3)
        g.plants += mushroom
        g.plants += shell
        val eater = g.specialEnemy(DRIFTER, 2, 3.7f)
        g.ticks(4)
        assertTrue(shell.health < PUMPKIN.health)
        assertFalse(eater.friendly)
        assertTrue(mushroom in g.plants)
        g.plants.remove(shell)
        g.ticks(32)
        assertTrue(eater.friendly)
        assertFalse(mushroom in g.plants)
    }

    @Test fun shootersIgnoreAlliesAndTheirShotsPassThroughThem() {
        val g = game()
        g.plants += DefensePlantUnit(PEA, 2, 1, elapsedMs = PEA.intervalMs)
        val ally = g.specialEnemy(DRIFTER, 2, 3f).apply { friendly = true }
        g.ticks()
        assertTrue(g.shots.isEmpty())
        val enemy = g.specialEnemy(DRIFTER, 2, 6f)
        g.ticks(13)
        assertEquals(DRIFTER.health, ally.health)
        assertEquals(DRIFTER.health - PEA.damage, enemy.health)
    }

    @Test fun boxTimerStartsAwayFromPlantsAndTheMagnetCanStopAnOpenBox() {
        val g = game()
        val jack = g.specialEnemy(JACK, 2, 7f).apply { boxOpensMs = 500L }
        g.ticks(4)
        assertEquals(0L, jack.boxFuseMs)
        val x = jack.x
        g.ticks(2)
        assertTrue(jack.boxFuseMs > 0L)
        assertEquals(x, jack.x, .001f)
        g.plants += DefensePlantUnit(MAGNET, 1, 5, awake = true)
        g.ticks(18)
        assertTrue(jack.equipmentRemoved && jack in g.zombies)
        assertTrue(jack.x < x)
        assertTrue(g.plants.isNotEmpty())
    }

    @Test fun exposedBoxesChainAcrossEmptyTilesAndOpenEachNeighborOnlyOnce() {
        val level = checkNotNull(GardenLevels.get("PUZZLE_4"))
        val g = DefenseEngine(Random(9), level.field, gardenLevel = level).apply { start() }
        val belt = g.special!!
        belt.vases.clear()
        val start = StarVase(2, 5, null, false, JACK)
        belt.vases += start
        belt.vases += StarVase(1, 6, null, false, JACK)
        belt.vases += StarVase(0, 7, PEA, false)
        val outside = StarVase(4, 5, PEA, false)
        belt.vases += outside
        val before = belt.cards.count { it.plant == PEA }
        g.tapCell(start.row, start.col)
        g.ticks(10)
        assertEquals(3, belt.vases.size)
        g.ticks()
        assertEquals(2, belt.vases.size)
        assertEquals(1, g.zombies.single().row)
        g.ticks(11)
        assertTrue(g.zombies.isEmpty())
        assertSame(outside, belt.vases.single())
        assertEquals(before + 1, belt.cards.count { it.plant == PEA })
    }

    @Test fun allyWalksRightAndOnlyFightsAtContact() {
        val g = game()
        val ally = g.specialEnemy(DRIFTER, 2, 4f).apply { friendly = true }
        val behind = g.specialEnemy(DRIFTER, 2, 2f)
        val ahead = g.specialEnemy(DRIFTER, 2, 7f)
        g.ticks(5)
        assertTrue(ally.x > 4f)
        assertEquals(DRIFTER.health, ahead.health)
        assertEquals(DRIFTER.health, behind.health)
        ahead.x = ally.x + .25f
        g.ticks(5)
        assertTrue(ahead.health < DRIFTER.health)
        assertEquals(DRIFTER.health, behind.health)
    }
}
