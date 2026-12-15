package com.game.maths

import androidx.compose.ui.geometry.Offset
import com.game.maths.ZombieKind.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class ZombieMotionTest {
    private val lawn = DefenseBattlefield.DAY_LAWN
    private val pool = DefenseBattlefield.DAY_POOL
    private fun unit(type: ZombieKind, row: Int = 2) = DefenseZombieUnit(100, type, row, 5f)
    private fun DefenseZombieUnit.pose() = pose(136f, 100f, lawn, false)
    private fun DefenseEngine.advance(ms: Int) {
        repeat(ms/10) { step(10L, DefenseDifficulty.RELAXED) }
    }

    @Test fun sharedBodySizesAndTargetsIncludeTheVehicleAndKeepFeetInsideTheLane() {
        val regular = unit(DRIFTER).pose()
        assertEquals("高速僵尸", DASHER.title)
        assertTrue(unit(IMP).pose().radius < regular.radius * .8f)
        assertTrue(unit(GIANT).pose().radius > regular.radius * 1.35f)
        for (type in listOf(ZAMBONI, CATAPULT, BOBSLED, BOSS)) {
            val u = unit(type)
            val p = u.pose()
            assertTrue(p.radius > regular.radius)
            assertTrue(p.contains(p.center + Offset(55f, 0f), u))
        }
        assertFalse(regular.contains(regular.center + Offset(55f, 0f), unit(DRIFTER)))
        for (type in ZombieKind.entries) for (field in listOf(pool, lawn, DefenseBattlefield.ROOFTOP)) {
            for (row in 0 until field.rowCount) for (mini in listOf(false, true)) {
                val u = unit(type, row)
                val p = u.pose(90f, 100f, field, mini)
                assertTrue(type.name, p.center.y >= p.radius * type.shape.top)
                assertTrue(type.name, p.center.y + p.radius * type.shape.bottom <= p.ground + .01f)
                assertTrue(p.contains(p.center, u))
            }
        }
    }

    @Test fun heldPropsFollowEquipmentRemovalEvenWhenThePropHasNoArmor() {
        for (kind in listOf(JACK, DIGGER, LADDER, SCREEN, NEWSPAPER)) {
            val u = unit(kind)
            assertTrue(kind.name, kind.carriesProp(u.armor, u.equipmentRemoved))
            assertFalse(kind.name, kind.carriesProp(0, true))
        }
        assertFalse(NEWSPAPER.carriesProp(0, false))
        assertFalse(HEAVY.carriesProp(HEAVY.armor, false))
    }

    @Test fun flatGroundBouncesAreVisibleOnlyWithTheStick() {
        val g = DefenseEngine(Random(1), lawn).apply { start() }
        val pogo = g.specialEnemy(POGO, 2, 6f)
        val first = pogo.pose().center.y
        g.advance(330)
        assertTrue(first - pogo.pose().center.y > 13f)
        assertEquals(0L, pogo.jumpingMs)
        g.advance(330)
        assertEquals(first, pogo.pose().center.y, .01f)
        pogo.equipmentRemoved = true
        g.advance(330)
        assertEquals(first, pogo.pose().center.y, .01f)
    }

    @Test fun poleRunnerSlowsAfterLandingEvenWhenCharmed() {
        val g = DefenseEngine(Random(7), lawn).apply { start() }
        val u = g.specialEnemy(VAULT, 2, 8f)
        g.advance(10_000)
        assertEquals(5f, u.x, .001f)
        g.plants += DefensePlantUnit(DefensePlant.WALL, 2, 4)
        g.advance(10)
        assertEquals(800L, u.jumpingMs)
        g.advance(800)
        assertEquals(3.4f, u.x, .001f)
        g.advance(1_000)
        assertEquals(3.4f - DRIFTER.speed, u.x, .001f)
        u.slowedMs = 1_500L
        val beforeSlow = u.x
        g.advance(1_000)
        assertEquals(beforeSlow - DRIFTER.speed / 2, u.x, .001f)
        u.slowedMs = 0L
        u.friendly = true
        val beforeTurn = u.x
        g.advance(1_000)
        assertEquals(beforeTurn + DRIFTER.speed, u.x, .001f)
    }

    @Test fun jumpersCannotChewTheNextPlantBeforeTheyLand() {
        for (type in listOf(VAULT, DOLPHIN, POGO)) {
            val g = DefenseEngine(Random(7), if (type == DOLPHIN) pool else lawn).apply { start() }
            g.plants += DefensePlantUnit(DefensePlant.WALL, 2, 4)
            val behind = DefensePlantUnit(DefensePlant.TALLNUT, 2, 3)
            g.plants += behind
            val u = g.specialEnemy(type, 2, 5f)
            g.advance(10)
            assertTrue(u.jumpingMs > 0L)
            g.advance(u.jumpingMs.toInt())
            assertFalse(u.biting)
            assertEquals(0L, u.biteElapsedMs)
            assertEquals(DefensePlant.TALLNUT.health, behind.health)
            g.advance(200)
            assertEquals(DefensePlant.TALLNUT.health - 20, behind.health)
        }
    }

    @Test fun landingTilePlantsWaitForTouchdownButRangedShotsStillWork() {
        for (plant in listOf(DefensePlant.CHOMPER, DefensePlant.SQUASH, DefensePlant.TANGLE)) {
            val water = plant == DefensePlant.TANGLE
            val g = DefenseEngine(Random(7), if (water) pool else lawn).apply { start() }
            val trap = DefensePlantUnit(plant, 2, if (water) 3 else 2)
            g.plants += trap
            g.plants += DefensePlantUnit(DefensePlant.WALL, 2, 4)
            val u = g.specialEnemy(if (water) DOLPHIN else VAULT, 2, 5f)
            g.advance(10)
            assertTrue(u.jumpingMs > 0L)
            assertTrue(u.behaviorCanBeHitBy(PlantKind.SHOT))
            g.advance(u.jumpingMs.toInt())
            assertEquals(0L, u.swallowedMs)
            assertFalse(trap.activated)
            assertTrue(trap in g.plants)
            g.advance(10)
            if (plant == DefensePlant.SQUASH) assertTrue(trap.activated)
            else assertTrue(u.swallowedMs > 0L)
        }
    }

    @Test fun realLeapsStartAtTakeOffAndArriveAtTheActualLandingPoint() {
        for (type in listOf(VAULT, POGO, DOLPHIN)) {
            val field = if (type == DOLPHIN) pool else lawn
            val g = DefenseEngine(Random(7), field).apply { start() }
            g.plants += DefensePlantUnit(DefensePlant.WALL, 2, 4)
            val u = g.specialEnemy(type, 2, 5f)
            g.advance(10)
            val duration = when (type) { VAULT -> 800; POGO -> 700; else -> 560 }
            assertEquals(duration.toLong(), u.jumpingMs)
            assertEquals(5f, u.pose().center.x/136f, .001f)
            g.advance(duration/2)
            val peak = u.pose()
            assertEquals(1f, peak.lift, .001f)
            assertTrue(peak.center.x/136f in u.x..5f)
            assertTrue(peak.contains(peak.center, u))
            g.advance(duration/2)
            assertEquals(0L, u.jumpingMs)
            assertEquals(u.x, u.pose().center.x/136f, .001f)
        }
    }

    @Test fun snorkelSurfacesForFoodAndDivesAgain() {
        val g = DefenseEngine(Random(8), pool).apply { start() }
        val swimmer = g.specialEnemy(SNORKEL, 2, 5f)
        val high = swimmer.pose().center - Offset(0f, 26f)
        assertTrue(swimmer.diveUnderwater)
        assertFalse(swimmer.pose().contains(high, swimmer))
        g.plants += DefensePlantUnit(DefensePlant.LILYPAD, 2, 4)
        g.advance(20)
        assertFalse(swimmer.diveUnderwater)
        assertTrue(swimmer.pose().contains(high, swimmer))
        g.plants.clear()
        g.advance(1100)
        assertTrue(swimmer.diveUnderwater)
    }

    @Test fun shotsLeaveTheActualHandAndFinishOnTheTarget() {
        for (type in listOf(CATAPULT, BOSS)) {
            val g = DefenseEngine(Random(23), lawn).apply { start() }
            g.plants += DefensePlantUnit(DefensePlant.WALL, 2, 1)
            val u = g.specialEnemy(type, 2, 6.87f)
            u.specialMs = if (type == CATAPULT) CATAPULT_FIRST_MS else 2600L
            g.advance(10)
            val shot = g.zombieShots.single()
            assertEquals(type, shot.source)
            assertEquals(6.87f, shot.launchX, .01f)
            val x = shot.ballPosition(136f, 100f, lawn, false).x
            val arm = if (type == CATAPULT) .20f else -1.06f
            assertEquals(shot.launchX * 136 + u.pose().radius * arm, x, .01f)
            shot.remainingMs = 0L
            val hit = shot.ballPosition(136f, 100f, lawn, false)
            assertEquals(204f, hit.x, .001f)
            assertEquals(245f, hit.y, .001f)
        }
    }
}
