package com.game.maths

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

enum class Operation(val symbol: String, val spoken: String) {
    ADD("+", "加"),
    SUBTRACT("−", "减"),
    MULTIPLY("×", "乘"),
    DIVIDE("÷", "除以")
}

enum class AnswerMode(val label: String) {
    MULTIPLE_CHOICE("四选一"), NUMERIC_INPUT("数字填空");

    companion object {
        fun fromStored(raw: String?): AnswerMode = entries.firstOrNull { it.name == raw } ?: MULTIPLE_CHOICE
    }
}

internal object AnswerExpression {
    const val MAX_LENGTH = 32

    fun evaluate(source: String): Double? {
        if (source.isEmpty() || source.length > MAX_LENGTH) return null
        val normalized = source.replace('−', '-').replace('×', '*').replace('÷', '/')
        return Parser(normalized).parse()
    }

    private class Parser(private val source: String) {
        private var position = 0

        fun parse(): Double? {
            val result = expression() ?: return null
            return result.takeIf { position == source.length && it.isFinite() }
        }

        private fun expression(): Double? {
            var value = term() ?: return null
            while (position < source.length && source[position] in "+-") {
                val operation = source[position++]
                val next = term() ?: return null
                value = (if (operation == '+') value + next else value - next)
                if (!value.isFinite()) return null
            }
            return value
        }

        private fun term(): Double? {
            var value = factor() ?: return null
            while (position < source.length && source[position] in "*/") {
                val operation = source[position++]
                val next = factor() ?: return null
                if (operation == '/' && next == 0.0) return null
                value = if (operation == '*') value * next else value / next
                if (!value.isFinite()) return null
            }
            return value
        }

        private fun factor(): Double? {
            if (position >= source.length) return null
            if (source[position] == '+' || source[position] == '-') {
                val negative = source[position++] == '-'
                val value = factor() ?: return null
                return if (negative) -value else value
            }
            val start = position
            var digits = 0
            while (position < source.length && source[position].isDigit()) {
                position++
                digits++
            }
            if (position < source.length && source[position] == '.') {
                position++
                while (position < source.length && source[position].isDigit()) {
                    position++
                    digits++
                }
            }
            if (digits == 0) return null
            return source.substring(start, position).toDoubleOrNull()
        }
    }
}

data class GameSettings(
    val minNumber: Int = 0,
    val maxNumber: Int = 10,
    val terms: Int = 2,
    val operations: Set<Operation> = setOf(Operation.ADD, Operation.SUBTRACT),
    val voiceEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val musicVolume: Float = MusicVolumePolicy.defaultVolume,
    val hapticsEnabled: Boolean = true,
    val roundLength: Int = 10,
    val answerMode: AnswerMode = AnswerMode.MULTIPLE_CHOICE,
    val allowNegative: Boolean = false,
    val voicePlaybackMode: VoicePlaybackMode = VoicePlaybackMode.DIRECT_PCM,
    val pinyinEnabled: Boolean = false,
    val gardenExtraChallenge: Boolean = false
) {
    fun normalized(): GameSettings {
        val maximum = maxNumber.coerceIn(3, 1_000_000)
        val minimum = if (allowNegative) -maximum else minNumber.coerceIn(0, maximum - 3)
        return copy(
            minNumber = minimum,
            maxNumber = maximum,
            terms = terms.coerceIn(2, 5),
            operations = operations.ifEmpty { setOf(Operation.ADD) },
            musicVolume = musicVolume.coerceIn(0f, 1f),
            roundLength = roundLength.coerceIn(5, 20)
        )
    }
}

data class MathStep(val operator: Operation, val operand: Int)

data class MathProblem(
    val start: Int,
    val steps: List<MathStep>,
    val answer: Int,
    val choices: List<Int>
) {
    val expression: String
        get() {
            var result = start.toString()
            for ((index, step) in steps.withIndex()) {
                if (index > 0 && (step.operator == Operation.MULTIPLY || step.operator == Operation.DIVIDE)) {
                    result = "($result)"
                }
                result += " " + step.operator.symbol + " " + step.operand
            }
            return result + " = ?"
        }

    val explanation: String
        get() = MathTeachingSteps.explain(this)

    val spoken: String
        get() = expression.replace("+", " 加 ")
            .replace("−", " 减 ")
            .replace("×", " 乘以 ")
            .replace("÷", " 除以 ")
            .replace("(", "左括号").replace(")", "右括号")
            .replace("=", "等于多少")
            .replace("?", "？")
}

