package com.game.maths

import androidx.compose.ui.geometry.Offset
import com.game.maths.ChessBeast.*
import kotlin.math.abs
import kotlin.math.sin

/** Integer ticks own all events. Interpolation never crosses an event that has not run,
 * even if a speed change left the simulation on an odd tick at double speed. */
internal fun chessFrame(ticks: Int, fast: Boolean, fraction: Float): Float {
    val tick = ticks % ChessFight.TICKS
    val until = when {
        tick < ChessFight.SWING -> ChessFight.SWING
        tick < ChessFight.IMPACT -> ChessFight.IMPACT
        tick < ChessFight.FALL -> ChessFight.FALL
        else -> ChessFight.TICKS
    }
    return tick + minOf(if (fast) 2 else 1, until - tick) * fraction.coerceIn(0f, .9999f)
}

internal fun chessEase(frame: Float, start: Float, end: Float): Float {
    val p = ((frame - start) / (end - start)).coerceIn(0f, 1f)
    return p * p * (3 - 2 * p)
}

internal val ChessPiece.diameter get() = if (beast.royal) .91f else if (stars > 1) .85f else .78f

/** Motions in the little wooden figure's own coordinates. Positive x faces its opponent. */
internal class ChessPose(
    val load: Float = 0f, val action: Float = 0f, val recoil: Float = 0f, val fall: Float = 0f,
    val aim: Float = 0f, val carry: Float = 1f, val wing: Float = 0f
) {
    val handX get() = 19f + 21f * action - 10f * load - 9f * recoil - 8f * fall
    val handY get() = 21f - 16f * action + 5f * load - 11f * recoil + 7f * fall + aim * 10f
    val nut get() = Offset(handX + 3f, handY + 2.5f)
}

internal class ChessExchange(private val fight: ChessFight, val beat: ChessBeat) {
    private val primary = IntArray(12) { slot ->
        beat.strikes.firstOrNull { it.from == slot && it.attack }?.to ?: -1
    }
    private val contact = BooleanArray(12) { slot ->
        val to = primary[slot]
        to >= 0 && chessFront(slot) && chessFront(to) && chessRow(slot) == chessRow(to) &&
            when (fight.pieces[slot]?.beast) {
                BEAR, RAM, BOAR, CRAB, GOLEM -> true
                else -> false
            }
    }
    private val hurt = BooleanArray(12) { slot ->
        beat.before[slot] > beat.after[slot] || beat.strikes.any { !it.healing && it.to == slot }
    }
    val healed = BooleanArray(12) { slot -> beat.strikes.any { it.healing && it.to == slot } }
    val reflected = BooleanArray(12) { slot -> beat.strikes.any { it.reflected && it.to == slot } }
    val dying = BooleanArray(12) { beat.before[it] > 0 && beat.after[it] == 0 }
    private val reach = FloatArray(12) { slot ->
        when (fight.pieces[slot]?.beast) {
            BEAR, GOLEM, CRAB -> .49f
            RAM -> .45f
            else -> .38f
        } * (fight.pieces[slot]?.diameter ?: 0f)
    }

    fun touches(from: Int, to: Int) = contact[from] && primary[from] == to
    fun struck(slot: Int) = hurt[slot]
    fun pose(slot: Int, tick: Float): ChessPose {
        val beast = checkNotNull(fight.pieces[slot]).beast
        val melee = contact[slot]
        val heavy = beast == RAM || beast == GOLEM || beast == BOAR
        val flying = beast == BAT || beast == KITE || beast == DRAGON
        val hit = ChessFight.IMPACT.toFloat()
        val charge = chessEase(tick, if (heavy) 0f else .6f, 4f) *
            (1f - chessEase(tick, 4f, if (melee) 7.3f else RELEASE))
        val action = if (melee) chessEase(tick, if (heavy) 5.7f else 6.9f, hit - .3f) *
            (1f - chessEase(tick, hit + .25f, hit + 3.2f))
        // A projectile user's follow-through has to plant by contact. The
        // attacking paw targets the shoulder of this planted figure, not
        // a shoulder still travelling forward with the throw.
        else chessEase(tick, 4f, RELEASE) * (1f - chessEase(tick, RELEASE + .5f, hit))
        val recoil = if (!hurt[slot]) 0f else chessEase(tick, hit, hit + 1.35f) *
            (1f - chessEase(tick, hit + 1.65f, hit + 5f))
        val fall = if (dying[slot]) chessEase(tick, hit + .65f, ChessFight.FALL + .6f) else 0f
        val aim = (chessRow(primary[slot]) - chessRow(slot)).coerceIn(-1, 1) * action
        val carry = if (beast == SQUIRREL && tick >= RELEASE) chessEase(tick, 14f, 17f) else 1f
        val wing = if (flying) sin(tick * .96f) * (charge + action) else 0f
        return ChessPose(charge, action, recoil, fall, aim, carry, wing)
    }

