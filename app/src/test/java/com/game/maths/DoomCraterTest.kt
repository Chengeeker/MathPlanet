package com.game.maths

import com.game.maths.DefenseBattlefield.*
import com.game.maths.DefenseDifficulty.RELAXED
import com.game.maths.DefensePlant.*
import java.nio.ByteBuffer
import java.util.zip.CRC32
import org.junit.Assert.*
import org.junit.Test

class DoomCraterTest {
    private fun game(field: DefenseBattlefield = NIGHT_LAWN) = DefenseEngine(BattleRandom(11), field).apply {
        start()
        grantSun(1_000)
    }

    private fun DefenseEngine.place(type: DefensePlant, col: Int = 4) {
        val before = sun
        select(type)
        val result = tapCell(2, col)
        assertEquals(result, before - type.cost, sun)
    }

    private fun DefenseEngine.tick(ms: Int) {
        repeat(ms / 100) { step(100, RELAXED) }
        if (ms % 100 != 0) step((ms % 100).toLong(), RELAXED)
    }

    private fun DefenseEngine.snapshot() = BattleCheckpoint(this, listOf(DOOM, SUN, WALL), RELAXED, 0).encode()

    @Test fun blastCoversSeveralLanesButBlocksJustThePlantingTile() {
        val g = game()
        g.place(DOOM)
        val near = g.specialEnemy(ZombieKind.DRIFTER, 0, 7f).apply { stunnedMs = 2_000 }
        val far = g.specialEnemy(ZombieKind.DRIFTER, 0, 7.5f).apply { stunnedMs = 2_000 }
        g.tick(649)
        assertTrue(g.craters.isEmpty())
        g.tick(1)
        assertTrue(near.totalHealth <= 0)
        assertEquals(far.spawnHealth, far.totalHealth)
        assertEquals(setOf(2 to 4), g.craters.keys)
        assertTrue(g.explosions.any { it.radiusCells == 3.5f })
        g.select(SUN)
        val sun = g.sun
        assertFalse(g.showsPlantingHint(2, 4))
        assertTrue(g.showsPlantingHint(2, 5))
        assertTrue(g.tapCell(2, 4).contains("180 秒"))
        assertEquals(sun, g.sun)
        assertFalse(SUN in g.readyAt)
        g.tapCell(2, 5)
        assertEquals(sun - SUN.cost, g.sun)
        assertEquals(5, g.plants.single().col)
    }

    @Test fun baseAndShellGoWithTheMushroomButNeighbourSurvives() {
        for (field in listOf(FOG_POOL, NIGHT_ROOF)) {
            val g = game(field)
            val base = if (field.hasPool) LILYPAD else FLOWERPOT
            g.place(base)
            g.place(DOOM)
            g.place(PUMPKIN)
            g.plants += DefensePlantUnit(base, 2, 5)
            g.place(WALL, 5)
            g.tick(650)
            assertTrue(g.plants.none { it.row == 2 && it.col == 4 })
            assertEquals(listOf(base, WALL), g.plants.filter { it.row == 2 && it.col == 5 }.map { it.type })
            assertEquals(setOf(2 to 4), g.craters.keys)
        }
    }

    @Test fun onlyAwakeDoomExplodesAndTheTimerSurvivesRepeatedReloads() {
        // An empty free battle ends at 150 s. Use daytime survival for the full 180 s.
        val level = checkNotNull(GardenLevels.get("SURVIVAL_1"))
        var g = DefenseEngine(BattleRandom(11), level.field, gardenLevel = level).apply {
            start()
            grantSun(1_000)
        }
        g.place(DOOM)
        g.tick(1_500)
        assertTrue(g.craters.isEmpty())
        g.place(COFFEE)
        g.tick(650)
        assertEquals(180_000L, g.craters.getValue(2 to 4) - g.elapsedMs)
        repeat(180) { second ->
            if (second == 10) {
                val question = checkNotNull(g.tapStar(g.stars.first().id, GameSettings()))
                g.tick(10_000)
                assertEquals(170_000L, g.craters.getValue(2 to 4) - g.elapsedMs)
                assertTrue(g.answer(question.answer.toDouble(), RELAXED))
            }
            if (second in listOf(1, 90, 179)) {
                val bytes = g.snapshot()
                g = BattleCheckpoint.decode(g.slot, bytes).game
                assertArrayEquals(bytes, g.snapshot())
            }
            g.zombies.clear()
            g.tick(if (second == 179) 999 else 1_000)
        }
        assertEquals(1L, g.craters.getValue(2 to 4) - g.elapsedMs)
        g.select(SUN)
        assertFalse(g.showsPlantingHint(2, 4))
        g.tick(1)
        assertTrue(g.craters.isEmpty())
        assertTrue(g.showsPlantingHint(2, 4))
        g.tapCell(2, 4)
        assertTrue(g.plants.any { it.row == 2 && it.col == 4 && it.type == SUN })
    }

    @Test fun oldSaveReleasesTheInvalidBlastFootprintWithoutLosingPlants() {
        val g = game()
        g.place(SUN, 5)
        g.place(DOOM)
        g.tick(650)
        val bytes = g.snapshot()
        // v2 wrote a list of coordinate pairs with no expiry. Rebuild it with two affected cells.
        val data = ByteBuffer.wrap(bytes)
        val index = (8..bytes.size - 20).single { p ->
            data.getInt(p) == 1 && data.getInt(p + 4) == 2 && data.getInt(p + 8) == 4 &&
                data.getLong(p + 12) == g.craters.getValue(2 to 4)
        }
        data.putInt(4, 2)
        data.putInt(index, 2)
        data.putInt(index + 12, 2)
        data.putInt(index + 16, 5)
        data.putInt(bytes.size - 4, CRC32().apply { update(bytes, 0, bytes.size - 4) }.value.toInt())
        val restored = BattleCheckpoint.decode(g.slot, bytes).game
        assertTrue(restored.craters.isEmpty())
        assertEquals(5, restored.plants.single().col)
        assertEquals(g.sun, restored.sun)
        assertEquals(g.readyAt, restored.readyAt)
        assertEquals(g.elapsedMs, restored.elapsedMs)
    }
}
