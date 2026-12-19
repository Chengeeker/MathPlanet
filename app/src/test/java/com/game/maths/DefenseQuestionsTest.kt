package com.game.maths

import com.game.maths.DefenseDifficulty.HARD
import com.game.maths.DefenseDifficulty.NIGHTMARE
import com.game.maths.DefenseDifficulty.RELAXED
import com.game.maths.Operation.*
import org.junit.Assert.*
import org.junit.Test

class DefenseQuestionsTest {
    private val tiny = GameSettings(maxNumber = 3, terms = 5, operations = setOf(ADD))

    private fun battle(seed: Long = 43, level: String? = null): DefenseEngine {
        val stage = level?.let { checkNotNull(GardenLevels.get(it)) }
        return DefenseEngine(BattleRandom(seed), stage?.field ?: DefenseBattlefield.LAWN_POOL,
            gardenLevel = stage).apply { start() }
    }

    private fun DefenseEngine.snapshot() = BattleCheckpoint(this,
        gardenLevel?.deck?.distinct() ?: listOf(DefensePlant.SUN, DefensePlant.PEA), HARD, 0).encode()

    private fun DefenseEngine.reopen() = BattleCheckpoint.decode(slot, snapshot()).game

    private fun DefenseEngine.sunTask(s: GameSettings, large: Boolean, id: Long = 101): DefenseQuestion {
        stars += FallingStar(id, 0, 1, value = if (large) 75 else STAR_REWARD, largeSun = large)
        assertNotNull("No sun prompt for $s", tapStar(id, s))
        return checkNotNull(question)
    }

    private fun DefenseEngine.solve(s: GameSettings, difficulty: DefenseDifficulty = HARD) {
        val q = checkNotNull(question)
        val p = q.problem
        assertEquals(s.terms - 1, p.steps.size)
        assertTrue(p.steps.all { it.operator in s.operations })
        assertTrue("Question $p outside $s", p.fitsPractice(s))
        assertEquals(p.answer, MathEngine.evaluate(p.start, p.steps))
        val value = when (s.answerMode) {
            AnswerMode.MULTIPLE_CHOICE -> p.choices.single { it == p.answer }.toDouble()
            AnswerMode.NUMERIC_INPUT -> {
                p.answer.toString().forEach { q.enterKey(it.toString()) }
                checkNotNull(AnswerExpression.evaluate(q.draft))
            }
        }
        assertTrue(answer(value, difficulty))
        assertNull(question)
        assertFalse(answer(value, difficulty))
    }

    @Test fun allOperationSetsTermCountsAndInputModesReachOrdinaryLargeAndSupplyAnswers() {
        var cases = 0L
        for (max in listOf(3, 4, 10, 50, 100, 1_000, 1_000_000)) {
            for (mask in 1..15) for (terms in 2..5) for (mode in AnswerMode.entries) {
                val ops = Operation.entries.filter { mask and (1 shl it.ordinal) != 0 }.toSet()
                val settings = GameSettings(maxNumber = max, terms = terms, operations = ops, answerMode = mode)
                val g = battle(++cases)
                val before = g.sun
                assertNull(g.sunTask(settings, false).challengeHint)
                g.solve(settings)
                assertEquals(before + 25, g.sun)
                assertEquals(GARDEN_STANDARD_SUN, g.sunTask(settings, true, 102).challengeHint)
                g.solve(settings)
                assertEquals(before + 100, g.sun)
                assertEquals(2, g.answeredCorrectly)
                val belt = battle(cases, "MINI_2")
                val card = belt.special!!.cards.first()
                belt.tapSupply(card, settings)
                belt.solve(settings)
                assertTrue(card.unlocked)
            }
        }
        assertEquals(840L, cases)
    }

    @Test fun optingInKeepsTheRangeThenExtraTermCycleAcrossSaves() {
        val advanced = GameSettings(maxNumber = 10, operations = setOf(ADD), gardenExtraChallenge = true)
        val g = battle()
        val first = g.sunTask(advanced, true)
        assertEquals("范围扩到 20 以内", first.challengeHint)
        assertTrue(first.problem.answer > 10)
        first.draft = "3×"
        val copy = g.reopen()
        assertNull(copy.resumePractice(advanced.copy(answerMode = AnswerMode.NUMERIC_INPUT)))
        assertArrayEquals(g.snapshot(), copy.snapshot())
        assertEquals("3×", copy.question!!.draft)
        copy.solve(advanced.copy(maxNumber = 20))
        assertEquals("多算一步（3个数）", copy.sunTask(advanced, true, 102).challengeHint)
        copy.solve(advanced.copy(terms = 3))
        assertEquals(g.sun + 150, copy.sun)
        val onlyLonger = advanced.copy(maxNumber = 1_000_000)
        assertEquals("多算一步（3个数）", copy.sunTask(onlyLonger, true, 103).challengeHint)
        copy.solve(onlyLonger.copy(terms = 3))
        assertEquals(2, copy.autoPickupCharges)
        val small = tiny.copy(gardenExtraChallenge = true)
        assertEquals("范围扩到 8 以内", copy.sunTask(small, true, 104).challengeHint)
        copy.solve(small.copy(maxNumber = 8))
        assertEquals(2, copy.autoPickupCharges)
        assertEquals(g.sun + 300, copy.sun)
    }

