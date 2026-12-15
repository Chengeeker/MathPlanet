package com.game.maths

import com.game.maths.DefensePlant.*
import com.game.maths.DefenseDifficulty.HARD
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BattleCheckpointTest {
    @get:Rule val folder = TemporaryFolder()

    private fun garden(key: String): DefenseEngine {
        val level = checkNotNull(GardenLevels.get(key))
        return DefenseEngine(BattleRandom(4242), level.field, gardenLevel = level).apply { start() }
    }

    private fun DefenseEngine.snapshot() = BattleCheckpoint(this, gardenLevel?.deck?.distinct()
        ?: campaignLevel?.let(DefenseCampaign::defaultDeck) ?: listOf(SUN, PEA), HARD, 8).encode()

    private fun DefenseEngine.reopen(): DefenseEngine {
        val bytes = snapshot()
        val saved = BattleCheckpoint.decode(slot, bytes)
        assertEquals(HARD, saved.difficulty)
        assertEquals(8, saved.previousBest)
        assertArrayEquals(slot, bytes, saved.encode())
        return saved.game
    }

    @Test fun everyLevelContinuesWithTheSameBoardAndRandomStream() {
        val games = DefenseCampaign.levels.map {
            DefenseEngine(BattleRandom(4242), it.battlefield, campaignLevel = it).apply { start() }
        } + GardenLevels.all.map { garden(it.key) } + DefenseEngine().apply { start() }
        assertEquals(102, games.map { it.slot }.distinct().size)
        for (game in games) {
            repeat(185) { game.step(100, HARD) }
            val restored = game.reopen()
            repeat(95) {
                game.step(100, HARD)
                restored.step(100, HARD)
            }
            assertEquals(game.slot, game.finished, restored.finished)
            if (!game.finished) assertArrayEquals(game.slot, game.snapshot(), restored.snapshot())
        }
    }

    @Test fun sameCardStillOwnsItsQuestionWhenNewSuppliesArrive() {
        val game = garden("MINI_5")
        val cards = game.special!!.cards
        val card = cards[1]
        game.tapSupply(card, GameSettings())
        val problem = game.question!!.problem
        assertFalse(game.answer(problem.answer + 1.0, HARD))
        cards.add(0, SupplyCard(PEA, 0))
        val restored = game.reopen()
        val target = restored.special!!.cards[2]
        assertEquals(problem, target.problem)
        assertSame(target, restored.question!!.card)
        assertEquals(1, target.mistakes)
        assertTrue(restored.answer(problem.answer.toDouble(), HARD))
        assertTrue(target.unlocked)
        assertFalse(restored.special!!.cards[1].unlocked)
        assertEquals(1, restored.reopen().answeredCorrectly)
    }

    @Test fun pendingSunScoresOnceAndCooldownAndLivesAreNotReset() {
        val game = garden("SURVIVAL_1")
        repeat(100) { game.step(100, HARD) }
        game.select(SUN)
        game.playCell(1, 0)
        val star = game.stars.first()
        val problem = checkNotNull(game.tapStar(star.id, GameSettings()))
        game.question!!.draft = "7×"
        val copy = game.reopen()
        assertEquals("7×", copy.question!!.draft)
        assertEquals(game.readyAt, copy.readyAt)
        assertTrue(copy.readyAt.getValue(SUN) > copy.elapsedMs)
        assertEquals(problem, copy.question!!.problem)
        assertTrue(copy.answer(problem.answer.toDouble(), HARD))
        assertEquals(game.sun + star.value, copy.sun)
        assertFalse(copy.reopen().answer(problem.answer.toDouble(), HARD))
    }

    @Test fun v1QuestionWithoutDraftUpgradesWithoutChangingTheBoard() {
        val game = garden("MINI_5")
        game.tapSupply(game.special!!.cards.first(), GameSettings())
        // v1 ended at the question. v2 appends the UTF draft (empty = two bytes).
        val current = game.snapshot()
        val v1 = current.copyOf(current.size - 2)
        val buffer = ByteBuffer.wrap(v1)
        buffer.putInt(4, 1)
        buffer.putInt(v1.size - 4, CRC32().apply { update(v1, 0, v1.size - 4) }.value.toInt())
        assertArrayEquals(current, BattleCheckpoint.decode(game.slot, v1).encode())
    }

    @Test fun aDamagedSledAndProjectilesKeepTheirTargets() {
        val game = garden("MINI_13")
        val sled = DefenseZombieUnit(72, ZombieKind.BOBSLED, 0, 6.3f)
        sled.armor /= 2
        game.zombies += sled
        game.shots += DefenseShot(0, 4f, 20, false, pierces = true, hitIds = mutableSetOf(72L), delayMs = 140)
        game.zombieShots += DefenseZombieShot(0, 5, 0, 1)
        game.graftPeas += GraftPea(1, 7.4f)
        val copy = game.reopen()
        assertEquals(sled.spawnArmor, copy.zombies.last().spawnArmor)
        assertEquals(game.shots, copy.shots)
        assertEquals(game.zombieShots, copy.zombieShots)
    }

    @Test fun rejectsTruncationCorruptionAndWrongLevelWithoutStartingOver() {
        val game = garden("PUZZLE_10")
        val bytes = game.snapshot()
        assertThrows(Exception::class.java) { BattleCheckpoint.decode("PUZZLE_20", bytes) }
        assertThrows(Exception::class.java) { BattleCheckpoint.decode(game.slot, bytes.copyOf(bytes.size - 6)) }
        bytes[25] = (bytes[25].toInt() xor 1).toByte()
        assertThrows(Exception::class.java) { BattleCheckpoint.decode(game.slot, bytes) }
        game.endGarden(true)
        assertThrows(Exception::class.java) { game.snapshot() }
    }

    @Test fun lastWriteWinsAcrossReopenAndOnlyTheFinishedSlotIsRemoved() {
        runBlocking {
            val dir = folder.newFolder()
            val store = BattleStore(dir)
            val a = garden("SURVIVAL_11")
            val b = garden("PUZZLE_20")
            store.write(a.slot, a.snapshot())
            store.write(b.slot, b.snapshot())
            repeat(80) { a.step(100, HARD) }
            store.write(a.slot, a.snapshot()).await().getOrThrow()
            dir.resolve(a.slot + ".tmp").writeBytes(byteArrayOf(42))
            val reopened = BattleStore(dir)
            assertEquals(setOf(a.slot, b.slot), reopened.slots().await().getOrThrow().toSet())
            assertArrayEquals(a.snapshot(), reopened.read(a.slot).await().getOrThrow())
            repeat(20) {
                a.step(100, HARD)
                reopened.write(a.slot, a.snapshot(), automatic = true)
            }
            assertArrayEquals(a.snapshot(), reopened.read(a.slot).await().getOrThrow())
            reopened.write(a.slot, a.snapshot())
            reopened.remove(a.slot)
            assertNull(store.read(a.slot).await().getOrThrow())
            assertArrayEquals(b.snapshot(), store.read(b.slot).await().getOrThrow())
        }
    }
}
