package com.game.maths

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GardenFixedDeckTest {
    private val settings = GameSettings()
    private val raids = (11..20).map { "PUZZLE_$it" }
    private val minis = listOf(3, 5, 8, 9, 16).map { "MINI_$it" }

    private fun game(key: String): DefenseEngine {
        val level = checkNotNull(GardenLevels.get(key))
        return DefenseEngine(Random(91), level.field, gardenLevel = level).apply { start() }
    }

    private fun DefenseEngine.answerCard(card: SupplyCard) {
        assertFalse(card.unlocked)
        tapSupply(card, settings)
        assertSame(card, question!!.card)
        assertTrue(answer(question!!.problem.answer.toDouble(), DefenseDifficulty.RELAXED))
        assertNull(question)
        assertTrue(card.unlocked)
        assertSame(card, special!!.picked)
        assertEquals(card.plant, selected)
    }

    private fun SpecialBattle.assertReplacement(before: List<SupplyCard>, index: Int): SupplyCard {
        val spent = before[index]
        val fresh = cards[index]
        assertFalse(spent in cards)
        assertNotSame(spent, fresh)
        assertEquals(spent.tool, fresh.tool)
        assertEquals(spent.plant, fresh.plant)
        assertEquals(spent.attacker, fresh.attacker)
        assertEquals(spent.price, fresh.price)
        assertFalse(fresh.unlocked)
        assertEquals(fresh.tool?.charges ?: 1, fresh.uses)
        assertEquals(0, fresh.mistakes)
        assertNull(fresh.problem)
        assertNull(picked)
        for (i in before.indices) if (i != index) assertSame(before[i], cards[i])
        return fresh
    }

    @Test fun fixedDeckIsLimitedToReusableChallenges() {
        for (level in GardenLevels.all) {
            val fixed = level.key in raids || level.key in minis
            val battle = game(level.key).special
            assertEquals(level.key, fixed, battle?.fixedDeck == true)
            if (battle != null) assertEquals(level.key, !fixed && level.task != GardenTask.VASES &&
                level.task != GardenTask.RAIN, battle.conveyor)
        }
        for (id in 5..50 step 5) {
            val level = checkNotNull(DefenseCampaign.level(id))
            val g = DefenseEngine(Random(91), level.battlefield, level).apply { start() }
            assertFalse(g.special!!.fixedDeck)
            assertEquals(id != 35, g.special!!.conveyor)
        }
    }

    @Test fun everyRaiderAutoSelectsCanBeCancelledAndNeedsANewQuestionInTheSameSlot() {
        for (key in raids) for (index in game(key).special!!.cards.indices) {
            val g = game(key)
            val battle = g.special!!
            val before = battle.cards.toList()
            val card = before[index]
            val initial = checkNotNull(g.gardenBalance)
            g.answerCard(card)
            g.tapCell(1, 5)
            assertSame(card, battle.picked)
            g.tapSupply(card, settings)
            assertNull(battle.picked)
            assertNull(g.selected)
            assertTrue(card.unlocked)
            g.tapCell(1, 6)
            assertTrue(g.zombies.isEmpty())
            assertEquals(initial, g.gardenBalance)
            assertNull(g.lastSunChange)
            g.tapSupply(card, settings)
            assertNull(g.question)
            assertSame(card, battle.picked)
            assertEquals(1, g.answeredCorrectly)
            g.tapCell(1, 6)
            assertEquals(card.attacker, g.zombies.single().type)
            assertEquals(initial - card.price, g.gardenBalance)
            assertEquals(before.size, battle.cards.size)
            val next = battle.assertReplacement(before, index)
            assertNull(g.selected)
            g.tapSupply(card, settings)
            assertNull(g.question)
            g.answerCard(next)
            assertEquals(2, g.answeredCorrectly)
            assertEquals(initial - card.price, g.gardenBalance)
        }
    }

    @Test fun nightmareReplacesOnlyTheFailedSlotForEveryFixedCard() {
        for (key in raids + minis) {
            val g = game(key)
            val battle = g.special!!
            val balance = g.gardenBalance
            for (index in battle.cards.indices) {
                val before = battle.cards.toList()
                g.tapSupply(before[index], settings)
                val answer = g.question!!.problem.answer.toDouble()
                assertFalse(g.answer(answer + 1.0, DefenseDifficulty.NIGHTMARE))
                assertNull(g.question)
                assertNull(g.selected)
                assertEquals(before.size, battle.cards.size)
                battle.assertReplacement(before, index)
                assertEquals(balance, g.gardenBalance)
                assertNull(g.lastSunChange)
            }
        }
    }

    @Test fun changingSlotsPreservesBothAPartlyUsedToolAndAnUnfinishedQuestion() {
        val g = game("MINI_8")
        val battle = g.special!!
        val before = battle.cards.toList()
        val fish = g.garden!!.arcade!!.fish.first()
        g.answerCard(before[0])
        g.tapCell(fish.row, fish.x(g.elapsedMs).toInt())
        assertEquals(1, before[0].uses)
        g.tapSupply(before[1], settings)
        val saved = g.question!!.problem
        g.abandonQuestion()
        g.tapSupply(before[2], settings)
        assertFalse(g.answer(g.question!!.problem.answer.toDouble() + 1, DefenseDifficulty.NIGHTMARE))
        battle.assertReplacement(before, 2)
        assertEquals(1, before[0].uses)
        g.tapSupply(before[1], settings)
        assertSame(saved, g.question!!.problem)
        assertTrue(g.answer(saved.answer.toDouble(), DefenseDifficulty.HARD))
        assertSame(before[1], battle.picked)
        g.tapSupply(before[0], settings)
        assertSame(before[0], battle.picked)
        assertEquals(1, before[0].uses)
    }

    @Test fun eachPaidPlantAndToolRearmsInPlaceAfterItsLastUse() {
        for (key in minis) for (index in game(key).special!!.cards.indices) {
            val g = game(key)
            val battle = g.special!!
            val arcade = g.garden!!.arcade!!
            val before = battle.cards.toList()
            val card = before[index]
            if (key == "MINI_8") arcade.points = 500
            g.answerCard(card)
            val uses = card.uses
            repeat(uses) { turn ->
                when (card.tool) {
                    GardenTool.FEED -> {
                        val fish = arcade.fish[turn]
                        g.tapCell(fish.row, fish.x(g.elapsedMs).toInt())
                    }
                    GardenTool.TRADE, GardenTool.ROTATE -> {
                        val match = arcade.match!!
                        val (a, b) = checkNotNull(match.hint(g))
                        g.tapCell(a / 6, a % 6)
                        if (!match.twist) g.tapCell(b / 6, b % 6)
                    }
                    null -> if (card.plant == DefensePlant.LILYPAD) g.tapCell(2, 2) else g.tapCell(0, 0)
                    else -> g.tapCell(0, 0)
                }
                if (turn + 1 < uses) {
                    assertSame(card, battle.picked)
                    assertSame(card, battle.cards[index])
                    assertEquals(uses - turn - 1, card.uses)
                }
            }
            battle.assertReplacement(before, index)
            if (card.tool == GardenTool.SPIN) {
                assertEquals(before.size + 1, battle.cards.size)
                val prize = battle.cards.last()
                assertNull(prize.tool)
                val won = battle.cards.toList()
                g.tapSupply(prize, settings)
                assertFalse(g.answer(g.question!!.problem.answer.toDouble() + 1, DefenseDifficulty.NIGHTMARE))
                val replacement = battle.assertReplacement(won, won.lastIndex)
                g.answerCard(replacement)
                g.tapCell(0, 0)
                assertEquals(replacement.plant, g.plants.single().type)
                assertFalse(replacement in battle.cards)
                assertNull(battle.picked)
            }
            assertEquals(before.size, battle.cards.size)
        }
    }

    @Test fun conveyorsVasesAndRainStillUnlockBeforeSelectionAndKeepTheirOrder() {
        for (key in listOf("MINI_1", "MINI_4", "PUZZLE_1", "PUZZLE_10")) {
            val g = game(key)
            val battle = g.special!!
            if (key == "MINI_4") {
                for (seed in g.garden!!.arcade!!.seeds.toList()) g.tapCell(0, seed.col)
            }
            if (battle.vases.isNotEmpty()) {
                val oldFirst = battle.cards.first()
                val vase = battle.vases.first { it.card == DefensePlant.DOUBLE }
                g.tapCell(vase.row, vase.col)
                assertEquals(vase.card, battle.cards.first().plant)
                assertSame(oldFirst, battle.cards[1])
            }
            val before = battle.cards.toList()
            assertTrue(before.size > 1)
            val card = before.first()
            g.tapSupply(card, settings)
            assertTrue(g.answer(g.question!!.problem.answer.toDouble(), DefenseDifficulty.RELAXED))
            assertTrue(card.unlocked)
            assertNull(battle.picked)
            assertNull(g.selected)
            assertEquals(before, battle.cards)
            g.tapSupply(card, settings)
            assertSame(card, battle.picked)
            g.tapCell(0, 0)
            assertEquals(before.drop(1), battle.cards)
        }
    }
}