object MathEngine {
    fun generate(
        settings: GameSettings,
        random: Random = Random.Default,
        preferredFirstOperation: Operation? = null
    ): MathProblem? {
        val s = settings.normalized()
        if (preferredFirstOperation != null && preferredFirstOperation !in s.operations) return null
        // Keep the default addition/subtraction stream intact. For one-step mixed
        // practice the operation is known before picking a suitable factor pair.
        val first = preferredFirstOperation ?: s.operations.singleOrNull() ?:
            if (s.terms == 2 && s.minNumber <= 0 &&
                (Operation.MULTIPLY in s.operations || Operation.DIVIDE in s.operations))
                s.operations.random(random) else null
        if (first != null && (s.terms == 2 || s.operations.size == 1)) {
            if (first == Operation.MULTIPLY || first == Operation.DIVIDE) {
                return productProblem(s, first, random)
            }
            val needed = if (first == Operation.ADD) s.terms else s.terms - 1
            if (s.minNumber == 0 && s.maxNumber <= needed) return smallSum(s, first, random)
            if (s.minNumber > 0 || (s.minNumber == 0 && s.terms > 2)) return sumProblem(s, first, random)
        }
        // Bounded retries prevent an impossible narrow range from hanging the app.
        repeat(450) {
            // Avoid 0 + N or 0 × N in standard arithmetic practice.
            val start = randomInt(random, s.minNumber, s.maxNumber)
                .let { if (it == 0) 1 else it }
            var current = start
            val steps = mutableListOf<MathStep>()
            for (index in 1 until s.terms) {
                val operations = if (index == 1 && first != null) listOf(first)
                    else s.operations.shuffled(random)
                val candidates = operations.mapNotNull {
                    op -> makeStep(op, current, s.minNumber, s.maxNumber, random)
                }
                if (candidates.isEmpty()) break
                val (step, newValue) = candidates[random.nextInt(candidates.size)]
                steps += step
                current = newValue
            }
            if (steps.size != s.terms - 1) return@repeat
            val choices = choices(current, s.minNumber, s.maxNumber, random)
            if (choices.size < 4) return@repeat
            return MathProblem(start, steps, current, choices)
        }
        return null
    }

    /** Only at the limit where even all ones fill or exceed the range. Using
     * exactly the missing zeros would always give the maximum sum or zero
     * difference. Occasionally trade one more unit for a second answer. */
    private fun smallSum(s: GameSettings, op: Operation, random: Random): MathProblem {
        val add = op == Operation.ADD
        val start = if (add) 1 else s.maxNumber
        val spare = if (random.nextInt(3) == 0) 1 else 0
        val ones = s.maxNumber - spare - if (add) 1 else 0
        val steps = List(s.terms - 1) { MathStep(op, if (it < ones) 1 else 0) }.shuffled(random)
        val answer = if (add) s.maxNumber - spare else spare
        return MathProblem(start, steps, answer, choices(answer, 0, s.maxNumber, random))
    }

    /** Choose a chain's answer before splitting it. Drawing every addend from
     * the remaining budget would hit 6 in 31/32 five-number sums up to 6.
     * Build back from the answer, reserving room for every remaining step. */
    private fun sumProblem(s: GameSettings, op: Operation, random: Random): MathProblem? {
        val add = op == Operation.ADD
        val minimum = maxOf(1, s.minNumber)
        val reserved = (s.terms - 1) * minimum
        val low = if (add) minimum + reserved else s.minNumber
        val high = if (add) s.maxNumber else s.maxNumber - reserved
        if (low > high) return null
        val answer = randomInt(random, low, high)
        var start = answer
        val steps = List(s.terms - 1) { i ->
            val room = if (add) start - minimum else s.maxNumber - start
            val operand = randomInt(random, minimum, room - (s.terms - 2 - i) * minimum)
            start += if (add) -operand else operand
            MathStep(op, operand)
        }.shuffled(random)
        return MathProblem(start, steps, answer, choices(answer, s.minNumber, s.maxNumber, random))
    }

    private fun factorCapacity(limit: Int, minimum: Int, slots: Int): Int {
        var count = 0
        var budget = limit
        while (count < slots && budget >= minimum) {
            count++
            budget /= minimum
        }
        return count
    }

