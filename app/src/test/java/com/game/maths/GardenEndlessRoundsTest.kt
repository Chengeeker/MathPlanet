package com.game.maths

import com.game.maths.DefensePlant.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

/** Play through the public inputs. No starting army, injected enemies or edits to the counters. */
class GardenEndlessRoundsTest {
    private val settings = GameSettings()
    private val pace = DefenseDifficulty.RELAXED

    private fun game(key: String, seed: Int): DefenseEngine {
        val level = checkNotNull(GardenLevels.get(key))
        return DefenseEngine(Random(seed), level.field, gardenLevel = level).apply { start() }
    }

    private fun DefenseEngine.ticks(count: Int = 1) = repeat(count) { step(100L, pace) }

    private fun DefenseEngine.until(limit: Int = 900, condition: () -> Boolean) {
        var remaining = limit
        while (!condition()) {
            check(!finished && !garden!!.resting && remaining-- > 0) {
                "round ${garden!!.nextFlag}, ${garden!!.hint(this)}, lives=$lives, time=$elapsedMs"
            }
            ticks()
        }
    }

    private fun DefenseEngine.unlock(card: SupplyCard) {
        assertFalse(card.unlocked)
        tapSupply(card, settings)
        assertSame(card, question?.card)
        assertTrue(answer(question!!.problem.answer.toDouble(), pace))
        assertNull(selected)
        assertTrue(card.unlocked)
    }

    private fun DefenseEngine.sow(type: DefensePlant, row: Int, col: Int) {
        val card = special!!.cards.first { it.plant == type }
        unlock(card)
        tapSupply(card, settings)
        assertSame(card, special!!.picked)
        assertEquals(BoardCue.REWARD, playCell(row, col).cue)
        assertFalse(card in special!!.cards)
        assertTrue(plants.any { it.row == row && it.col == col && it.type == type })
    }

    private fun DefenseEngine.open(vase: StarVase) {
        assertEquals(BoardCue.OPEN, playCell(vase.row, vase.col).cue)
        ticks()
    }

    private fun DefenseEngine.clearFirstBoard() {
        val run = garden!!
        val belt = special!!
        // Choose a known reveal order to finish with a card and exactly five answers.
        val last = belt.vases.last { it.card == WALL }
        belt.vases.filter { it.card != null && it !== last }.forEach { open(it) }
        // Deliberately lose one mower and one heart so restoring defaults cannot pass.
        belt.vases.filter { it.row == 0 }.forEach {
            open(it)
            until { zombies.isEmpty() }
            ticks(20)
        }
        assertEquals(4, lives)
        assertEquals(4, mowerRows.size)
        for (row in 0..4) sow(DOUBLE, row, 0)
        belt.vases.filter { it !== last }.sortedBy { it.enemy != ZombieKind.DRIFTER }.forEach {
            open(it)
            until { zombies.isEmpty() }
        }
        assertEquals(0, run.killsLeft())
        open(last)
        assertTrue(belt.vasesOpened && zombies.isEmpty())
        assertTrue(belt.cards.size > 8)
        ticks(300)
        assertEquals(0, run.completed)
        assertEquals(3, run.answersLeft(this))
        val saved = checkNotNull(belt.promptCard(this))
        tapSupply(saved, settings)
        val problem = question!!.problem
        abandonQuestion()
        assertSame(saved, belt.promptCard(this))
        assertSame(problem, saved.problem)
        for (left in 3 downTo 1) {
            assertEquals(left, run.answersLeft(this))
            assertTrue(run.hint(this).contains("再答对 $left 题"))
            val next = checkNotNull(belt.promptCard(this))
            unlock(next)
            assertTrue(next in belt.cards)
            ticks()
        }
        assertEquals(8, answeredCorrectly)
    }

