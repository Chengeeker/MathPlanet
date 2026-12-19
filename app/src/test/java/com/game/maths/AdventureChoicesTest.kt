package com.game.maths

import org.junit.Assert.*
import org.junit.Test

class AdventureChoicesTest {
    @Test fun sevenDistinctDestinationsShowAnActionAndItsMathReward() {
        assertEquals(7, adventureChoices.size)
        assertEquals(7, adventureChoices.map { it.title }.toSet().size)
        assertEquals("花园保卫战", adventureChoices.single { it.kind == null }.title)
        assertEquals(OrbitKind.entries.toSet(), adventureChoices.mapNotNull { it.kind }.toSet())
        for (game in adventureChoices) {
            assertTrue(game.howToPlay.startsWith("答题"))
            assertTrue(game.howToPlay.length > 20)
        }
        assertEquals(1, adventureColumns(320f, 1.15f))
        assertEquals(1, adventureColumns(405f, 1f))
        assertEquals(2, adventureColumns(800f, 1.25f))
        assertEquals(1, adventureColumns(800f, 2f))
        assertEquals(2, adventureColumns(1150f, 1.4f))
        assertEquals(0f, adventureSceneWidth(405f, 880f, 377f, 1), .01f)
        assertEquals(0f, adventureSceneWidth(1280f, 800f, 540f, 2), .01f)
        assertEquals(159.53f, adventureSceneWidth(800f, 1280f, 371f, 2), .01f)
    }

    @Test fun everyOldNameRemainsInTheParentReportAndKeepsItsLearningKey() {
        val old = OrbitKind.entries.map { TrainingRecord(it.formerTitle, "2 + 3 = ?", "2|ADD:3", false, false, 100) }
        val current = TrainingHistory.currentGameRecords(old)
        assertEquals(old.mapIndexed { i, r -> r.copy(game = OrbitKind.entries[i].title) }, current)
        assertEquals(current, TrainingHistory.currentGameRecords(current))
        assertEquals(1, TrainingHistory.mistakes(old + current).size)
        assertEquals("星兽棋阵", old.first().game)
    }

    @Test fun aPendingBonusIsNeverDisplayedAsCampaignStageZero() {
        assertEquals("读取进度中…", adventureProgress(false, null))
        assertEquals("检查存档", adventureProgress(true, null))
        for (kind in OrbitKind.entries) {
            val empty = OrbitBook(kind)
            assertEquals("${empty.campaign.size} 关冒险", adventureProgress(true, empty))
            val regular = OrbitBook(kind, saves = mapOf(empty.campaign.last() to byteArrayOf()))
            assertEquals("继续第 ${empty.campaign.size} 关", adventureProgress(true, regular))
            val bonus = empty.stages.indexOfFirst { it.bonus }
            if (bonus >= 0) {
                val saved = OrbitBook(kind, saves = mapOf(bonus + 1 to byteArrayOf()))
                assertEquals("继续特别关", adventureProgress(true, saved))
            }
        }
    }

    @Test fun exampleUsesTheUnsavedCustomLimitAndSelectedOperationAndCount() {
        val s = GameSettings(maxNumber = 5000)
        assertNull(s.previewProblem(null))
        assertNull(s.previewProblem(2))
        assertNull(s.previewProblem(1_000_001))
        for (upper in listOf(3, 4, 10, 37, 1_000_000)) for (op in Operation.entries) for (length in 2..5) {
            val choice = s.copy(terms = length, operations = setOf(op))
            val q = checkNotNull(choice.previewProblem(upper))
            assertEquals(length - 1, q.steps.size)
            assertTrue(q.steps.all { it.operator == op && it.operand in 0..upper })
            assertTrue(q.choices.all { it in 0..upper })
            assertEquals(q, choice.copy(voiceEnabled = false).previewProblem(upper))
            assertTrue(choice.arithmeticSummary().contains(op.symbol))
        }
        assertFalse(s.gardenExtraChallenge)
        assertFalse(s.copy(terms = 5).canExtendGarden(1_000_000))
        assertTrue(s.copy(terms = 5).canExtendGarden(100))
        assertTrue(s.copy(terms = 5, operations = setOf(Operation.ADD)).hasNarrowPractice(4))
        assertFalse(s.copy(terms = 5, operations = setOf(Operation.ADD)).hasNarrowPractice(10))
    }
}
