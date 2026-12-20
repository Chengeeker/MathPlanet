package com.game.maths

import org.junit.Assert.*
import org.junit.Test

/** Use the actual six opening positions. No mock wallet or free reward path.
 * These are session/answer tests. Touch routing is verified separately. */
class OrbitQuestionMatrixTest {
    private fun balance(game: OrbitGame): Int = when (game) {
        is ChessGame -> game.coins
        is PetGame -> game.energy
        is TribeGame -> game.flags
        is SiegeGame -> game.energy
        is EstateGame -> game.current.cash
        is BeaconGame -> game.battle.crystals
        else -> error("Unverified game")
    }

    private fun openingReward(kind: OrbitKind) = when (kind) {
        OrbitKind.CHESS, OrbitKind.PET -> 3
        OrbitKind.TRIBE -> 1
        OrbitKind.SIEGE, OrbitKind.BEACON -> 4
        OrbitKind.ESTATE -> 10
    }

    @Test fun allWorldsAndAnswerModesUseTheSameRangeTermsOperationsAndQuestionSeed() {
        val maxima = listOf(3, 4, 5, 10, 50, 100, 137, 1000, 1_000_000)
        val counts = IntArray(OrbitKind.entries.size)
        val samples = linkedMapOf<String, String>()
        for (high in maxima) for (terms in 2..5) for (mask in 1..15) {
            val selected = Operation.entries.filter { (mask and (1 shl it.ordinal)) != 0 }.toSet()
            val seed = high * 1000L + terms * 100 + mask
            var reference: MathProblem? = null
            for (kind in OrbitKind.entries) for (mode in AnswerMode.entries) {
                val s = GameSettings(maxNumber = high, terms = terms, operations = selected,
                    answerMode = mode, gardenExtraChallenge = kind.ordinal % 2 == 0)
                val game = kind.world.start(1, seed + kind.ordinal, "")
                val run = OrbitSession(game, BattleRandom(seed))
                val label = "$kind $mode 0..$high $terms $selected"
                assertTrue(label, run.open(s, 0))
                val prompt = checkNotNull(run.pending)
                val q = prompt.problem
                if (reference == null) reference = q
                assertEquals(label, reference, q)
                assertEquals(label, terms - 1, q.steps.size)
                assertTrue(label, q.start in 1..high)
                assertTrue(label, q.steps.all { it.operator in selected && it.operand in 0..high })
                assertEquals(label, 4, q.choices.size)
                assertEquals(label, 4, q.choices.distinct().size)
                assertTrue(label, q.answer in q.choices && q.choices.all { it in 0..high })
                assertEquals(label, q.answer, MathEngine.evaluate(q.start, q.steps))
                val key = RoundProblemPlanner.learningKey(q)
                assertEquals(label, q.answer, checkNotNull(parseRecordedQuestion(key)).answer)
                val initial = balance(game)
                val miss = q.choices.first { it != q.answer }
                assertEquals(label, AttemptOutcome.RETRY, run.answer(prompt, miss.toDouble(), 100))
                assertEquals(label, initial, balance(game))
                val value = when (s.answerMode) {
                    AnswerMode.NUMERIC_INPUT -> {
                        prompt.draft = q.answer.toString()
                        checkNotNull(AnswerExpression.evaluate(prompt.draft))
                    }
                    AnswerMode.MULTIPLE_CHOICE -> q.choices.single { it == q.answer }.toDouble()
                }
                assertEquals(label, AttemptOutcome.CORRECT_AFTER_RETRY, run.answer(prompt, value, 200))
                assertEquals(label, AttemptOutcome.IGNORED, run.answer(prompt, value, 300))
                assertEquals(label, initial + openingReward(kind), balance(game))
                assertEquals(label, 1, run.answered)
                assertEquals(label, 0, run.firstTry)
                counts[kind.ordinal]++
                if (kind == OrbitKind.entries.first() && mode == AnswerMode.MULTIPLE_CHOICE &&
                    ((high == 100 && terms in listOf(2, 5) && selected.size == 1) ||
                        (high == 3 && terms == 5 && selected.size == 1) ||
                        (high == 1_000_000 && terms == 5 && mask == 15))) {
                    samples["0..$high $terms $selected"] = "${q.expression} -> ${q.answer} ${q.choices}"
                }
            }
        }
        for (kind in OrbitKind.entries) {
            assertEquals(1080, counts[kind.ordinal])
            println("orbit matrix $kind: ${counts[kind.ordinal]} prompts, 9 maxima x 4 lengths x 15 operation sets x 2 modes")
        }
        samples.forEach { (scope, example) -> println("orbit sample $scope $example") }
    }