    private fun DefenseEngine.clearNextBoard(pattern: Int) {
        val belt = special!!
        // Open rewards first. The closest ordinary enemy in each lane gets a wall.
        belt.vases.filter { it.card != null }.forEach { open(it) }
        for (row in 0..4) {
            val ordinary = belt.vases.filter { it.row == row && (it.enemy == ZombieKind.DRIFTER ||
                it.enemy == ZombieKind.SHELL || pattern == 7 && it.enemy == ZombieKind.POGO) }.sortedBy { it.col }
            if (ordinary.isEmpty()) continue
            sow(if (pattern == 5) FUME else DOUBLE, row, 0)
            for ((index, vase) in ordinary.withIndex()) {
                open(vase)
                if (index == 0 && pattern != 5) sow(if (pattern == 7) TALLNUT else WALL, row, vase.col)
                until { zombies.isEmpty() }
            }
        }
        // The adjacent cell behind each remaining vase is now clear or can be shoveled.
        // Counter a giant twice, before it reaches the back of the lane.
        for (vase in belt.vases.sortedBy { it.col }) {
            // The previous box may have opened one or more neighboring vases.
            if (vase !in belt.vases) continue
            val col = vase.col - 1
            if (plants.any { it.row == vase.row && it.col == col }) {
                toggleShovel()
                tapCell(vase.row, col)
            }
            open(vase)
            if (belt.vasesOpened) assertTrue(garden!!.hint(this).contains("罐子全开"))
            sow(if (belt.cards.any { it.plant == SQUASH }) SQUASH else CHERRY, vase.row, col)
            ticks(8)
            if (vase.enemy == ZombieKind.GIANT) {
                sow(CHERRY, vase.row, col)
                ticks(8)
            }
            until { zombies.isEmpty() }
        }
    }

    @Test fun eightVaseBoardsKeepOnlyEarnedResourcesAndResetTheGoals() {
        val g = game("PUZZLE_10", 5)
        val run = g.garden!!
        val puzzle = run.puzzle!!
        for ((stage, pattern) in listOf(3, 4, 5, 6, 7, 8, 9, 7).withIndex()) {
            val count = when { stage < 3 -> 30; stage == 3 -> 35; else -> 40 }
            val kills = if (stage < 3) 6 else 7
            assertEquals(pattern, puzzle.patternFor(stage))
            assertEquals(count, puzzle.vaseCount(stage))
            assertEquals(kills, puzzle.killGoal(stage))
            if (stage > 0) {
                val old = g.special
                val lives = g.lives
                val mowers = g.mowerRows.toSet()
                val time = g.elapsedMs
                g.ticks(50)
                assertEquals(time, g.elapsedMs)
                run.resume(g)
                assertNotSame(old, g.special)
                assertTrue(g.plants.isEmpty() && g.zombies.isEmpty() && g.shots.isEmpty())
                assertEquals(lives, g.lives)
                assertEquals(mowers, g.mowerRows)
            }
            val belt = g.special!!
            assertEquals(count, belt.vases.size)
            assertEquals(count, belt.vases.map { it.row to it.col }.distinct().size)
            assertEquals(3, belt.cards.size)
            assertTrue(belt.cards.none { it.unlocked || it.problem != null })
            assertEquals(8, run.answersLeft(g))
            assertEquals(kills, run.killsLeft())
            val before = g.answeredCorrectly
            if (stage == 0) g.clearFirstBoard() else g.clearNextBoard(pattern)
            assertTrue("stage $stage, ${run.hint(g)}", run.resting && !g.finished && !g.won)
            assertTrue(belt.vasesOpened && g.zombies.isEmpty())
            assertTrue(g.answeredCorrectly - before >= 8)
            assertEquals(stage + 1, run.completed)
            assertEquals(stage + 2, run.nextFlag)
            assertTrue(run.recordLabel(stage).contains("新纪录"))
            assertFalse(run.recordLabel(stage + 1).contains("新纪录"))
        }
    }

    @Test fun ordinaryVasesNeedRealDefeatsAfterTheMowersAndThenEndWithoutAnIntermission() {
        val g = game("PUZZLE_1", 91)
        val run = g.garden!!
        val belt = g.special!!
        belt.vases.toList().forEach { g.open(it) }
        g.until { run.nextEnemy != null }
        assertTrue(g.mowerRows.isEmpty())
        assertEquals(4, run.killsLeft())
        val next = run.nextEnemy!!
        assertEquals(8_000L, next.at - g.elapsedMs)
        val card = belt.cards.first { it.plant == DOUBLE }
        g.tapSupply(card, settings)
        g.ticks(100)
        assertEquals(8_000L, next.at - g.elapsedMs)
        g.abandonQuestion()
        g.sow(DOUBLE, next.row, 0)
        repeat(4) { g.unlock(belt.cards.first { !it.unlocked }) }
        assertEquals(0, run.answersLeft(g))
        assertEquals(4, run.killsLeft())
        g.until(1200) { g.finished }
        assertTrue(g.won && !run.resting)
        assertEquals(1, run.completed)
        assertEquals(4, run.kills)
    }