    @Test fun aOneNumberExtensionProducesAGenuineChallengeForAllAllowedOperations() {
        for (mask in 1..15) for (terms in 2..5) for (mode in AnswerMode.entries) {
            val ops = Operation.entries.filter { mask and (1 shl it.ordinal) != 0 }.toSet()
            val s = GameSettings(maxNumber = 999_999, terms = terms, operations = ops, answerMode = mode,
                gardenExtraChallenge = true)
            val g = battle(1_000L * mask + 10 * terms + mode.ordinal)
            val q = g.sunTask(s, true)
            assertEquals("范围扩到 1000000 以内", q.challengeHint)
            val p = q.problem
            assertTrue(p.start == 1_000_000 || p.answer == 1_000_000 || p.steps.any { it.operand == 1_000_000 })
            assertFalse(p.fitsPractice(s))
            val before = g.sun
            g.solve(s.copy(maxNumber = 1_000_000))
            assertEquals(before + 75, g.sun)
        }
    }

    @Test fun optingOutReplacesAnOldChallengeWithoutChangingItsRewardOrTheNextChallenge() {
        val challenge = GameSettings(gardenExtraChallenge = true, operations = setOf(ADD))
        val g = battle()
        val old = g.sunTask(challenge, true)
        old.draft = "6+"
        val restored = g.reopen()
        assertNull(restored.resumePractice(tiny))
        val q = checkNotNull(restored.question)
        assertTrue(q.largeSun)
        assertEquals(GARDEN_STANDARD_SUN, q.challengeHint)
        assertEquals(old.starId, q.starId)
        assertEquals("", q.draft)
        assertEquals(g.stars, restored.stars)
        assertEquals(g.sun, restored.sun)
        restored.solve(tiny)
        assertEquals(g.sun + 75, restored.sun)
        assertEquals("多算一步（3个数）", restored.sunTask(challenge, true, 102).challengeHint)
    }

    @Test fun impossibleOptInNeverFallsBackOrBurnsAnExpiredDrop() {
        val high = GameSettings(terms = 5, maxNumber = 1_000_000, gardenExtraChallenge = true)
        val g = battle()
        val old = g.sunTask(tiny, true)
        // While Hard is running the original graphic may expire under an open answer.
        repeat(201) { g.step(100, HARD) }
        assertSame(old, g.question)
        assertNull(g.sunQuestion(old.starId))
        val copy = g.reopen()
        assertEquals(GARDEN_NO_CHALLENGE, copy.resumePractice(high))
        assertNull(copy.question)
        assertNull(copy.tapStar(old.starId, high))
        assertNull(copy.question)
        assertEquals(1, copy.stars.count { it.id == old.starId && it.largeSun && it.value == 75 })
        assertEquals(g.sun, copy.sun)
        assertEquals(g.elapsedMs, copy.elapsedMs)
        val ordinary = high.copy(gardenExtraChallenge = false)
        assertNotNull(copy.tapStar(old.starId, ordinary))
        copy.solve(ordinary)
        assertEquals(g.sun + 75, copy.sun)
        assertNull(copy.tapStar(old.starId, ordinary))
    }

    @Test fun retuningQuestionsKeepsEarnedCardsMistakeTotalsAndTheActiveSlot() {
        val g = battle(level = "MINI_5")
        val cards = g.special!!.cards
        val first = GameSettings(operations = setOf(DIVIDE))
        g.tapSupply(cards[0], first)
        g.solve(first)
        val uses = cards[0].uses
        for (i in 1..2) {
            g.tapSupply(cards[i], first)
            val q = checkNotNull(g.question)
            assertFalse(g.answer(q.problem.answer + 1.0, HARD))
            assertSame(q, g.question)
            q.enterKey("8")
            if (i == 1) g.abandonQuestion()
        }
        val restored = g.reopen()
        val slots = restored.special!!.cards
        assertNull(restored.resumePractice(first.copy(answerMode = AnswerMode.NUMERIC_INPUT, musicEnabled = false)))
        assertEquals("8", restored.question!!.draft)
        assertArrayEquals(g.snapshot(), restored.snapshot())
        assertNull(restored.resumePractice(tiny))
        assertTrue(slots[0].unlocked)
        assertEquals(uses, slots[0].uses)
        assertNull(slots[1].problem)
        assertSame(slots[2], restored.question!!.card)
        assertSame(slots[2].problem, restored.question!!.problem)
        assertEquals("", restored.question!!.draft)
        assertEquals(0, slots[2].mistakes)
        assertEquals(1, restored.answeredCorrectly)
        assertEquals(2, restored.answeredIncorrectly)
        restored.solve(tiny)
        restored.tapSupply(slots[1], tiny)
        restored.solve(tiny)
        assertTrue(restored.reopen().special!!.cards.all { it.unlocked })
    }

