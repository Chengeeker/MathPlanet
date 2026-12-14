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

    @Test fun realLeapsStartAtTakeOffAndArriveAtTheActualLandingPoint() {
        for (type in listOf(VAULT, POGO, DOLPHIN)) {
            val field = if (type == DOLPHIN) pool else lawn
            val g = DefenseEngine(Random(7), field).apply { start() }
            g.plants += DefensePlantUnit(DefensePlant.WALL, 2, 4)
            val u = g.specialEnemy(type, 2, 5f)
            g.advance(10)
            val duration = if (type == POGO) 700 else 560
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
