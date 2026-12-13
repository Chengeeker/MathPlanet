package com.game.maths

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GardenRunTest {
    private fun game(key: String, seed: Int = 91): DefenseEngine {
        val level = checkNotNull(GardenLevels.get(key))
        return DefenseEngine(Random(seed), level.field, gardenLevel = level).apply { start() }
    }

    private fun DefenseEngine.waitMs(ms: Int, difficulty: DefenseDifficulty = DefenseDifficulty.RELAXED) {
        repeat(ms / 100) { step(100L, difficulty) }
    }

    private fun DefenseEngine.pick(card: SupplyCard) {
        val settings = GameSettings()
        if (!card.unlocked) {
            tapSupply(card, settings)
            assertTrue(answer(question!!.problem.answer.toDouble(), DefenseDifficulty.RELAXED))
            assertNull(selected)
        }
        if (special!!.picked !== card) tapSupply(card, settings)
        assertSame(card, special!!.picked)
    }

    @Test fun eachSurvivalFieldKeepsItsBoardBeyondTheAdventureClock() {
        for (i in 1..11) {
            val g = game("SURVIVAL_$i")
            val run = g.garden!!
            val rests = mutableListOf<Int>()
            // A fixed high-power fixture isolates the schedule from individual deck strategies.
            for (row in 0 until g.battlefield.rowCount) {
                for (col in 0..2) g.plants += DefensePlantUnit(DefensePlant.WINTERMELON, row, col)
                g.plants += DefensePlantUnit(DefensePlant.CACTUS, row, 3)
            }
            val anchor = g.plants.first { it.type == DefensePlant.WINTERMELON }
            val flags = when { i <= 5 -> 5; i == 11 -> 12; else -> 10 }
            var ticks = 0
            while (run.completed < flags && !g.finished && ticks++ < 18000) {
                if (run.resting) {
                    val before = g.elapsedMs
                    rests += run.completed
                    g.waitMs(1_000)
                    assertEquals(before, g.elapsedMs)
                    run.resume(g)
                    assertTrue(anchor in g.plants)
                }
                g.stars.firstOrNull()?.let {
                    val q = g.tapStar(it.id, GameSettings())
                    if (q != null) g.answer(q.answer.toDouble(), DefenseDifficulty.RELAXED)
                }
                g.step(100L, DefenseDifficulty.RELAXED)
            }
            assertEquals("field $i", flags, run.completed)
            assertTrue(g.elapsedMs > 150_000)
            assertEquals((1 until flags).filter { i <= 5 || it % 2 == 0 }, rests)
            assertEquals(i != 11, g.won)
            assertTrue(g.answeredCorrectly >= flags * 3)
        }
    }

    @Test fun portalsCarryBothDirectionsAndGiantBallPiercesHeavyEquipment() {
        val g = game("MINI_11")
        val unit = g.specialEnemy(ZombieKind.DRIFTER, 3, 6.49f)
        val shot = DefenseShot(0, 3.55f, 20, false)
        g.shots += shot
        g.waitMs(100)
        assertEquals(0, unit.row)
        assertTrue(unit.x < 3.5f)
        assertEquals(3, shot.row)
        assertTrue(shot.x > 6.5f)
        val bowl = game("MINI_18")
        bowl.waitMs(4500)
        bowl.pick(bowl.special!!.cards.first { it.plant == DefensePlant.TALLNUT })
        bowl.specialEnemy(ZombieKind.HEAVY, 0, 2f)
        bowl.specialEnemy(ZombieKind.SHELL, 0, 4f)
        bowl.tapCell(0, 1)
        bowl.waitMs(1300)
        assertTrue(bowl.special!!.hits >= 2)
    }

    @Test fun mapGoalsAreIndependentOfTheOtherFortyNineCampaignStages() {
        val g = game("MINI_15")
        assertEquals(5, g.gravestones.size)
        g.waitMs(2100)
        val hammer = g.special!!.cards.first()
        g.pick(hammer)
        g.tapCell(4, 0)
        assertEquals(2, hammer.uses)
        val z = g.zombies.single()
        g.tapCell(z.row, z.x.toInt())
        assertEquals(1, hammer.uses)
        val star = game("MINI_7")
        val fruit = star.special!!.cards.first()
        star.pick(fruit)
        star.tapCell(0, 0)
        assertSame(fruit, star.special!!.picked)
        star.tapCell(0, 3)
        assertEquals(1, star.garden!!.arcade!!.lit(star))
        val graft = game("MINI_1")
        graft.waitMs(16_000)
        assertEquals(DefensePlant.PEA, graft.zombies.single().bud)
        val sled = game("MINI_13")
        assertEquals(16, sled.iceTrails.size)
        sled.waitMs(16_000)
        assertEquals(ZombieKind.ZAMBONI, sled.zombies.single().type)
    }

    @Test fun catalogAndProgressDoNotUseAdventureIds() {
        val all = GardenLevels.all
        assertEquals(51, all.map { it.key }.distinct().size)
        assertEquals(3, all.count { it.endless })
        assertEquals(listOf(20, 20, 11), GardenMode.entries.map { mode -> all.count { it.mode == mode } })
        assertEquals(20, all.take(20).map { it.task }.distinct().size)
        assertEquals(10, all.count { GardenLevels.unlocked(it, emptySet(), false) })
        assertTrue(all.all { GardenLevels.unlocked(it, emptySet(), true) })
        assertFalse(GardenLevels.unlocked(all.last(), setOf("SURVIVAL_10"), false))
        assertTrue(GardenLevels.unlocked(all.last(), (1..10).map { "SURVIVAL_$it" }.toSet(), false))
        assertTrue(GardenLevels.unlocked(all[3], setOf("MINI_2"), false))
        assertFalse(GardenLevels.unlocked(all[4], setOf("MINI_2"), false))
        assertFalse(GardenLevels.unlocked(all[31], setOf("PUZZLE_1"), false))
    }

    @Test fun everyBoardCanStartResetAndNeverWinsByWaiting() {
        for (level in GardenLevels.all) for (difficulty in DefenseDifficulty.entries) {
            val g = game(level.key, difficulty.ordinal + 2)
            val original = g.garden
            assertNull(g.campaignLevel)
            g.waitMs(165_000, difficulty)
            assertFalse(level.key, g.won)
            assertEquals(level.key, 0, g.garden!!.completed)
            g.reset()
            g.start()
            assertNotSame(original, g.garden)
            assertEquals(0L, g.elapsedMs)
            assertFalse(g.finished)
            assertEquals(0, g.answeredCorrectly)
            assertEquals(5, g.lives)
        }
    }

    @Test fun originalQuestionLivesOnEachCardAndOnlyWrongCardIsReplaced() {
        for (key in listOf("MINI_5", "MINI_8", "MINI_16", "PUZZLE_11", "PUZZLE_1")) {
            val g = game(key)
            val cards = g.special!!.cards
            val first = cards.first()
            val second = cards[1]
            g.pick(second)
            val question = g.tapAndRead(first)
            g.waitMs(1000)
            assertEquals(0L, g.elapsedMs)
            g.abandonQuestion()
            assertSame(question, g.tapAndRead(first))
            assertFalse(g.answer(-100000.0, DefenseDifficulty.HARD))
            assertSame(question, g.question!!.problem)
            g.waitMs(1000, DefenseDifficulty.HARD)
            if (key != "MINI_16") assertEquals(1000L, g.elapsedMs)
            assertFalse(g.answer(-100000.0, DefenseDifficulty.NIGHTMARE))
            assertFalse(first in cards)
            assertTrue(second in cards && second.unlocked)
            assertTrue(cards.any { it.plant == first.plant && it.attacker == first.attacker && !it.unlocked })
        }
    }

    private fun DefenseEngine.tapAndRead(card: SupplyCard): MathProblem {
        tapSupply(card, GameSettings())
        return question!!.problem
    }

    @Test fun bothMatchRulesChargeOnlySuccessfulMovesAndResolveRefills() {
        for (n in listOf(5, 9)) for (seed in 1..6) {
            val g = game("MINI_$n", seed)
            val m = g.garden!!.arcade!!.match!!
            var moves = 0
            while (!m.done && moves++ < 20) {
                val card = g.special!!.cards.first()
                g.pick(card)
                val uses = card.uses
                g.tapCell(4, 8)
                assertEquals(uses, card.uses)
                val (a, b) = checkNotNull(m.hint(g))
                g.tapCell(a / 6, a % 6)
                if (!m.twist) g.tapCell(b / 6, b % 6)
                assertEquals(uses - 1, card.uses)
                assertEquals(30, g.plants.size)
            }
            assertTrue(m.done)
            g.step(100, DefenseDifficulty.HARD)
            assertTrue(g.won)
        }
    }

    @Test fun fishNeedFeedingCollectionAndAnExplicitTrophyPurchase() {
        val g = game("MINI_8")
        val arcade = g.garden!!.arcade!!
        repeat(5) {
            g.pick(g.special!!.cards.first { it.tool == GardenTool.FEED })
            for (fish in arcade.fish) g.tapCell(fish.row, fish.x(g.elapsedMs).toInt())
            g.waitMs(4100)
            for (fish in arcade.fish) g.tapCell(fish.row, fish.x(g.elapsedMs).toInt())
        }
        assertEquals(500, arcade.points)
        assertFalse(g.won)
        g.pick(g.special!!.cards.first { it.tool == GardenTool.CUP })
        g.tapCell(0, 0)
        g.waitMs(100)
        assertTrue(g.won)
        val idle = game("MINI_8")
        idle.waitMs(37_000)
        assertTrue(idle.finished && !idle.won)
    }

    @Test fun rainStoresLockedSeedsAndColumnsOnlyCopyToVacantPots() {
        val rain = game("MINI_4")
        rain.waitMs(3000)
        val drop = rain.garden!!.arcade!!.seeds.first()
        rain.tapCell(drop.row, drop.col)
        val card = rain.special!!.cards.single()
        assertFalse(card.unlocked)
        rain.pick(card)
        rain.tapCell(2, 6)
        assertSame(card, rain.special!!.picked)
        rain.tapCell(2, 1)
        assertTrue(rain.special!!.cards.isEmpty())
        val g = game("MINI_12")
        val first = g.special!!.cards.first()
        g.pick(first)
        g.tapCell(1, 7)
        assertSame(first, g.special!!.picked)
        g.tapCell(1, 1)
        assertEquals(5, g.plants.count { it.type == first.plant })
    }

    @Test fun reserveLocksSpendingInCombatAndKeepsItsBudgetBetweenFlags() {
        val g = game("MINI_16")
        val run = g.garden!!
        assertFalse(run.launch(g))
        for (row in 0..5) {
            g.pick(g.special!!.cards.first { it.plant == DefensePlant.DOUBLE })
            g.tapCell(row, 0)
        }
        assertEquals(1200, run.arcade!!.points)
        assertTrue(run.launch(g))
        g.tapSupply(g.special!!.cards.first(), GameSettings())
        assertNull(g.question)
        g.waitMs(80_000)
        assertTrue(run.planning)
        assertEquals(1, run.completed)
        assertEquals(1500, run.arcade.points)
    }

    @Test fun vaseRecoveryAndReversePlacementAreNotNormalLawnVictory() {
        val g = game("PUZZLE_1")
        val battle = g.special!!
        battle.vases.toList().forEach { g.tapCell(it.row, it.col) }
        g.waitMs(55_000)
        assertFalse(g.won)
        assertEquals(0, g.garden!!.kills)
        assertTrue(g.garden!!.nextEnemy != null || g.zombies.isNotEmpty())
        val raid = game("PUZZLE_13")
        val attacker = raid.special!!.cards.first { it.attacker == ZombieKind.DIGGER }
        val before = raid.garden!!.puzzle!!.budget
        raid.pick(attacker)
        raid.tapCell(0, 2)
        assertSame(attacker, raid.special!!.picked)
        assertEquals(before, raid.garden!!.puzzle!!.budget)
        raid.tapCell(0, 6)
        assertTrue(raid.zombies.single().underground)
        raid.waitMs(40_000)
        assertTrue(0 in raid.garden!!.puzzle!!.captured)
        assertEquals(5, raid.lives)
        assertFalse(raid.won)
    }
}
