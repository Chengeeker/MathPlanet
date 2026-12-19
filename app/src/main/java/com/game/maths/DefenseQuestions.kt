package com.game.maths

import kotlin.random.Random

internal const val GARDEN_STANDARD_SUN = "跟随练习设置"
internal const val GARDEN_NO_CHALLENGE = "暂时无法出进阶题，可降低上限、减少数字个数或关闭进阶"

/** Read the current draft, including a preceding key that hasn't drawn a frame yet. */
internal fun DefenseQuestion.enterKey(key: String) {
    draft = when (key) {
        "清空" -> ""
        "⌫" -> draft.dropLast(1)
        else -> if (draft.length < AnswerExpression.MAX_LENGTH && key.length == 1 &&
            key[0] in "0123456789.+−×÷") draft + key else draft
    }
}

/** All seven games check each step of a saved calculation, including intermediate
 * results, choices and divisors from older versions that could fall below the minimum.
 * Switching keyboards or changing sound must not cost a child a valid unfinished answer. */
internal fun MathProblem.fitsPractice(scope: GameSettings): Boolean {
    val range = scope.minNumber..scope.maxNumber
    if (steps.size != scope.terms - 1 || start !in range || answer !in range ||
        choices.size != 4 || choices.distinct().size != 4 || answer !in choices ||
        choices.any { it !in range }) return false
    var value = start
    for (step in steps) {
        if (step.operator !in scope.operations || step.operand !in range) return false
        value = try {
            MathEngine.evaluate(value, listOf(step))
        } catch (_: IllegalArgumentException) {
            return false
        }
        if (value !in range) return false
    }
    return value == answer
}

private data class SunRule(val scope: GameSettings, val hint: String, val expands: Boolean) {
    fun advanced(problem: MathProblem, base: GameSettings): Boolean {
        if (!expands) return true
        val original = base.minNumber..base.maxNumber
        return problem.start !in original || problem.answer !in original ||
            problem.steps.any { it.operand !in original }
    }

    /** At 999,999 only 1,000,000 is new. Split a target in the extension into
     * positive summands or exact factors, then reverse for subtraction/division.
     * Keep this behind the regular draws, and never weaken either constraint. */
    fun boundaryProblem(base: GameSettings, random: Random): MathProblem? {
        if (!expands) return null
        val minimum = maxOf(1, scope.minNumber)
        for (op in scope.operations.shuffled(random)) {
            val product = op == Operation.MULTIPLY || op == Operation.DIVIDE
            // Prefer a multiple of 2 for each step so long chains avoid identity
            // operations even when the top of the expanded range is prime.
            val unit = if (product) (scope.terms - 1 downTo 0).map { 1 shl it }
                .first { scope.maxNumber / it > base.maxNumber / it } else 1
            val target = scope.maxNumber / unit * unit
            var rest = target
            val steps = mutableListOf<MathStep>()
            for (left in scope.terms - 1 downTo 1) {
                val n = if (product) {
                    listOf(2, 5, 10).filter { it >= minimum && rest % it == 0 && rest / it >= (1 shl left) }
                        .randomOrNull(random) ?: if (rest % 2 == 0) 2 else 1
                } else {
                    val upper = rest - minimum * left
                    if (upper < minimum) break
                    random.nextInt(minimum, upper + 1)
                }
                steps += MathStep(op, n)
                rest = if (product) rest / n else rest - n
            }
            if (steps.size != scope.terms - 1 || rest < minimum || steps.any { it.operand < minimum }) continue
            val reverse = op == Operation.SUBTRACT || op == Operation.DIVIDE
            val answer = if (reverse) rest else target
            val question = MathProblem(if (reverse) target else rest, steps.shuffled(random), answer,
                MathEngine.choices(answer, scope.minNumber, scope.maxNumber, random))
            if (question.fitsPractice(scope) && advanced(question, base)) return question
        }
        return null
    }
}

internal data class DefenseSunDraw(val problem: MathProblem, val hint: String?, val nextUsesRange: Boolean)

/** A large sun is always manual and worth 75. Only the opt-in challenge can change
 * the range OR the number of terms. A failed challenge must never pay for a plain task. */
internal fun GameSettings.drawDefenseSun(
    random: Random, large: Boolean, nextUsesRange: Boolean, pending: DefenseQuestion? = null
): DefenseSunDraw? {
    val base = normalized()
    val previous = pending?.problem
    if (!large || !base.gardenExtraChallenge) {
        val problem = previous?.takeIf { it.fitsPractice(base) } ?: MathEngine.generate(base, random) ?: return null
        return DefenseSunDraw(problem, if (large) GARDEN_STANDARD_SUN else null, nextUsesRange)
    }
    val limit = if (base.maxNumber < 10) minOf(10, base.maxNumber + 5)
        else minOf(1_000_000, base.maxNumber + maxOf(10, (base.maxNumber + 1) / 2))
    val expanded = if (limit > base.maxNumber) {
        val scope = base.copy(maxNumber = limit).normalized()
        val label = if (scope.minNumber == 0) "范围扩到 $limit 以内" else "范围扩到 ${scope.minNumber}～$limit"
        SunRule(scope, label, true)
    } else null
    val longer = if (base.terms < 5) SunRule(base.copy(terms = base.terms + 1),
        "多算一步（${base.terms + 1}个数）", false) else null
    // When replacing an already-open challenge, don't count it as another pickup.
    val replacing = pending?.challengeHint != null && pending.challengeHint != GARDEN_STANDARD_SUN
    val rangeFirst = if (replacing) !nextUsesRange else nextUsesRange
    val rules = if (rangeFirst) listOfNotNull(expanded, longer) else listOfNotNull(longer, expanded)
    if (previous != null) {
        rules.firstOrNull { previous.fitsPractice(it.scope) && it.advanced(previous, base) }?.let {
            return DefenseSunDraw(previous, it.hint, nextUsesRange)
        }
    }
    for (rule in rules) {
        val next = if (rules.size == 2) !rule.expands else nextUsesRange
        var tries = if (rule.expands) 12 else 1
        while (tries-- > 0) {
            val problem = MathEngine.generate(rule.scope, random) ?: break
            if (rule.advanced(problem, base)) {
                return DefenseSunDraw(problem, rule.hint, next)
            }
        }
        rule.boundaryProblem(base, random)?.let { return DefenseSunDraw(it, rule.hint, next) }
    }
    return null
}
