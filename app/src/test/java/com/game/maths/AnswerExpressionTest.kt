package com.game.maths

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnswerExpressionTest {
    @Test fun evaluatesOperatorsDecimalsAndFractions() {
        assertEquals(14.0, AnswerExpression.evaluate("2+3×4")!!, 1e-9)
        assertEquals(0.5, AnswerExpression.evaluate("1÷2")!!, 1e-9)
        assertEquals(2.0, AnswerExpression.evaluate("1.25+0.75")!!, 1e-9)
        assertEquals(-3.0, AnswerExpression.evaluate("−1−2")!!, 1e-9)
    }

    @Test fun rejectsIncompleteAndNonFiniteExpressions() {
        assertNull(AnswerExpression.evaluate(""))
        assertNull(AnswerExpression.evaluate("1+"))
        assertNull(AnswerExpression.evaluate("1÷0"))
        assertNull(AnswerExpression.evaluate("1..2"))
        assertNull(AnswerExpression.evaluate("1+2x"))
    }
}