    /** Sample factors first so a large random start cannot force every step to
     * be ×1. Reading the same product backwards guarantees exact divisions. */
    private fun productProblem(s: GameSettings, op: Operation, random: Random): MathProblem? {
        val minimum = maxOf(2, s.minNumber)
        var count = factorCapacity(s.maxNumber, minimum, s.terms)
        if (count < s.terms && s.minNumber > 1) return null
        // Below 2^(terms+1), a full chain of factors >= 2 has at most two
        // products (all twos, or one three). Avoid teaching a fixed answer.
        val narrow = s.terms > 2 && s.minNumber <= 1 && s.maxNumber < (2 shl s.terms)
        val quotient = if (narrow && op == Operation.DIVIDE) {
            // Reserve at least one real division, and at most two fewer than
            // the maximum possible. Prefer smaller quotients on long chains
            // so the remaining budget can buy an extra useful divisor.
            val upper = s.maxNumber shr maxOf(1, count - 2)
            randomInt(random, 1, if (random.nextBoolean()) minOf(2, upper) else upper)
        } else null
        var budget = s.maxNumber / (quotient ?: 1)
        if (quotient != null) {
            count = factorCapacity(budget, minimum, s.terms - 1)
        } else if (s.minNumber <= 1 && count > 1) {
            val onlyTwos = s.maxNumber / (1 shl (count - 1)) == 2
            val allowOne = when {
                s.terms == 2 -> random.nextInt(if (onlyTwos) 2 else 8) == 0
                onlyTwos -> random.nextInt(4) != 0
                narrow -> random.nextInt(3) == 0
                else -> false
            }
            if (allowOne) count--
        }
        val factors = MutableList(if (quotient == null) s.terms else s.terms - 1) { 1 }
        for (i in 0 until count) {
            // Leave space for a partner of comparable size as well as all
            // remaining factors. Products stay within the bound at each step.
            var cap = budget
            if (i + 1 < count) {
                repeat(count - i - 2) { cap /= minimum }
                cap = sqrt(cap.toDouble()).toInt()
            }
            factors[i] = randomInt(random, minimum, cap)
            budget /= factors[i]
        }
        factors.shuffle(random)
        if (quotient != null) {
            factors.add(0, quotient)
        } else if (s.terms > 2 && count < s.terms && (count == 1 || random.nextInt(4) != 0)) {
            // Start at one instead of leaving another multiplication idle.
            factors[factors.indexOf(1)] = factors[0]
            factors[0] = 1
        }
        val base = if (s.allowNegative && random.nextBoolean()) -factors.first() else factors.first()
        val steps = factors.drop(1).map { MathStep(op, it) }
        val product = steps.fold(base) { value, step -> value * step.operand }
        val start = if (op == Operation.DIVIDE) product else base
        val answer = if (op == Operation.DIVIDE) base else product
        return MathProblem(start, steps, answer, choices(answer, s.minNumber, s.maxNumber, random))
    }

    fun evaluate(start: Int, steps: List<MathStep>): Int {
        var result = start.toLong()
        for (step in steps) {
            val n = step.operand.toLong()
            result = when (step.operator) {
                Operation.ADD -> result + n
                Operation.SUBTRACT -> result - n
                Operation.MULTIPLY -> result * n
                Operation.DIVIDE -> {
                    require(n != 0L && result % n == 0L) { "Non-integer division" }
                    result / n
                }
            }
        }
        require(result in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong())
        return result.toInt()
    }

    private fun randomInt(random: Random, low: Int, high: Int): Int {
        if (high <= low) return low
        return random.nextInt(low, high + 1)
    }

    private fun makeStep(
        op: Operation, current: Int, low: Int, high: Int, random: Random
    ): Pair<MathStep, Int>? {
        val operand: Int
        val result: Int
        when (op) {
            Operation.ADD -> {
                val positiveMinimum = maxOf(1, low)
                if (positiveMinimum > high - current) return null
                operand = randomInt(random, positiveMinimum, min(high, high - current))
                result = current + operand
            }
            Operation.SUBTRACT -> {
                val positiveMinimum = maxOf(1, low)
                if (positiveMinimum > current - low) return null
                operand = randomInt(random, positiveMinimum, min(high, current - low))
                result = current - operand
            }
            Operation.MULTIPLY -> {
                if (current == 0) return null
                val maximum = min(high, high / abs(current))
                val minimum = maxOf(1, low)
                if (maximum < minimum) return null
                // Multiplying by 0/1 teaches little. Prefer 2+ when feasible.
                val preferredMinimum = if (maximum >= maxOf(2, minimum)) maxOf(2, minimum) else minimum
                operand = randomInt(random, preferredMinimum, maximum)
                result = (current.toLong() * operand).toInt()
            }
            Operation.DIVIDE -> {
                // Division is exact. Avoid dividing by zero or producing decimals.
                if (current == 0) return null
                val lower = maxOf(1, low)
                val upper = high
                if (upper < lower) return null
                val divisors = mutableListOf<Int>()
                // For large ranges, test candidate divisors up to sqrt and their complements.
                val magnitude = abs(current)
                var d = 1
                while (d.toLong() * d <= magnitude) {
                    if (magnitude % d == 0) {
                        val other = magnitude / d
                        if (d in lower..upper && current / d in low..high) divisors += d
                        if (other != d && other in lower..upper && current / other in low..high) divisors += other
                    }
                    d++
                }
                if (divisors.isEmpty()) return null
                val meaningful = divisors.filter { it > 1 }
                operand = (if (meaningful.isNotEmpty() && random.nextInt(5) != 0) meaningful else divisors).random(random)
                result = current / operand
            }
        }
        if (result !in low..high) return null
        return MathStep(op, operand) to result
    }

    private fun divisorCandidatesForZero(low: Int, high: Int, random: Random): List<Int> =
        if (high < low) emptyList() else List(min(12, high - low + 1)) { randomInt(random, low, high) }

    internal fun choices(answer: Int, low: Int, high: Int, random: Random): List<Int> {
        val result = linkedSetOf(answer)
        var distance = 1
        while (result.size < 4 && distance <= high - low) {
            val offsets = listOf(-distance, distance).shuffled(random)
            for (offset in offsets) {
                val candidate = answer.toLong() + offset
                if (candidate in low.toLong()..high.toLong()) result += candidate.toInt()
                if (result.size == 4) break
            }
            distance++
        }
        return result.shuffled(random)
    }
}
