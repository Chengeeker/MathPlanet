package com.game.maths

import com.game.maths.DefenseDifficulty.RELAXED
import com.game.maths.DefensePlant.*
import com.game.maths.ZombieKind.*
import org.junit.Assert.*
import org.junit.Test

class FumeRangeTest {
    private fun night(): DefenseEngine {
        val level = checkNotNull(GardenLevels.get("SURVIVAL_2"))
        return DefenseEngine(BattleRandom(17), level.field, gardenLevel = level).apply { start() }
    }

    private fun DefenseEngine.ready(type: DefensePlant, col: Int = 1) {
        plants += DefensePlantUnit(type, 2, col, awake = true, elapsedMs = type.intervalMs - 100L)
    }

    @Test fun fumeStopsAtFourCellsEvenAfterReloadAndRemovalOfThePlant() {
        val g = night()
        g.ready(FUME)
        val occupants = listOf(2.2f, 3.5f, 5.5f, 5.51f, 7.5f).map {
            g.specialEnemy(DRIFTER, 2, it).apply { stunnedMs = 5_000 }
        }
        g.step(100, RELAXED)
        assertEquals(setOf(occupants.first().id), g.shots.single().hitIds)
        g.plants.clear()
        val bytes = BattleCheckpoint(g, listOf(FUME), RELAXED, 0).encode()
        val restored = BattleCheckpoint.decode(g.slot, bytes).game
        repeat(16) { restored.step(100, RELAXED) }
        assertTrue(restored.shots.isEmpty())
        assertEquals(listOf(170, 170, 170, 190, 190), restored.zombies.map { it.health })
    }

    @Test fun onePuffHitsEveryOverlappingTargetOnceButNeverAnotherLaneOrHiddenEnemies() {
        val g = night()
        g.ready(FUME)
        val group = List(6) { g.specialEnemy(DRIFTER, 2, 2.2f) }
        val skipped = listOf(g.specialEnemy(DRIFTER, 1, 2.2f), g.specialEnemy(BALLOON, 2, 2.2f),
            g.specialEnemy(DIGGER, 2, 2.2f), g.specialEnemy(SNORKEL, 2, 2.2f).apply { diveUnderwater = true })
        g.step(100, RELAXED)
        assertEquals(group.map { it.id }.toSet(), g.shots.single().hitIds)
        repeat(4) { g.step(100, RELAXED) }
        assertTrue(group.all { it.health == DRIFTER.health - FUME.damage })
        assertTrue(skipped.all { it.totalHealth == it.spawnHealth })
    }

    @Test fun neitherARearWallNorADistantTargetMakesFumeFire() {
        val g = night()
        g.ready(FUME, 3)
        g.plants += DefensePlantUnit(WALL, 2, 0)
        g.specialEnemy(DRIFTER, 2, 1f)
        g.specialEnemy(DRIFTER, 2, 8f)
        g.step(100, RELAXED)
        assertTrue(g.shots.isEmpty())
    }

    @Test fun doorCannotKeepItsCarrierAliveAfterLethalBypassDamage() {
        for (type in listOf(FUME, GLOOM, SPIKEWEED, PEA)) {
            val g = night()
            g.ready(type, if (type == SPIKEWEED) 2 else 1)
            val z = g.specialEnemy(SCREEN, 2, 2.2f).apply { health = 20 }
            g.step(100, RELAXED)
            if (type == PEA) {
                assertEquals(20, z.health)
                assertEquals(SCREEN.armor - PEA.damage, z.armor)
                assertEquals(0, g.garden!!.kills)
            } else {
                assertFalse(type.name, z in g.zombies)
                assertEquals(type.name, 1, g.garden!!.kills)
            }
        }
    }
}
