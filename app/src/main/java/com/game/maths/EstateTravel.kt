package com.game.maths

import androidx.compose.ui.geometry.Offset
import kotlin.math.sin

/** Keep a whole stop in the viewport. Leave a hand-scrolled map alone while it is already visible. */
internal fun estateReveal(position: Int, first: Int, last: Int, viewport: Int): Int = when {
    first < position -> first
    last > position + viewport -> (last - viewport).coerceAtMost(first)
    else -> position
}

internal fun estateEase(t: Float, start: Float, end: Float): Float {
    val q = ((t - start) / (end - start)).coerceIn(0f, 1f)
    return q * q * (3f - 2f * q)
}

internal fun estateFraction(timer: Int, ticks: Int, subTick: Float) =
    (1f - (timer - subTick.coerceIn(0f, 1f)) / ticks).coerceIn(0f, 1f)

/** A step is a complete footfall, in either speed. Positions for the moving pawn,
 * neighbours making room, scenery and the route ticket all sample this same clock. */
internal class EstateTravel(
    val positions: List<Int>, val active: Int, val completed: Int, private val remaining: Int,
    private val timer: Int, private val ticks: Int
) {
    val walking = remaining > 0
    val from = positions[active]
    private val to = (from + 1) % ESTATE_STOPS
    private val next = if (!walking) positions else positions.toMutableList().apply { this[active] = to }
    private val source = Array(positions.size) { seat(positions, it) }
    private val destination = if (!walking) source else Array(positions.size) { seat(next, it) }
    private val stepDirection = direction(from)
    private val faceIn = if (completed == 0) Offset.Zero else (direction(from - 1) + stepDirection) * .5f
    private val faceOut = if (remaining == 1) stepDirection else (direction(to) + stepDirection) * .5f

    fun fraction(subTick: Float) = if (!walking) 0f else estateFraction(timer, ticks, subTick)

    fun movesShop(index: Int) = walking && (index == from || index == to)

    /** The left-hand shop remains identifiable when the owner and a visitor
     * stop together. Both the storefront and the customers move to make room. */
    fun shopShift(index: Int, t: Float): Float {
        val a = shiftFor(positions.count { it == index })
        if (!movesShop(index)) return a
        val b = shiftFor(next.count { it == index })
        return a + (b - a) * estateEase(t, 0f, 1f)
    }

    /** Interpolate both ends of the stack, including the non-moving players.
     * Every step's end pose is exactly the next step's start pose, even at the station. */
    fun place(player: Int, dx: Float, dy: Float, t: Float): EstatePlace {
        val a = source[player]
        val b = destination[player]
        val u = minOf(dx, dy)
        val start = center(positions[player], dx, dy) + a.offset * u
        val end = center(next[player], dx, dy) + b.offset * u
        val mix = if (player == active) {
            val startAt = if (completed == 0) .11f else 0f
            estateEase(t, startAt, 1f)
        } else estateEase(t, 0f, 1f)
        return EstatePlace(start + (end - start) * mix, (a.radius + (b.radius - a.radius) * mix) * u)
    }

    fun pace(t: Float): EstatePace {
        val liftOff = if (completed == 0) .12f else .04f
        val arc = ((t - liftOff) / (1f - liftOff)).coerceIn(0f, 1f)
        val spring = if (arc <= 0f || arc >= 1f) 0f else sin(3.141593f * arc)
        val load = if (completed == 0) estateEase(t, 0f, .13f) else 1f
        val squash = load * (1f - estateEase(t, liftOff, .4f)) + estateEase(t, .84f, 1f)
        val heading = faceIn + (stepDirection - faceIn) * estateEase(t, 0f, .38f) +
            (faceOut - stepDirection) * estateEase(t, .71f, 1f)
        val stride = spring * if (completed % 2 == 0) 1f else -1f
        return EstatePace(heading, stride, squash, spring)
    }

    fun landing(t: Float): EstatePace {
        val recover = 1f - estateEase(t, 0f, .28f)
        val salute = estateEase(t, .1f, .33f) * (1f - estateEase(t, .37f, .79f))
        return EstatePace(direction(from - 1) * (1f - estateEase(t, .02f, .35f)),
            squash = recover, wave = salute)
    }

    companion object {
        private fun shiftFor(count: Int) = when (count) {
            0 -> 0f
            1 -> 1f
            else -> 1.5f
        }

        fun center(index: Int, dx: Float, dy: Float) =
            estateRing[index].let { Offset((it.x + .50f) * dx, (it.y + .37f) * dy) }

        private fun direction(i: Int): Offset {
            val a = estateRing[(i + ESTATE_STOPS) % ESTATE_STOPS]
            val b = estateRing[(i + 1) % ESTATE_STOPS]
            return Offset((b.x - a.x).toFloat(), (b.y - a.y).toFloat())
        }

        private fun seat(positions: List<Int>, i: Int): EstatePlace {
            var slot = 0
            var count = 0
            for (j in positions.indices) if (positions[j] == positions[i]) {
                count++
                if (j < i) slot++
            }
            if (count == 1) return EstatePlace(Offset(.178f, 0f), .295f)
            val x = when {
                count == 3 && slot == 2 -> .163f
                slot % 2 == 0 -> .012f
                else -> .314f
            }
            val y = if (count == 2) 0f else if (slot < 2) -.154f else .154f
            return EstatePlace(Offset(x, y), .15f)
        }
    }
}

internal class EstatePlace(val offset: Offset, val radius: Float)
internal data class EstatePace(
    val facing: Offset = Offset.Zero, val stride: Float = 0f, val squash: Float = 0f,
    val airborne: Float = 0f, val wave: Float = 0f
)
