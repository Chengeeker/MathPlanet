package com.game.maths

import com.game.maths.DefenseDifficulty.RELAXED
import com.game.maths.DefensePlant.*
import org.junit.Assert.*
import org.junit.Test

class GardenResumeTest {
    private val settings = GameSettings()

    private fun start(key: String): DefenseEngine {
        val level = checkNotNull(GardenLevels.get(key))
        return DefenseEngine(BattleRandom(7), level.field, gardenLevel = level).apply { start() }
    }

    private fun DefenseEngine.tick(count: Int = 1) = repeat(count) { step(100L, RELAXED) }
    private fun DefenseEngine.snapshot(cards: List<DefensePlant>) = BattleCheckpoint(this, cards, RELAXED, 0).encode()

    private fun DefenseEngine.reload(cards: List<DefensePlant> = gardenLevel!!.deck.distinct()): DefenseEngine {
        val bytes = snapshot(cards)
        val restored = BattleCheckpoint.decode(slot, bytes)
        assertEquals(cards, restored.deck)
        assertArrayEquals(bytes, restored.encode())
        return restored.game
    }

    // Compare continuing in memory with closing at the break and reopening.
    // Future shuffles, supplies and the next flag's schedule must agree.
    private fun DefenseEngine.reopenBreak(
        completed: Int, cards: List<DefensePlant> = gardenLevel!!.deck.distinct()
    ): DefenseEngine {
        val copy = reload(cards)
        assertTrue(copy.garden!!.resting)
        assertEquals(completed, copy.garden!!.completed)
        copy.tick(50)
        garden!!.resume(this)
        copy.garden!!.resume(copy)
        assertFalse(copy.garden!!.resting)
        assertArrayEquals(snapshot(cards), copy.snapshot(cards))
        return copy
    }

    private fun DefenseEngine.play(card: SupplyCard, row: Int, col: Int) {
        tapSupply(card, settings)
        assertTrue(answer(question!!.problem.answer.toDouble(), RELAXED))
        if (special!!.picked !== card) tapSupply(card, settings)
        assertEquals(BoardCue.REWARD, playCell(row, col).cue)
    }

    @Test fun vasesKeepTheRevealsAndLostMowerAcrossTwoBoards() {
        var g = start("PUZZLE_10")
        for (board in 1..2) {
            val belt = g.special!!
            assertEquals(30, belt.vases.size)
            assertEquals(8, g.garden!!.answersLeft(g))
            fun open(vase: StarVase) = assertEquals(BoardCue.OPEN, g.playCell(vase.row, vase.col).cue)
            belt.vases.filter { it.card != null }.forEach { open(it) }
            for (row in 0..4) {
                open(belt.vases.first { it.row == row && it.enemy == ZombieKind.DRIFTER })
                if (board == 1 && row == 0) g.tick(450)
                g.play(belt.cards.first { it.plant == DOUBLE }, row, 0)
            }
            g = g.reload()
            assertEquals(5, g.special!!.vases.size)
            assertEquals(3, g.garden!!.answersLeft(g))
            g.tick(450)
            for (vase in g.special!!.vases.toList()) {
                open(vase)
                g.play(g.special!!.cards.first { it.plant == SQUASH }, vase.row, vase.col)
            }
            g.tick(2)
            g = g.reload()
            g.tick(30)
            g = g.reopenBreak(board)
            assertEquals(setOf(1, 2, 3, 4), g.mowerRows)
            assertEquals(3, g.special!!.cards.size)
        }
    }

    @Test fun raidsRememberCapturedRowsAndPayCarryOnlyOnce() {
        var g = start("PUZZLE_20")
        for (board in 1..2) {
            assertTrue(g.garden!!.puzzle!!.captured.isEmpty())
            val kind = if (board == 1) ZombieKind.DIGGER else ZombieKind.LADDER
            val rows = g.plants.filter { it.type == SUN }.sortedByDescending { it.col }.map { it.row }
            for ((index, row) in rows.withIndex()) {
                val card = g.special!!.cards.single { it.attacker == kind }
                val balance = g.gardenBalance!!
                g.play(card, row, 6)
                g.tick(5)
                g = g.reload()
                assertEquals(balance - card.price, g.gardenBalance)
                assertEquals(rows.take(index).toSet(), g.garden!!.puzzle!!.captured)
                g.tick(1450)
                if (row !in g.garden!!.puzzle!!.captured) {
                    val escort = g.special!!.cards.filter { it.price <= g.gardenBalance!! }.maxBy { it.price }
                    g.play(escort, row, 6)
                    g.tick(1450)
                }
                assertTrue(row in g.garden!!.puzzle!!.captured)
            }
            if (board == 1) assertEquals(175, g.gardenBalance)
            val expected = 425 + minOf(200, g.gardenBalance!!)
            g = g.reopenBreak(board)
            assertEquals(expected, g.gardenBalance)
        }
    }

    @Test fun poolKeepsTheActiveWaveAndChangedDeckAcrossTwoRefits() {
        var g = start("SURVIVAL_11")
        var deck = g.gardenLevel!!.deck
        fun buy(type: DefensePlant, row: Int, col: Int) {
            assertTrue(type in deck)
            if (g.sun < type.cost || (g.readyAt[type] ?: 0L) > g.elapsedMs ||
                (row to col) in g.iceTrails || g.plants.any { it.row == row && it.col == col && it.type == type }) return
            g.select(type)
            assertEquals(BoardCue.REWARD, g.playCell(row, col).cue)
        }
        for (flag in 1..5) {
            assertEquals(3, g.garden!!.answersLeft(g))
            assertEquals(2, g.garden!!.killsLeft())
            var resumedInCombat = false
            for (turn in 1..2000) {
                if (g.garden!!.completed == flag || g.finished) break
                g.stars.firstOrNull()?.let {
                    val problem = checkNotNull(g.tapStar(it.id, settings))
                    assertTrue(g.answer(problem.answer.toDouble(), RELAXED))
                }
                for (row in listOf(1, 0, 5, 4)) {
                    buy(SUN, row, 0)
                    buy(PEA, row, 1)
                }
                for (row in 2..3) {
                    buy(LILYPAD, row, 1)
                    if (g.plants.any { it.row == row && it.type == LILYPAD }) buy(PEA, row, 1)
                }
                if (g.plants.count { it.type == PEA } >= 6) for (row in listOf(1, 0, 5, 4)) buy(PEA, row, 2)
                if (flag == 3) buy(WALL, 0, 5)
                if (flag >= 4) for (row in listOf(1, 0, 5, 4)) buy(SPIKEWEED, row, 7)
                if (flag == 5) buy(MELON, 1, 3)
                g.tick()
                if (!resumedInCombat && g.zombies.isNotEmpty()) {
                    g = g.reload(deck)
                    resumedInCombat = true
                }
            }
            assertTrue(resumedInCombat)
            assertEquals(flag, g.garden!!.completed)
            if (flag == 3) assertTrue(g.plants.any { it.type == WALL })
            if (flag == 5) assertTrue(g.plants.any { it.type == MELON })
            assertEquals(flag % 2 == 0, g.garden!!.resting)
            if (flag % 2 == 0) {
                val old = if (flag == 2) JALAPENO else WALL
                val replacement = if (flag == 2) WALL else MELON
                deck = deck.map { if (it == old) replacement else it }
                g = g.reopenBreak(flag, deck)
            } else g = g.reload(deck)
            assertNotNull(g.garden!!.nextEnemy)
        }
    }
}