    @Test fun validWiderScopeAndDifferentInputKeepAnOrdinaryDraftAndTheRandomStream() {
        val g = battle()
        val old = g.sunTask(tiny, false)
        listOf("1", "1", "⌫", "×", "3").forEach(old::enterKey)
        assertEquals("1×3", old.draft)
        val wider = tiny.copy(maxNumber = 50, answerMode = AnswerMode.NUMERIC_INPUT)
        val copy = g.reopen()
        assertNull(copy.resumePractice(wider))
        assertArrayEquals(g.snapshot(), copy.snapshot())
        val q = checkNotNull(copy.question)
        assertEquals("1×3", q.draft)
        q.enterKey("清空")
        assertEquals("", q.draft)
        q.enterKey("00")
        repeat(AnswerExpression.MAX_LENGTH + 1) { q.enterKey("8") }
        assertEquals("8".repeat(AnswerExpression.MAX_LENGTH), q.draft)
        q.enterKey("清空")
        copy.solve(wider)
        assertEquals(g.sun + STAR_REWARD, copy.sun)
    }

    @Test fun settingsCheckIncludesIntermediateResultsChoicesAndExactDivision() {
        val scope = GameSettings(maxNumber = 10, terms = 3, operations = Operation.entries.toSet())
        val q = MathProblem(5, listOf(MathStep(ADD, 2), MathStep(SUBTRACT, 4)), 3, listOf(2, 3, 4, 5))
        assertTrue(q.fitsPractice(scope))
        assertFalse(q.fitsPractice(scope.copy(operations = setOf(ADD))))
        assertFalse(q.copy(choices = listOf(2, 3, 4, 11)).fitsPractice(scope))
        assertFalse(q.copy(choices = listOf(2, 3, 3, 5)).fitsPractice(scope))
        assertFalse(q.copy(steps = listOf(MathStep(ADD, 6), MathStep(SUBTRACT, 8))).fitsPractice(scope))
        assertFalse(q.copy(steps = listOf(MathStep(DIVIDE, 2), MathStep(ADD, 1))).fitsPractice(scope))
        assertFalse(q.copy(steps = listOf(MathStep(DIVIDE, 0), MathStep(ADD, 1))).fitsPractice(scope))
    }

    @Test fun invalidSubmissionsCannotCollectSunsDestroyCardsOrSpendAMistake() {
        val sun = battle().apply { sunTask(tiny, true) }
        val card = battle(level = "MINI_2").apply { tapSupply(special!!.cards.first(), tiny) }
        for (game in listOf(sun, card)) {
            val before = game.snapshot()
            for (value in listOf(Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY)) {
                assertFalse(game.answer(value, NIGHTMARE))
                assertArrayEquals(before, game.snapshot())
            }
        }
        val balance = sun.sun
        assertFalse(sun.answer(-1.0, NIGHTMARE))
        assertEquals(balance - 25, sun.sun)
        assertNull(sun.question)
        val original = card.question!!.card
        assertFalse(card.answer(-1.0, NIGHTMARE))
        assertFalse(card.special!!.cards.any { it === original })
    }

    @Test fun aRealTimeLossClosesTheFreeBattlePromptAndRejectsAnAlreadyStartedTap() {
        for (difficulty in listOf(HARD, NIGHTMARE)) {
            val g = battle()
            val q = g.sunTask(tiny, true)
            val balance = g.sun
            g.mowerRows.clear()
            repeat(5) { i ->
                g.zombies += DefenseZombieUnit(9_000L + i, ZombieKind.DRIFTER, 0, -.8f)
                g.step(100, difficulty)
            }
            assertTrue(g.finished)
            assertNull(g.question)
            assertFalse(g.answer(q.problem.answer.toDouble(), difficulty))
            assertEquals(balance, g.sun)
            assertEquals(0, g.answeredCorrectly)
            assertEquals(0, g.answeredIncorrectly)
        }
    }

    @Test fun finalSurvivalAnswersRemainPossibleEvenWithTheSmallestFiveTermPractice() {
        val g = battle(level = "SURVIVAL_1")
        val run = checkNotNull(g.garden)
        for (row in 0 until g.battlefield.rowCount) for (col in 0..2) {
            g.plants += DefensePlantUnit(DefensePlant.WINTERMELON, row, col)
        }
        var limit = 2_000
        while (!run.awaitingSunAnswer(g) && limit-- > 0) g.step(100, RELAXED)
        assertTrue(run.awaitingSunAnswer(g))
        for (op in listOf(ADD, SUBTRACT, ADD)) {
            g.stars.clear()
            g.step(100, RELAXED)
            val manual = g.stars.first { !it.coin && !it.largeSun }
            val settings = tiny.copy(operations = setOf(op), answerMode = AnswerMode.NUMERIC_INPUT)
            assertNotNull(g.tapStar(manual.id, settings))
            val time = g.elapsedMs
            g.step(100, RELAXED)
            assertEquals(time, g.elapsedMs)
            g.solve(settings, RELAXED)
        }
        g.step(100, RELAXED)
        assertEquals(1, run.completed)
        assertTrue(run.resting)
    }
}
