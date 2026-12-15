package com.game.maths

import com.game.maths.DefenseDifficulty.RELAXED
import com.game.maths.DefensePlant.*
import com.game.maths.ZombieKind.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GardenSunTest {
    private val settings = GameSettings()

    @Test fun deploymentCostLeavesTheNewUnitVisibleAndIncomeStaysOnItsSunflower() {
        for (col in 6..8) {
            val change = SunChange(0, col, -100, "", 0L, 325)
            val x = change.labelColumn(reverse = true)
            assertTrue(x in 6.5f..8.5f)
            assertTrue(kotlin.math.abs(x - (col + .5f)) > .85f)
            assertEquals(col + .5f, change.labelColumn(reverse = false), .001f)
            assertEquals(4.5f, change.copy(amount = 125, col = 4).labelColumn(reverse = true), .001f)
        }
    }

    private fun game(key: String): DefenseEngine {
        val level = checkNotNull(GardenLevels.get(key))
        return DefenseEngine(Random(91), level.field, gardenLevel = level).apply { start() }
    }

    private fun DefenseEngine.ticks(n: Int) = repeat(n) { step(100L, RELAXED) }

    private fun DefenseEngine.pick(card: SupplyCard) {
        if (!card.unlocked) {
            val result = tapSupply(card, settings)
            assertNotNull(result, question)
            assertTrue(answer(question!!.problem.answer.toDouble(), RELAXED))
            assertSame(card, special!!.picked)
        }
        if (special!!.picked !== card) tapSupply(card, settings)
        assertSame(card, special!!.picked)
    }

    private fun DefenseEngine.send(kind: ZombieKind, row: Int = 0) {
        val card = special!!.cards.single { it.attacker == kind }
        val slot = special!!.cards.indexOf(card)
        val before = checkNotNull(gardenBalance)
        pick(card)
        tapCell(row, 6)
        val fresh = special!!.cards[slot]
        assertNotSame(card, fresh)
        assertEquals(kind, fresh.attacker)
        assertFalse(fresh.unlocked)
        assertEquals(before - card.price, gardenBalance)
        assertEquals(-card.price, lastSunChange!!.amount)
        assertEquals(gardenBalance, lastSunChange!!.balance)
    }

    @Test fun allRaidAllowancesAreIndependentOfSkySunAndNoPlantsPayForWaiting() {
        val allowances = listOf(300, 425, 425, 425, 425, 650, 550, 550, 550, 425)
        allowances.forEachIndexed { i, sun ->
            val g = game("PUZZLE_${11 + i}")
            assertEquals(5, g.plants.count { it.type == SUN })
            assertEquals(sun, g.garden!!.puzzle!!.nextBudget(0))
            g.ticks(250)
            assertTrue(g.stars.isEmpty())
            assertNull(g.lastSunChange)
            assertEquals(sun, g.gardenBalance)
            assertEquals(200, g.sun)
        }
        for (other in listOf("MINI_3", "MINI_8", "PUZZLE_10", "SURVIVAL_11")) {
            assertNull(game(other).gardenBalance)
        }
    }

    @Test fun onlyARealDeploymentCostsSunAndIncomeIsImmediateAtTheFlower() {
        val g = game("PUZZLE_11")
        val raid = g.garden!!.puzzle!!
        val flower = g.plants.first { it.type == SUN && it.col == 4 }
        val card = g.special!!.cards.single { it.attacker == SHELL }
        g.tapSupply(card, settings)
        val problem = g.question!!.problem
        g.abandonQuestion()
        g.tapSupply(card, settings)
        assertSame(problem, g.question!!.problem)
        assertFalse(g.answer(problem.answer.toDouble() + 1, RELAXED))
        assertTrue(g.answer(problem.answer.toDouble(), RELAXED))
        assertSame(card, g.special!!.picked)
        assertTrue(g.garden!!.hint(g).contains("225"))
        g.tapSupply(card, settings)
        assertNull(g.special!!.picked)
        assertTrue(g.tapSupply(card, settings).contains("225"))
        g.tapSupply(card, settings)
        assertNull(g.special!!.picked)
        g.pick(card)
        val other = (flower.row + 1) % 5
        raid.captured += other
        g.tapCell(other, 6)
        g.tapCell(flower.row, 5)
        assertSame(card, g.special!!.picked)
        assertNull(g.lastSunChange)
        assertEquals(300, g.gardenBalance)
        repeat(2) { g.tapCell(flower.row, 6) }
        assertEquals(1, g.zombies.size)
        assertEquals(225, g.gardenBalance)
        assertEquals(-75, g.sunChanges.single().amount)
        assertEquals(6, g.sunChanges.single().col)
        var limit = 200
        while (flower in g.plants && limit-- > 0) g.ticks(1)
        assertEquals(350, g.gardenBalance)
        val gain = g.sunChanges.single()
        assertEquals(125, gain.amount)
        assertEquals(350, gain.balance)
        assertEquals(flower.row to flower.col, gain.row to gain.col)
        assertEquals(flower.row, g.starFlights.single().row)
        g.ticks(25)
        assertTrue(g.starFlights.isEmpty() && g.sunChanges.isEmpty())
        assertSame(gain, g.lastSunChange)
        assertEquals(350, g.gardenBalance)
        g.reset()
        g.start()
        assertEquals(300, g.gardenBalance)
        assertNull(g.lastSunChange)
    }

    @Test fun twoFlowersAndTheLastStarInOneTickSettleBeforeResting() {
        val g = game("PUZZLE_20")
        val run = g.garden!!
        val raid = run.puzzle!!
        raid.captured += 0..3
        // Isolate simultaneous last bites. Two attackers share each flower.
        val flowers = g.plants.filter { it.type == SUN && it.col == 4 }
        for (plant in flowers) {
            plant.health = 20
            repeat(2) { g.specialEnemy(DRIFTER, plant.row, 4.5f).biteElapsedMs = 100 }
        }
        g.specialEnemy(DRIFTER, 4, -.6f)
        g.ticks(1)
        assertTrue(run.resting)
        assertEquals(675, g.gardenBalance)
        assertEquals(listOf(550, 675), g.sunChanges.map { it.balance })
        assertEquals(flowers.map { it.row }, g.starFlights.map { it.row })
        run.resume(g)
        assertEquals(625, g.gardenBalance)
        assertTrue(g.sunChanges.isEmpty() && g.starFlights.isEmpty())
        assertNull(g.lastSunChange)
        assertTrue(g.zombies.isEmpty())
    }

    @Test fun unaffordableCardsKeepOtherSelectionsAndQuestionsAndOnlyStrandedRaidersLose() {
        for (remaining in listOf(25, 50)) {
            val g = game("PUZZLE_11")
            val battle = g.special!!
            val shell = battle.cards.single { it.attacker == SHELL }
            g.send(HEAVY)
            if (remaining == 25) repeat(2) { g.send(SHELL) } else {
                g.tapSupply(shell, settings)
                val problem = g.question!!.problem
                g.abandonQuestion()
                g.send(HEAVY)
                val cheap = battle.cards.single { it.attacker == DRIFTER }
                g.pick(cheap)
                assertTrue(g.tapSupply(shell, settings).contains("还差 25"))
                assertSame(problem, shell.problem)
                assertNull(g.question)
                assertSame(cheap, battle.picked)
                g.tapSupply(cheap, settings)
                assertNull(battle.picked)
            }
            assertEquals(remaining, g.gardenBalance)
            g.ticks(1)
            assertFalse(g.finished)
            g.zombies.clear()
            g.ticks(1)
            assertEquals(remaining == 25, g.finished)
            assertFalse(g.won)
            if (!g.finished) g.send(DRIFTER)
        }
    }

    @Test fun nightmareReplacesTheCardWithoutDeductingSun() {
        val g = game("PUZZLE_20")
        val cards = g.special!!.cards
        val first = cards.single { it.attacker == DIGGER }
        g.tapSupply(first, settings)
        assertFalse(g.answer(g.question!!.problem.answer.toDouble() + 1, DefenseDifficulty.NIGHTMARE))
        assertNull(g.question)
        assertFalse(first in cards)
        assertFalse(cards.single { it.attacker == DIGGER }.unlocked)
        assertEquals(425, g.gardenBalance)
        assertNull(g.lastSunChange)
    }

    @Test fun carryIsCappedAndWinningStillTakesPriorityAtZero() {
        for ((remaining, purchases) in mapOf(
            0 to listOf(DIGGER, DIGGER, DIGGER, DRIFTER),
            175 to listOf(DIGGER, DIGGER), 200 to listOf(DIGGER, DRIFTER, DRIFTER),
            325 to listOf(DRIFTER, DRIFTER)
        )) {
            val g = game("PUZZLE_20")
            val run = g.garden!!
            val puzzle = run.puzzle!!
            purchases.forEach { g.send(it) }
            assertEquals(remaining, g.gardenBalance)
            g.zombies.clear()
            puzzle.captured += 0..4
            g.ticks(1)
            assertTrue(run.resting && !g.finished)
            val balance = 425 + minOf(200, remaining)
            assertEquals(balance, puzzle.nextBudget(run.completed))
            run.resume(g)
            assertEquals(balance, g.gardenBalance)
        }
    }

    @Test fun aPoleRunnerCanStillClearTheRepeaterLaneInTripleThreat() {
        val g = game("PUZZLE_18")
        val row = g.plants.single { it.type == DOUBLE }.row
        g.send(VAULT, row)
        g.ticks(400)
        assertTrue(row in g.garden!!.puzzle!!.captured)
        assertEquals(550 - 100 + 125, g.gardenBalance)
    }

    @Test fun tenRaidBoardsCanBeWonWithTheirOwnCardsAndActualIncome() {
        val g = game("PUZZLE_20")
        val run = g.garden!!
        val puzzle = run.puzzle!!
        val layouts = listOf(3, 4, 5, 6, 7, 8, 9, 7, 8, 9)
        for ((stage, layout) in layouts.withIndex()) {
            assertEquals(layout, puzzle.patternFor(stage))
            val rows = g.plants.filter { it.type == SUN }.sortedByDescending { it.col }.map { it.row }
            for (row in rows) {
                if (row in puzzle.captured) continue
                val plants = g.plants.filter { it.row == row }.map { it.type }
                val kind = when (layout) {
                    3 -> DIGGER
                    4 -> LADDER
                    5 -> if (CACTUS in plants) HEAVY else BALLOON
                    6 -> GIANT
                    7 -> if (SNOW in plants) HEAVY else DANCER
                    8 -> if (PUFF in plants) HEAVY else VAULT
                    else -> if (CACTUS in plants) GIANT else BALLOON
                }
                g.send(kind, row)
                g.ticks(1450)
                if (row !in puzzle.captured && !g.finished) {
                    val next = g.special!!.cards.filter { it.price <= puzzle.budget }.maxBy { it.price }
                    g.send(next.attacker!!, row)
                    g.ticks(1450)
                }
                assertTrue("stage $stage row $row", row in puzzle.captured)
            }
            assertTrue(run.resting && !g.finished)
            if (stage == 0) assertEquals(175, g.gardenBalance)
            assertEquals(stage + 1, run.completed)
            val expected = puzzle.nextBudget(run.completed)
            val preview = puzzle.previewCards(run.completed).map { it.attacker to it.price }
            run.resume(g)
            assertEquals(expected, g.gardenBalance)
            assertEquals(preview, g.special!!.cards.map { it.attacker to it.price })
        }
    }

    @Test fun planningShowsRefundsWhileTheBattleClockIsStoppedAndOnlyFourBonusesArePaid() {
        val g = game("MINI_16")
        val run = g.garden!!
        val cards = g.special!!.cards
        g.pick(cards.single { it.plant == DOUBLE })
        g.tapCell(0, 0)
        assertEquals(2200, g.gardenBalance)
        assertEquals(-200, g.sunChanges.single().amount)
        g.pick(cards.single { it.plant == WALL })
        g.tapCell(0, 0)
        assertEquals(2200, g.gardenBalance)
        g.toggleShovel()
        g.tapCell(0, 0)
        assertEquals(2400, g.gardenBalance)
        assertEquals(200, g.lastSunChange!!.amount)
        assertEquals(1, g.starFlights.size)
        g.ticks(20)
        assertEquals(0L, g.elapsedMs)
        assertTrue(g.sunChanges.isEmpty() && g.starFlights.isEmpty())
        for (col in 0..1) for (row in 0..5) {
            g.pick(cards.single { it.plant == DOUBLE })
            g.tapCell(row, col)
        }
        assertEquals(0, g.gardenBalance)
        assertTrue(g.tapSupply(cards.single { it.plant == MELON }, settings).contains("还差 300"))
        assertNull(g.question)
        for (flag in 1..5) {
            assertTrue(run.launch(g))
            val lastBefore = g.lastSunChange
            g.ticks(1200)
            assertEquals(flag, run.completed)
            assertEquals(300 * minOf(4, flag), g.gardenBalance)
            if (flag < 5) {
                assertNotSame(lastBefore, g.lastSunChange)
                assertEquals(300, g.lastSunChange!!.amount)
                assertEquals(g.gardenBalance, g.lastSunChange!!.balance)
            } else assertSame(lastBefore, g.lastSunChange)
        }
        assertTrue(g.won)
    }

    @Test fun survivalLeavesAnAnswerableSunWhenTheAutomaticBonusArrivesDuringCleanup() {
        val g = game("SURVIVAL_11")
        val run = g.garden!!
        // Isolate the pickup boundary from deck choice. An extra answer in the
        // first flag makes the sixth answer fall one short of clearing flag two.
        for (row in 0..5) for (col in 0..2) {
            g.plants += DefensePlantUnit(WINTERMELON, row, col)
        }
        fun collect() {
            val q = checkNotNull(g.tapStar(g.stars.first().id, settings))
            assertTrue(g.answer(q.answer.toDouble(), RELAXED))
        }
        fun supply(n: Int) {
            g.stars.clear()
            repeat(n) { g.stars += FallingStar(-10L - it, 0, it) }
        }
        repeat(4) { supply(1); collect() }
        var limit = 2_000
        while (!run.awaitingSunAnswer(g) && limit-- > 0) g.ticks(1)
        assertEquals(1, run.completed)
        assertTrue(run.awaitingSunAnswer(g))
        assertTrue(run.hint(g).contains("点阳光"))
        g.stars.clear()
        g.stars += FallingStar(-99L, 0, 0, largeSun = true)
        g.ticks(2)
        assertEquals(1, g.stars.count { !it.coin && !it.largeSun })
        supply(1)
        collect()
        supply(3)
        collect()
        assertEquals(1, run.answersLeft(g))
        assertEquals(1, g.stars.size)
        assertEquals(1, g.autoPickupCharges)
        g.stars.clear()
        g.gardenSun()
        assertEquals(1, g.stars.size)
        assertEquals(1, g.autoPickupCharges)
        g.stars.clear()
        g.ticks(1)
        assertEquals(1, g.stars.size)
        assertEquals(1, g.autoPickupCharges)
        collect()
        g.ticks(1)
        assertEquals(2, run.completed)
        assertTrue(run.resting)
        run.resume(g)
        assertEquals(3, run.nextFlag)
        assertFalse(run.resting)
    }
}