    /** Front-line opponents meet claw to claw. A single charger stops at the defender's
     * shoulder. Rear pieces keep their line and send a visible skill across the board. */
    fun center(grid: ChessGrid, slot: Int, tick: Float, pose: ChessPose): Offset {
        val piece = checkNotNull(fight.pieces[slot])
        val u = grid.unit
        val origin = grid.at(slot)
        val sign = if (slot < 6) 1f else -1f
        val attack = if (contact[slot]) {
            val to = primary[slot]
            val shared = touches(to, slot)
            val gap = abs(grid.x(slot) - grid.x(to))
            val distance = if (shared) gap * .5f - u * reach[slot]
            else gap - u * (reach[slot] + shoulder(to))
            val step = chessEase(tick, 4.7f, ChessFight.IMPACT.toFloat()) *
                (1f - chessEase(tick, ChessFight.IMPACT + .3f, 16.6f))
            distance.coerceAtLeast(0f) * step
        } else u * pose.action * .085f
        val lift = when {
            contact[slot] -> .092f * sin(3.141593f * chessEase(tick, 4.8f, ChessFight.IMPACT.toFloat())) +
                .046f * sin(3.141593f * chessEase(tick, 10.4f, 16.3f))
            piece.beast == KITE || piece.beast == BAT -> .113f * pose.action
            else -> .05f * pose.action
        }
        val x = attack - (.056f * pose.load + .094f * pose.recoil + .046f * pose.fall) * u
        val y = (-.035f - lift + .025f * pose.load - .042f * pose.recoil + .099f * pose.fall) * u
        return Offset(origin.x + x * sign, maxOf(origin.y + y, u * piece.diameter * .5f))
    }

    private fun shoulder(slot: Int) = checkNotNull(fight.pieces[slot]).diameter * .33f

    /** The nut leaves exactly the painted hand. Other shots originate at a beak,
     * horn, forepaw or gem. Neither endpoint drifts with the follow-through. */
    fun launch(grid: ChessGrid, strike: ChessStrike, frame: Float = RELEASE): Offset {
        val i = strike.from
        val caster = checkNotNull(fight.pieces[i])
        val hand = pose(i, frame)
        val start = center(grid, i, frame, hand)
        val local = when (caster.beast) {
            SQUIRREL -> hand.nut
            DEER -> if (strike.healing) Offset(-26f, -42f) else Offset(26f, -42f)
            KITE, DRAGON -> Offset(26f, 7f)
            WHALE -> Offset(40f, 11f)
            CRAB -> Offset(44f, -15f)
            JELLY -> Offset(32f, -27f)
            BAT -> Offset(16f, 9f)
            RAM, BOAR -> Offset(37f, -5f)
            FOX, CAT -> Offset(32f, -12f)
            SEAL -> Offset(31f, 13f)
            GOLEM -> Offset(46f, 0f)
            BEAR -> Offset(hand.handX, hand.handY)
        }
        return start + Offset(if (i < 6) local.x else -local.x, local.y) * (caster.diameter * .01f * grid.unit)
    }

    fun impact(grid: ChessGrid, i: Int): Offset {
        val tick = ChessFight.IMPACT.toFloat()
        val p = center(grid, i, tick, pose(i, tick))
        val side = if (i < 6) 1f else -1f
        // A counter-shot lands high on a charging piece. Its extended fist is
        // already touching its opponent, so targeting the fist would reverse
        // the missile and put both hit effects on top of the defender.
        if (contact[i] && !touches(primary[i], i)) {
            return p + Offset(.087f * side, -.24f) * grid.unit
        }
        return p + Offset(side * (if (contact[i]) reach[i] else shoulder(i)), .03f) * grid.unit
    }

    companion object {
        const val RELEASE = 6f
    }
}