    private fun DefenseEngine.buy(type: DefensePlant, row: Int, col: Int) {
        if ((row to col) in iceTrails || plants.any { it.row == row && it.col == col && it.type == type } ||
            sun < type.cost || (readyAt[type] ?: 0L) > elapsedMs) return
        assertTrue(type in garden!!.level.deck)
        val before = sun
        select(type)
        val result = tapCell(row, col)
        assertEquals(result, before - type.cost, sun)
    }

    private fun DefenseEngine.collect() {
        val star = stars.firstOrNull() ?: return
        val problem = checkNotNull(tapStar(star.id, settings))
        assertTrue(answer(problem.answer.toDouble(), pace))
    }

    @Test fun everySurvivalFieldOpensOneLaneAtATimeAndLeavesWaterUntilLast() {
        for (level in 1..11) for (difficulty in DefenseDifficulty.entries) for (seed in 0..3) {
            val g = game("SURVIVAL_$level", seed)
            val run = g.garden!!
            assertTrue(run.hint(g).contains("下一只36秒后到"))
            for (index in 0..3) {
                val next = checkNotNull(run.nextEnemy)
                val water = index == 3 && g.battlefield.hasPool
                assertEquals(36_000L + 12_000L * index, next.at)
                assertEquals(water, next.row in g.battlefield.waterRows)
                assertEquals(if (water) ZombieKind.DUCK else ZombieKind.DRIFTER, next.enemy)
                repeat(if (index == 0) 280 else 40) { g.step(100L, difficulty) }
                assertTrue(run.warning(g)!!.contains("第${next.row + 1}行8秒后"))
                repeat(79) { g.step(100L, difficulty) }
                assertEquals(index, g.zombies.size)
                g.step(100L, difficulty)
                assertEquals(index + 1, g.zombies.size)
                assertEquals(next.row, g.zombies.last().row)
                assertEquals(next.enemy, g.zombies.last().type)
            }
            assertNull(run.nextEnemy)
            assertEquals(4, g.zombies.map { it.row }.distinct().size)
        }
    }

    @Test fun fiveSunflowersFirstStillLeavesTimeToCoverTheLawnWithSingleShooters() {
        for (level in listOf(1, 6)) for (difficulty in DefenseDifficulty.entries) for (seed in 0..5) {
            val g = game("SURVIVAL_$level", seed)
            val run = g.garden!!
            // Allow half a second for tapping after each recharge. No income until all five are in.
            for (row in 0..4) {
                if (row > 0) repeat(80) { g.step(100L, difficulty) }
                g.buy(SUN, row, 0)
            }
            assertEquals(100, g.sun)
            assertTrue(g.zombies.isEmpty())
            for (turn in 0..1000) {
                if (run.completed > 0) break
                val arrival = run.nextEnemy
                if (arrival != null && run.warning(g) != null) g.buy(PEA, arrival.row, 1)
                for (z in g.zombies) g.buy(PEA, z.row, 1)
                val star = g.stars.firstOrNull()
                if (star != null && g.answeredCorrectly < 8) {
                    val problem = checkNotNull(g.tapStar(star.id, settings))
                    repeat(40) { g.step(100L, difficulty) }
                    assertTrue(g.answer(problem.answer.toDouble(), difficulty))
                }
                g.step(100L, difficulty)
            }
            assertEquals(1, run.completed)
            assertEquals(4, run.kills)
            assertEquals(4, g.plants.count { it.type == PEA })
            assertEquals(5, g.plants.count { it.type == SUN })
            assertEquals(5, g.mowerRows.size)
            assertEquals(5, g.lives)
        }
    }

    @Test fun endlessPuzzlesWaitForThePlayerToReleaseEnemies() {
        for (key in listOf("PUZZLE_10", "PUZZLE_20")) {
            val g = game(key, 7)
            g.ticks(900)
            assertNull(g.garden!!.nextEnemy)
            assertTrue(g.zombies.isEmpty())
            assertFalse(g.finished)
        }
    }

