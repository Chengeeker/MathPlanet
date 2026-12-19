package com.game.maths

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewQuestionTest {
    private fun mistake(key: String, question: String = "") = TrainingRecord(
        game = OrbitKind.PET.title, question = question, key = key, correct = false,
        methodCorrect = false, elapsedMs = 1000, timestamp = 50
    )

    @Test fun scopeChangesCheckEveryOperandAndIntermediateWithoutDeletingHistory() {
        val records = listOf(
            mistake("24|DIVIDE:3"),               // answer 8, start too high
            mistake("1|ADD:20|DIVIDE:3"),         // answer 7, later numbers too high
            mistake("8|ADD:7|SUBTRACT:9"),        // all numbers fit, intermediate 15
            mistake("7|SUBTRACT:9|ADD:6"),        // negative intermediate
            mistake("3|MULTIPLY:2|SUBTRACT:3"),  // wrong operation
            mistake("3|ADD:4|SUBTRACT:1")
        )
        val snapshot = records.toList()
        val original = TrainingHistory.mistakes(records)
        val small = GameSettings(maxNumber = 10, terms = 3)
        fun keys(settings: GameSettings) =
            questionsForReview(original, settings, Random(1)).map { it.learningKey }.toSet()
        assertEquals(setOf("3|ADD:4|SUBTRACT:1"), keys(small))
        assertTrue(keys(small.copy(terms = 2)).isEmpty())
        assertTrue(keys(small.copy(operations = setOf(Operation.ADD))).isEmpty())
        assertTrue(keys(small.copy(minNumber = 2)).isEmpty())
        val wide = small.copy(maxNumber = 25, operations = Operation.entries.toSet())
        assertEquals(setOf("24|DIVIDE:3"), keys(wide.copy(terms = 2)))
        assertEquals(records.drop(1).filterNot { it.key.startsWith("7|") }.map { it.key }.toSet(), keys(wide))
        assertEquals(records.drop(1).map { it.key }.toSet(), keys(wide.copy(allowNegative = true)))
        assertEquals(snapshot, records)
        assertEquals(6, TrainingHistory.mistakes(records).size)
    }

    @Test fun narrationUsesTheDisplayedOrderOperatorsAndGroupingWithoutChangingLearningKeys() {
        val records = listOf(
            mistake("MULTIPLY:3:4", "4 × 3 = ?"), mistake("24|DIVIDE:3", "24 ÷ 3 = ?"),
            mistake("ADD:2:7", "7 + 2 = ?"), mistake("SUB:10:1", "10 − 1 = ?"),
            mistake("2|ADD:5|MULTIPLY:3", "(2 + 5) × 3 = ?")
        )
        val s = GameSettings(maxNumber = 50, operations = Operation.entries.toSet())
        val reviews = questionsForReview(records, s, Random(25)) +
            questionsForReview(records, s.copy(terms = 3), Random(26))
        assertEquals(records.map { it.key }, reviews.map { it.learningKey })
        assertEquals(records.map { it.question }, reviews.map { it.expression })
        val speech = reviews.map { MandarinNumbers.tokenizeExpression(it.arithmeticProblem().expression) }
        assertEquals(listOf("n_4", "q_multiply", "n_3"), speech.first())
        assertTrue("q_divide" in speech[1])
        assertEquals(listOf("n_7", "q_plus", "n_2"), speech[2])
        assertTrue("q_minus" in speech[3])
        assertEquals(listOf("q_lparen", "n_2", "q_plus", "n_5", "q_rparen", "q_multiply", "n_3"),
            speech.last())
        val resolved = records.last().copy(game = SoloGame.REVIEW.title, key = reviews.last().learningKey,
            correct = true, methodCorrect = true)
        assertFalse(TrainingHistory.mistakes(records + resolved).any { it.key == resolved.key })
    }

    @Test fun corruptedKeysNonIntegralDivisionsAndOversizedProductsNeverTurnIntoFallbackQuestions() {
        val malformed = listOf("", "5", "0|", "MULTIPLY:3", "SUB:1:2:3", "ADD:2:3:4",
            "8|BAD:1", "12|DIVIDE:0", "7|DIVIDE:2", "1|ADD:2:1", "1|ADD:1|ADD:1|ADD:1|ADD:1|ADD:1",
            "MULTIPLY:1000000:1000000", "1|MULTIPLY:1000000|MULTIPLY:1000000|DIVIDE:1000000",
            "MONEY:CASHIER:5:2", "MONEY:CUSTOMER:0:0")
        malformed.forEach { assertNull(it, parseRecordedQuestion(it)) }
        assertTrue(questionsForReview(malformed.map { mistake(it) }, GameSettings()).isEmpty())
    }

    @Test fun shopReviewsKeepTheirOwnPaymentOrChangeInteractionAndCheckAllMoneyAmounts() {
        val records = listOf("MONEY:CUSTOMER:8:0", "MONEY:CASHIER:7:10",
            "MONEY:CASHIER:9:12", "MONEY:CUSTOMER:12:0").map { mistake(it) }
        val s = GameSettings(maxNumber = 10, terms = 5, operations = setOf(Operation.DIVIDE),
            answerMode = AnswerMode.NUMERIC_INPUT)
        val review = questionsForReview(records, s)
        assertEquals(listOf(ShopRole.CUSTOMER, ShopRole.CASHIER), review.map { it.role })
        assertEquals(listOf(8, 3), review.map { it.answer })
        assertTrue(review.all { it.isMoney && it.calculation == null })
        assertEquals(4, questionsForReview(records, s.copy(maxNumber = 12)).size)
    }

    @Test fun numericReviewUsesTheSameCalculatorAndRejectsIncompleteDrafts() {
        val s = GameSettings(answerMode = AnswerMode.NUMERIC_INPUT)
        val q = questionsForReview(listOf(mistake("ADD:2:4")), s).single()
        assertEquals(AnswerMode.NUMERIC_INPUT, q.reviewMode)
        listOf("", "6+", "1÷0", "1..1", "6".repeat(AnswerExpression.MAX_LENGTH + 1))
            .forEach { assertNull(it, q.checkReviewDraft(it)) }
        listOf("6", "8−2", "2+2×2", "3÷0.5").forEach { assertEquals(it, true, q.checkReviewDraft(it)) }
        assertEquals(false, q.checkReviewDraft("6.1"))
    }

    @Test fun bothAnswerModesReplayRealGameRecordsWithFourInRangeChoices() {
        val random = Random(127)
        var total = 0
        for (high in listOf(3, 10, 137, 1_000_000)) for (terms in 2..5) for (mask in 1..15) {
            val ops = Operation.entries.filter { (mask and (1 shl it.ordinal)) != 0 }.toSet()
            val scope = GameSettings(maxNumber = high, operations = ops, terms = terms)
            val problem = checkNotNull(MathEngine.generate(scope, random))
            val key = RoundProblemPlanner.learningKey(problem)
            val source = mistake(key, problem.expression)
            for (mode in AnswerMode.entries) {
                val s = scope.copy(answerMode = mode)
                val q = questionsForReview(listOf(source), s, random).single()
                val replay = q.arithmeticProblem()
                val label = "$mode 0..$high $key"
                assertEquals(label, mode, q.reviewMode)
                assertEquals(label, problem.expression, replay.expression)
                assertEquals(label, problem.answer, replay.answer)
                assertEquals(label, key, q.learningKey)
                assertTrue(label, replay.fitsPractice(s))
                assertEquals(label, 4, replay.choices.distinct().size)
                assertTrue(label, replay.answer in replay.choices && replay.choices.all { it in 0..high })
                total++
            }
        }
        assertEquals(480, total)
        println("review matrix $total prompts: 4 maxima x 4 lengths x 15 operation sets x 2 modes")
    }
}
