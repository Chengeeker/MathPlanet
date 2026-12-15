package com.game.maths

import com.game.maths.DefenseBattlefield.DAY_LAWN
import com.game.maths.DefenseBattlefield.NIGHT_LAWN
import com.game.maths.DefensePlant.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class MushroomInteractionTest {
    private fun game(field: DefenseBattlefield = DAY_LAWN) =
        DefenseEngine(Random(7), field).apply { start() }

    private fun DefenseEngine.ticks(count: Int) {
        repeat(count) { step(100L, DefenseDifficulty.RELAXED) }
    }

    private fun DefenseEngine.checkCopyCard(target: DefensePlant) {
        assertEquals(target.cost, cost(IMITATER))
        assertEquals(target.rechargeMs, rechargeMs(IMITATER))
    }

    private fun DefenseEngine.copyAt(target: DefensePlant, col: Int) {
        val before = sun
        select(IMITATER)
        chooseImitaterTarget(target)
        checkCopyCard(target)
        tapCell(2, col)
        assertEquals(before - target.cost, sun)
        assertEquals(elapsedMs + target.rechargeMs, readyAt.getValue(IMITATER))
        checkCopyCard(target)
        assertNull(selected)
    }

    private fun DefenseEngine.plantHypno(copy: Boolean): DefensePlantUnit {
        if (copy) {
            copyAt(HYPNO, 3)
            assertEquals(IMITATER, plants.single().type)
            ticks(8)
        } else {
            select(HYPNO)
            tapCell(2, 3)
        }
        return plants.single().also { assertEquals(HYPNO, it.type) }
    }

    @Test fun copyOnlyHighlightsTargetsAfterChoosingThePlant() {
        val g = game()
        val hypno = g.plantHypno(false)
        g.select(IMITATER)
        assertFalse(g.showsPlantingHint(2, 4))
        assertTrue(g.chooseImitaterTarget(COFFEE).contains("点沉睡的蘑菇唤醒"))
        assertTrue(g.showsPlantingHint(2, 3))
        assertFalse(g.showsPlantingHint(2, 4))
        assertFalse(hypno.awake)
        g.chooseImitaterTarget(SUN)
        assertFalse(g.showsPlantingHint(2, 3))
        assertTrue(g.showsPlantingHint(2, 4))
        g.select(IMITATER)
        assertFalse(g.showsPlantingHint(2, 4))
        assertNull(g.imitaterTarget)
        assertTrue(g.select(COFFEE).contains("点沉睡的蘑菇唤醒"))
        assertTrue(g.showsPlantingHint(2, 3))
    }

    @Test fun sleepingHypnoIsEatenWithoutChangingSides() {
        for (copy in listOf(false, true)) {
            val g = game()
            val mushroom = g.plantHypno(copy)
            assertFalse(mushroom.awake)
            val eater = g.specialEnemy(ZombieKind.DRIFTER, 2, 3.7f)
            g.ticks(32)
            assertFalse(mushroom in g.plants)
            assertFalse(eater.friendly)
        }
    }

    @Test fun coffeeDuringABiteLetsTheNextBiteConvertTheZombie() {
        for (copy in listOf(false, true)) {
            val g = game()
            val mushroom = g.plantHypno(copy)
            val eater = g.specialEnemy(ZombieKind.DRIFTER, 2, 3.7f)
            g.ticks(2)
            assertTrue(mushroom.health in 1 until HYPNO.health)
            assertFalse(eater.friendly)
            g.select(COFFEE)
            g.tapCell(2, 3)
            assertTrue(mushroom.awake)
            assertFalse(eater.friendly)
            g.ticks(2)
            assertTrue(eater.friendly)
            assertTrue(g.plants.isEmpty())
        }
    }

    @Test fun hypnoAndItsCopyWakeNaturallyAtNight() {
        for (copy in listOf(false, true)) {
            val g = game(NIGHT_LAWN)
            assertTrue(g.plantHypno(copy).awake)
            val eater = g.specialEnemy(ZombieKind.DRIFTER, 2, 3.7f)
            g.ticks(2)
            assertTrue(eater.friendly)
            assertTrue(g.plants.isEmpty())
        }
    }

    @Test fun copiedCoffeeWakesTheMushroomAndOnlyUsesTheCopyPacket() {
        val g = game()
        val mushroom = g.plantHypno(false)
        g.copyAt(COFFEE, 3)
        assertTrue(mushroom.awake)
        assertSame(mushroom, g.plants.single())
        assertFalse(COFFEE in g.readyAt)
        g.ticks(2)
        g.checkCopyCard(COFFEE)
    }

    @Test fun coolingCopyCannotInterceptNormalCardTaps() {
        val g = game()
        g.copyAt(HYPNO, 3)
        g.select(IMITATER)
        assertNull(g.selected)
        g.select(PEA)
        assertEquals(PEA, g.selected)
        g.select(PEA)
        assertNull(g.selected)
        g.checkCopyCard(HYPNO)
        g.select(HYPNO)
        assertEquals(HYPNO, g.selected)
        val before = g.sun
        g.tapCell(2, 4)
        assertEquals(before - HYPNO.cost, g.sun)
        assertEquals(HYPNO, g.plants.single { it.col == 4 }.type)

        g.ticks((HYPNO.rechargeMs / 100).toInt() - 1)
        g.checkCopyCard(HYPNO)
        g.select(IMITATER)
        assertNull(g.selected)
        g.ticks(1)
        assertNull(g.cost(IMITATER))
        assertEquals(0L, g.rechargeMs(IMITATER))
        g.copyAt(SUN, 5)
    }

    @Test fun copyCanBeUsedWhileOriginalCardIsCooling() {
        val g = game()
        g.select(PEA)
        g.tapCell(2, 1)
        val originalReady = g.readyAt.getValue(PEA)
        g.ticks(3)
        g.copyAt(PEA, 2)
        assertEquals(originalReady, g.readyAt.getValue(PEA))
        g.ticks(8)
        assertEquals(2, g.plants.count { it.type == PEA })
    }
}