    @Test fun poolSurvivalBuildsFromStartingSunAndKeepsTheDefenseIntoTheThirdFlag() {
        val g = game("SURVIVAL_11", 7)
        val run = g.garden!!
        assertEquals(350, g.sun)
        assertTrue(g.plants.isEmpty())
        for (flag in 1..3) {
            val arrivals = mutableListOf<GardenArrival>()
            val answers = g.answeredCorrectly
            val kills = run.kills
            assertEquals(3, run.answersLeft(g))
            assertEquals(2, run.killsLeft())
            g.until(2000) {
                if (run.completed == flag || g.finished) return@until true
                run.nextEnemy?.let { if (it != arrivals.lastOrNull()) arrivals += it }
                g.collect()
                for (row in listOf(1, 0, 5, 4)) {
                    g.buy(SUN, row, 0)
                    g.buy(PEA, row, 1)
                }
                for (row in listOf(3, 2)) {
                    g.buy(LILYPAD, row, 1)
                    if (g.plants.any { it.row == row && it.type == LILYPAD }) g.buy(PEA, row, 1)
                }
                if (g.plants.count { it.type == PEA } >= 6) {
                    for (row in listOf(1, 0, 5, 4)) g.buy(PEA, row, 2)
                }
                false
            }
            assertFalse(g.finished)
            assertEquals(flag, run.completed)
            assertEquals(listOf(4, 5, 7)[flag - 1], arrivals.size)
            val gap = listOf(12_000L, 12_000L, 11_000L)[flag - 1]
            assertTrue(arrivals.zipWithNext().all { (a, b) -> b.at - a.at == gap })
            assertEquals(flag >= 2, arrivals.any { it.enemy == ZombieKind.SHELL })
            assertEquals(flag == 3, arrivals.any { it.enemy == ZombieKind.VAULT })
            assertTrue(g.answeredCorrectly - answers >= 3 && run.kills - kills >= 2)
            assertEquals(flag == 2, run.resting)
            if (run.resting) {
                val sun = g.sun
                val lives = g.lives
                val mowers = g.mowerRows.toSet()
                val cooldowns = g.readyAt.toMap()
                val formation = g.plants.toList()
                assertTrue(formation.any { it.type == PEA })
                g.ticks(100)
                run.resume(g)
                assertEquals(sun, g.sun)
                assertEquals(lives, g.lives)
                assertEquals(mowers, g.mowerRows)
                assertEquals(cooldowns, g.readyAt)
                assertEquals(formation, g.plants)
            }
            assertEquals(flag + 1, run.nextFlag)
            assertNotNull(run.nextEnemy)
        }
    }

    @Test fun clearingThePoolWithOnlyTwoAnswersStillLeavesAManualSun() {
        val g = game("SURVIVAL_11", 7)
        val run = g.garden!!
        for (row in listOf(1, 0, 5)) {
            g.buy(PEA, row, 1)
            g.ticks(75)
            if (g.answeredCorrectly < 2) g.collect()
        }
        assertEquals(2, g.answeredCorrectly)
        g.until(1500) { run.awaitingSunAnswer(g) }
        g.ticks(300)
        assertEquals(0, run.completed)
        assertEquals(1, run.answersLeft(g))
        assertTrue(g.stars.any { !it.coin })
        g.collect()
        g.ticks()
        assertEquals(1, run.completed)
        assertFalse(run.resting)
    }

    @Test fun sixthAnswerAwardsAutomaticPickupsWithoutEatingTheRequiredSeventhSun() {
        val g = game("SURVIVAL_11", 7)
        val run = g.garden!!
        for (row in listOf(1, 0, 5, 4)) {
            g.buy(PEA, row, 1)
            g.ticks(75)
            g.collect()
        }
        g.until(1200) {
            if (g.answeredCorrectly < 4) g.collect()
            run.completed == 1
        }
        assertEquals(4, g.answeredCorrectly)
        // Idle through the second attack. The extra answer from flag one cannot carry over.
        g.until(1500) { run.awaitingSunAnswer(g) }
        assertEquals(3, run.answersLeft(g))
        repeat(2) {
            g.collect()
            g.ticks()
        }
        assertEquals(6, g.answeredCorrectly)
        assertEquals(1, run.answersLeft(g))
        assertTrue(g.autoPickupCharges > 0)
        assertTrue(g.stars.any { !it.coin })
        g.collect()
        g.ticks()
        assertTrue(run.resting)
        assertEquals(2, run.completed)
    }
}
