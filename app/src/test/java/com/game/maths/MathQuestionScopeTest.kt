package com.game.maths

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class MathQuestionScopeTest {
    /** Independent arithmetic, including each intermediate result and the
     * operands omitted by checking only the first number and final answer. */
    private fun verify(s: GameSettings, q: MathProblem) {
        val range = s.minNumber..s.maxNumber
        val text = "${q.expression} in $range"
        var value = q.start.toLong()
        assertTrue(text, q.start in range && q.start != 0)
        assertEquals(text, s.terms - 1, q.steps.size)
        for (step in q.steps) {
            val n = step.operand.toLong()
            assertTrue(text, step.operand in range && step.operator in s.operations)
            value = when (step.operator) {
                Operation.ADD -> value + n
                Operation.SUBTRACT -> value - n
                Operation.MULTIPLY -> value * n
                Operation.DIVIDE -> {
                    assertNotEquals(text, 0L, n)
                    assertEquals(text, 0L, value % n)
                    value / n
                }
            }
            assertTrue(text, value in s.minNumber.toLong()..s.maxNumber.toLong())
        }
        assertEquals(text, value, q.answer.toLong())
        assertEquals(text, 4, q.choices.size)
        assertEquals(text, 4, q.choices.distinct().size)
        assertTrue(text, q.answer in q.choices && q.choices.all { it in range })
    }

    @Test fun eachSelectedFirstOperationWorksAndUnselectedOnesCannotLeakIn() {
        val random = Random(830)
        var valid = 0
        var rejected = 0
        for (high in listOf(3, 4, 5, 10, 50, 100, 137, 1000, 1_000_000)) {
            for (terms in 2..5) for (mask in 1..15) {
                val ops = Operation.entries.filter { (mask and (1 shl it.ordinal)) != 0 }.toSet()
                val s = GameSettings(maxNumber = high, terms = terms, operations = ops)
                for (op in Operation.entries) {
                    val q = MathEngine.generate(s, random, op)
                    if (op !in ops) {
                        assertNull(q)
                        rejected++
                    } else {
                        val p = checkNotNull(q) { "No question for $high / $terms / $ops / $op" }
                        assertEquals(op, p.steps.first().operator)
                        verify(s, p)
                        valid++
                    }
                }
            }
        }
        assertEquals(1152, valid)
        assertEquals(1008, rejected)
        println("math scope: $valid valid first operators, $rejected excluded operators rejected")
    }

    @Test fun onlyChainsWithOneOrNoPositiveSolutionsCanUseOneExtraZero() {
        val random = Random(113)
        for (high in 3..10) for (terms in 2..5) for (op in listOf(Operation.ADD, Operation.SUBTRACT)) {
            val s = GameSettings(maxNumber = high, terms = terms, operations = setOf(op))
            val needed = if (op == Operation.ADD) terms else terms - 1
            val required = (needed - high).coerceAtLeast(0)
            val limited = high <= needed
            val answers = mutableSetOf<Int>()
            var extra = 0
            repeat(128) {
                val q = checkNotNull(MathEngine.generate(s, random))
                verify(s, q)
                answers += q.answer
                val zeros = q.steps.count { it.operand == 0 }
                assertTrue(q.expression, zeros == required || limited && zeros == required + 1)
                assertTrue(q.expression, q.steps.any { it.operand > 0 })
                if (zeros > required) extra++
            }
            if (limited) {
                val expected = if (op == Operation.ADD) setOf(high - 1, high) else setOf(0, 1)
                assertEquals(expected, answers)
                assertTrue("$s extra=$extra", extra in 15..70)
                val round = RoundProblemPlanner.plan(s, random)
                assertEquals(s.roundLength, round.size)
                assertEquals(expected, round.map { it.answer }.toSet())
                round.forEach { verify(s, it) }
            }
        }
    }

    @Test fun aSingleSpareUnitDoesNotForceAlmostEveryAdditionToTheUpperBound() {
        val random = Random(290)
        for (terms in 3..5) {
            val s = GameSettings(maxNumber = terms + 1, terms = terms, operations = setOf(Operation.ADD))
            val maxHits = List(256) { checkNotNull(MathEngine.generate(s, random)) }.count {
                verify(s, it)
                assertTrue(it.steps.all { step -> step.operand > 0 })
                it.answer == s.maxNumber
            }
            assertTrue("$s maxHits=$maxHits", maxHits in 90..166)
        }
    }

    @Test fun oldPositiveBoundsAreRespectedEvenWhenOnlyOneTupleFits() {
        val random = Random(17)
        for (op in Operation.entries) {
            val high = if (op == Operation.ADD || op == Operation.SUBTRACT) 15 else 243
            val s = GameSettings(minNumber = 3, maxNumber = high, terms = 5, operations = setOf(op))
            val q = checkNotNull(MathEngine.generate(s, random))
            verify(s, q)
            assertTrue(q.steps.all { it.operand == 3 })
            assertNull(MathEngine.generate(s.copy(maxNumber = high - 1), random))
            val mixed = s.copy(maxNumber = 100, operations = Operation.entries.toSet())
            repeat(20) { verify(mixed, checkNotNull(MathEngine.generate(mixed, random, op))) }
        }
    }

    @Test fun smallAndLargeProductsStayExactAndSignedProfilesStillWork() {
        val random = Random(712)
        for (op in listOf(Operation.MULTIPLY, Operation.DIVIDE)) {
            for (high in listOf(3, 4, 5, 10, 16, 31, 32, 100, 1000, 1_000_000)) for (terms in 2..5) {
                val s = GameSettings(maxNumber = high, terms = terms, operations = setOf(op),
                    allowNegative = true).normalized()
                var negatives = 0
                repeat(48) {
                    val q = checkNotNull(MathEngine.generate(s, random))
                    verify(s, q)
                    if (q.start < 0) negatives++
                    assertTrue(q.steps.all { it.operand >= 1 })
                    if (terms > 2) assertTrue(q.steps.any { it.operand > 1 })
                }
                assertTrue(negatives in 1..47)
            }
        }
    }

    // A battle that stays ready lets the production scheduler draw an entire sequence.
    private fun gameQuestions(s: GameSettings, count: Int): List<MathProblem> {
        val session = OrbitSession(object : OrbitGame {
            override val stage = 1
            override val status = ""
            override val summary = ""
            override val reward = "答题"
            override val result = OrbitResult.PLAYING
            override fun earn() = Unit
            override fun save(out: BattleWriter) = Unit
        }, BattleRandom(384L))
        return List(count) {
            assertTrue(session.open(s, 0))
            val prompt = checkNotNull(session.pending)
            val q = prompt.problem
            assertEquals(AttemptOutcome.CORRECT, session.answer(prompt, q.answer.toDouble(), 1))
            q
        }
    }

    @Test fun tinyTablesVaryAnswersEvenAfterSelectingForUsefulSteps() {
        for (terms in 3..5) for (op in Operation.entries) {
            val bounds: Iterable<Int> = when (op) {
                Operation.ADD, Operation.SUBTRACT -> 3..5
                else -> listOf(3, 4, 6, 8, 10, 12)
            }
            for (high in bounds) {
                val s = GameSettings(maxNumber = high, terms = terms, operations = setOf(op))
                val qs = gameQuestions(s, 96)
                qs.forEach { verify(s, it) }
                val answers = qs.map { it.answer }
                val triples = answers.windowed(3).count { it[0] == it[1] && it[1] == it[2] }
                if (high == 3 && op == Operation.DIVIDE) {
                    // A positive start no larger than three and at least one
                    // divisor > 1 can only yield one. Vary the facts instead.
                    assertEquals(setOf(1), answers.toSet())
                    assertEquals(setOf(2, 3), qs.map { it.start }.toSet())
                } else {
                    assertTrue(s.toString(), answers.distinct().size >= 2)
                    assertTrue("$s triples=$triples", triples < 10)
                }
            }
        }
    }

    @Test fun productsToTenKeepUsefulFactorsAndDoNotCollapseToEightOrOne() {
        val random = Random(104)
        for (op in listOf(Operation.MULTIPLY, Operation.DIVIDE)) for (terms in 3..5) {
            val s = GameSettings(maxNumber = 10, terms = terms, operations = setOf(op))
            val direct = List(192) { checkNotNull(MathEngine.generate(s, random)) }
            for (qs in listOf(direct, gameQuestions(s, direct.size))) {
                val histogram = qs.groupingBy { it.answer }.eachCount()
                val label = "$op terms=$terms ${if (qs === direct) "direct" else "game"} $histogram"
                var useful = 0
                for (q in qs) {
                    verify(s, q)
                    assertTrue(q.steps.all { it.operand > 0 })
                    assertTrue(q.steps.any { it.operand > 1 })
                    useful += q.steps.count { it.operand > 1 }
                }
                println("$label useful=$useful")
                assertTrue(label, histogram.size >= 4)
                assertTrue(label, histogram.values.max() * 3 <= qs.size * 2)
                assertTrue(label, useful * 3 >= qs.size * 4)
            }
        }
    }
}