    @Test fun checkpointsKeepValidWorkAcrossPresentationChangesAndReplaceOnlyOutdatedQuestions() {
        for (kind in OrbitKind.entries) {
            val run = OrbitSession(kind.world.start(1, 97L, ""), BattleRandom(5L))
            val s = GameSettings(maxNumber = 100, terms = 3, operations = setOf(Operation.MULTIPLY),
                answerMode = AnswerMode.NUMERIC_INPUT)
            assertTrue(run.open(s, 100))
            val original = checkNotNull(run.pending)
            assertEquals(AttemptOutcome.RETRY, run.answer(original, -1.0, 130))
            original.draft = "2×"
            val bytes = OrbitBook(kind).capture(run, 200).encode()
            fun resume() = OrbitBook.decode(kind, bytes).resume(1)
            val presentation = s.copy(voiceEnabled = false, pinyinEnabled = true, roundLength = 20,
                gardenExtraChallenge = true,
                answerMode = AnswerMode.MULTIPLE_CHOICE)
            val retained = resume()
            val restored = checkNotNull(retained.pending)
            assertEquals("有题待答", retained.pendingLabel(presentation))
            assertTrue(retained.open(presentation, 4000))
            assertSame(restored, retained.pending)
            assertEquals(original.problem, restored.problem)
            assertEquals(1, restored.mistakes)
            assertEquals(100L, restored.elapsed)
            retained.defer(4200)
            assertTrue(retained.open(s, 5400))
            assertEquals("2×", retained.pending!!.draft)
            assertEquals(AttemptOutcome.CORRECT_AFTER_RETRY, retained.answer(restored,
                restored.problem.answer.toDouble(), 5500))
            assertEquals(400L, restored.elapsed)
            assertNull(retained.pendingLabel(s))
            for (changed in listOf(s.copy(maxNumber = 3), s.copy(terms = 5),
                    s.copy(operations = setOf(Operation.DIVIDE)))) {
                val next = resume()
                val before = balance(next.game)
                val stale = checkNotNull(next.pending)
                assertEquals("将出新题", next.pendingLabel(changed))
                assertEquals("有题待答", next.pendingLabel(s))
                assertEquals("2×", stale.draft)
                assertTrue(next.open(changed, 5000))
                val active = checkNotNull(next.pending)
                assertNotSame(stale, active)
                assertEquals("", active.draft)
                assertEquals(0, active.mistakes)
                assertEquals(0L, active.elapsed)
                assertEquals(changed.terms - 1, active.problem.steps.size)
                assertTrue(active.problem.steps.all { it.operator in changed.operations })
                assertTrue(active.problem.choices.all { it in 0..changed.maxNumber })
                assertEquals(AttemptOutcome.IGNORED, next.answer(stale, stale.problem.answer.toDouble(), 5200))
                assertEquals(before, balance(next.game))
                assertEquals(AttemptOutcome.CORRECT, next.answer(active, active.problem.answer.toDouble(), 5300))
                assertEquals(before + openingReward(kind), balance(next.game))
                assertEquals(1, next.firstTry)
            }
        }
    }

    @Test fun legacyDivisorBelowAnOldPositiveMinimumIsNotReplayed() {
        val kind = OrbitKind.CHESS
        val s = GameSettings(minNumber = 2, maxNumber = 10, operations = setOf(Operation.DIVIDE))
        val stale = MathProblem(7, listOf(MathStep(Operation.DIVIDE, 1)), 7, listOf(6, 7, 8, 9))
        val run = OrbitSession(kind.world.start(1, 97L, ""), BattleRandom(2L),
            pending = OrbitPrompt(stale, "7"), syllabus = "2, 10, 2, [DIVIDE]")
        val restored = OrbitBook.decode(kind, OrbitBook(kind).capture(run, 1).encode()).resume(1)
        assertEquals("将出新题", restored.pendingLabel(s))
        assertTrue(restored.open(s, 2))
        val next = checkNotNull(restored.pending)
        assertEquals("", next.draft)
        assertTrue(next.problem.steps.single().operand in 2..10)
        assertEquals(0, balance(restored.game))
    }
}
