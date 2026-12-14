package com.game.maths

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GardenFeedbackTest {
    private fun game(key: String): DefenseEngine {
        val level = checkNotNull(GardenLevels.get(key))
        return DefenseEngine(Random(12), level.field, gardenLevel = level)
    }

    @Test fun openingGoalsUseUpcomingBoardAndKeepOriginalNumbers() {
        val g = game("PUZZLE_10")
        val run = g.garden!!
        val preview = run.setupGoal(g)
        assertTrue(preview, preview.contains("30 个罐子"))
        assertTrue(preview, preview.contains("8 题"))
        assertTrue(preview, preview.contains("6 个"))
        assertEquals("最好 3 盘", run.recordLabel(3))
        g.start()
        assertEquals(30, g.special!!.vases.size)
        assertEquals(preview, run.setupGoal(g))
        val pool = game("SURVIVAL_11")
        assertEquals("挑战第 1 旗", pool.garden!!.recordLabel(0))
        val raid = game("PUZZLE_20")
        assertTrue(raid.garden!!.setupGoal(raid).contains("425"))
        assertTrue(GardenLevels.all.none { "预算" in it.objective })
    }

    @Test fun vaseAndReelSuccessDoNotDependOnMessagePrefix() {
        val g = game("PUZZLE_10")
        g.start()
        val battle = g.special!!
        val prize = battle.vases.first { it.card != null }
        val enemy = battle.vases.first { it.card == null }
        assertEquals(BoardCue.OPEN, g.playCell(prize.row, prize.col).cue)
        assertEquals(BoardCue.TAP, g.playCell(prize.row, prize.col).cue)
        assertEquals(BoardCue.OPEN, g.playCell(enemy.row, enemy.col).cue)

        val slot = game("MINI_3")
        slot.start()
        val lever = slot.special!!.cards.first { it.tool == GardenTool.SPIN }
        slot.tapSupply(lever, GameSettings())
        assertTrue(slot.answer(slot.question!!.problem.answer.toDouble(), DefenseDifficulty.RELAXED))
        assertSame(lever, slot.special!!.picked)
        assertEquals(BoardCue.REWARD, slot.playCell(0, 0).cue)
        assertTrue(slot.garden!!.arcade!!.points > 0)
    }

    @Test fun receiptFollowsActualDeployment() {
        val raid = game("PUZZLE_11")
        raid.start()
        val cone = raid.special!!.cards.first { it.price == 75 }
        raid.tapSupply(cone, GameSettings())
        assertTrue(raid.answer(raid.question!!.problem.answer.toDouble(), DefenseDifficulty.RELAXED))
        assertSame(cone, raid.special!!.picked)
        assertEquals(BoardCue.TAP, raid.playCell(0, 5).cue)
        assertNull(raid.lastSunChange)
        assertEquals(BoardCue.REWARD, raid.playCell(0, 6).cue)
        assertEquals("−75", raid.lastSunChange!!.signedAmount())
        assertEquals(225, raid.gardenBalance)
    }
}
