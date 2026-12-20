package com.game.maths

import androidx.compose.ui.geometry.Offset
import com.game.maths.SiegeCard.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

internal const val SIEGE_TOUCH_TICKS = 2
internal const val SIEGE_FLIGHT_TICKS = 6
internal const val SIEGE_TURRET_TICKS = 5

internal val SiegeCard.flightTicks get() = if (antiair) SIEGE_FLIGHT_TICKS else SIEGE_TOUCH_TICKS
internal val SiegeCard.walker get() = this == GUARD || this == BOW || this == PACK || this == BLADE || this == MEDIC

/** Transient joints and aim, deliberately outside the save format and never used
 * for damage or targeting. A resumed actor starts on its actual square. */
internal class SiegeTrack(var previousX: Int, var facing: Int) {
    var moving = false
    var halted = -20
    var target = 0
    var targetX = -1
    var swingTarget = 0
    var swingX = -1
    var strikeFacing = facing
    var aimLead = 99f
    var wound = 0
    var hitDirection = -facing
    var pushedAt = -20
    var pushedBy = 0
    var rowFrom = 0f
    var rowTo = 0f

    fun moved(from: Int, to: Int, tick: Int) {
        previousX = from
        if (moving && from == to) halted = tick
        moving = from != to
    }

    fun aim(actor: SiegeFighter, opponent: SiegeFighter?, tower: Int, tick: Int) {
        targetX = opponent?.x ?: tower
        target = opponent?.id ?: 0
        facing = when {
            targetX > actor.x -> 1
            targetX < actor.x -> -1
            else -> actor.sign
        }
        val gap = (abs(targetX - actor.x) - actor.card.reach).coerceAtLeast(0)
        val closing = actor.card.pace + if (opponent != null && opponent.motion.moving) opponent.card.pace else 0
        aimLead = maxOf(gap.toFloat() / closing.coerceAtLeast(1), (actor.ready - tick).toFloat())
    }

    fun release() {
        swingTarget = target
        swingX = targetX
        strikeFacing = facing
    }
}

internal fun siegeEase(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Spread nearby fighters in depth, never along the logical road. The order
 * is stable through overtakes. With three squadmates the middle one stays put.
 * Ease back into formation when a neighbour falls, instead of jumping rows. */
internal fun siegeRows(units: List<SiegeFighter>) {
    fun rank(f: SiegeFighter) = when {
        f.card.flying -> 0
        f.card.antiair -> 1
        f.card == HOUND || f.card == RAM -> 3
        else -> 2
    }
    for (actor in units) {
        val row = rank(actor)
        var spread = 0f
        var weight = 0f
        for (other in units) {
            if (actor === other || actor.lane != other.lane) continue
            val gap = abs(actor.x - other.x)
            if (gap >= 135) continue
            val influence = siegeEase((135 - gap) / 98f)
            val above = row < rank(other) || row == rank(other) && actor.id < other.id
            spread += if (above) -influence else influence
            weight += influence
        }
        val target = if (actor.card.flying) -.20f + .065f * spread / maxOf(weight, 1f)
            else .025f + .195f * spread / maxOf(weight, 1f)
        val track = actor.motion
        track.rowFrom = track.rowTo
        track.rowTo += (target - track.rowTo).coerceIn(-.051f, .051f)
    }
}

/** Interpolate between two committed tick positions, including fractional
 * terrain speeds. A gust throws a stunned unit separately from its walk. */
internal fun SiegeFighter.roadX(tick: Int, fraction: Float): Float {
    val pushAge = tick - motion.pushedAt + fraction
    if (pushAge in 0f..4f && motion.pushedBy > 0) {
        val left = 1f - pushAge * .25f
        return x - motion.pushedBy * left * left
    }
    return x + (motion.previousX - x) * (1f - fraction.coerceIn(0f, 1f))
}

/** One cycle covers two steps. While planted the sole moves back by exactly
 * the distance the centre advanced. Only the returning boot lifts and rolls.
 * Coordinates live in the painter's 100-unit frame, sole at y=43. */
internal data class SiegeFoot(val x: Float, val lift: Float, val roll: Float, val swing: Float)

internal fun siegeFoot(travel: Float, cycle: Float, high: Float, near: Boolean): SiegeFoot {
    val raw = travel / cycle + if (near) 0f else .5f
    val phase = raw - floor(raw)
    val t = ((phase - .52f) / .48f).coerceIn(0f, 1f)
    val arch = 4f * t * (1f - t)
    return SiegeFoot(
        x = (.26f - phase + siegeEase(t)) * cycle,
        lift = high * arch * arch,
        roll = 21f * arch * (1f - 2.35f * t),
        swing = arch
    )
}

internal data class SiegeGait(val near: SiegeFoot, val far: SiegeFoot, val swing: Float, val bob: Float)

internal fun siegeGait(card: SiegeCard, travel: Float, settle: Float): SiegeGait {
    val cycle = when (card) { GUARD -> 64f; PACK -> 78f; BLADE -> 76f; else -> 70f }
    val high = when (card) { GUARD -> 9f; PACK -> 15f; BLADE -> 13f; else -> 11f }
    val rest = siegeEase(settle)
    fun foot(near: Boolean): SiegeFoot {
        val f = siegeFoot(travel, cycle, high, near)
        if (rest <= 0f) return f
        val open = if (near) 11f else -11f
        return SiegeFoot(f.x + (open - f.x) * rest, f.lift * (1f - rest),
            f.roll * (1f - rest), f.swing * (1f - rest))
    }
    val near = foot(true)
    val far = foot(false)
    val swing = (near.x - far.x - 22f * rest) / (cycle * .52f)
    val bob = (near.swing + far.swing) * if (card == GUARD) 3.1f else 4.8f
    return SiegeGait(near, far, swing, bob)
}

/** Forward knee solution for a short thigh and shin. Full extension is
 * clamped before taking the square root, including stagger and crouch. */
internal fun siegeKnee(hip: Offset, ankle: Offset, length: Float): Offset {
    val half = (ankle - hip) * .5f
    val bend = sqrt((length * length - half.getDistanceSquared()).coerceAtLeast(0f))
    return hip + half + Offset(half.y, -half.x) * (bend / half.getDistance().coerceAtLeast(.01f))
}

internal data class SiegeSwing(
    val load: Float, val release: Float, val drive: Float, val contact: Float, val stagger: Float
)

/** The existing impact deadlines are authoritative. The bowstring and drum
 * release on launch. A shield, wheel or blade makes contact two ticks later. */
internal fun SiegeFighter.swing(tick: Int, fraction: Float): SiegeSwing {
    val age = tick - strike + fraction
    val hit = age - card.flightTicks
    val dazed = stun > tick
    val strikeLength = if (card.antiair) 5f else 7f
    val wind = if (dazed || age < strikeLength) 0f else
        siegeEase(1f - (motion.aimLead - fraction).coerceAtLeast(0f) / (if (card.antiair) 6f else 4f))
    val release = if (age < 0f) 0f else 1f - siegeEase(age / 3.8f)
    val drive = if (card.antiair || age < 0f || dazed) 0f else
        siegeEase(age / SIEGE_TOUCH_TICKS) * (1f - siegeEase((hit - .36f) / 4.65f))
    val contact = if (hit < 0f) 0f else 1f - siegeEase(hit / 3.7f)
    val sinceHurt = tick - hurt + fraction
    val stagger = if (sinceHurt < 0f) 0f else 1f - siegeEase(sinceHurt / 5f)
    // Preserve the drawn-back arm on the first melee frame, with no pop at release.
    return SiegeSwing(if (!card.antiair && age in 0f..2f && !dazed) 1f - drive else wind,
        release, drive, contact, stagger)
}

internal data class SiegePose(
    val gait: SiegeGait?,
    val sway: Float,
    val travel: Float,
    val load: Float,
    val strike: Float,
    val contact: Float,
    val pain: Float,
    val lean: Float,
    val shift: Float,
    val rise: Float,
    val aimDegrees: Float,
    val reach: Float,
    val fallen: Float = 0f,
    val nocked: Float = 1f,
    val skating: Float = 0f
)

internal fun siegeWheelAngle(travel: Float, wheelRadius: Float) = travel / wheelRadius

internal fun Offset.siegeTurn(pivot: Offset, degrees: Float): Offset {
    val radians = degrees * .017453293f
    val c = cos(radians)
    val s = sin(radians)
    val d = this - pivot
    return pivot + Offset(c * d.x - s * d.y, s * d.x + c * d.y)
}

/** The muzzle is attached to the same pivots used by SiegePainter. Coordinates
 * here are local, with +x facing the current target. */
internal fun SiegePose.muzzle(card: SiegeCard): Offset {
    val local = when (card) {
        BOW -> Offset(39f + 3f * strike, 5f).siegeTurn(Offset(19f, 5f),
            aimDegrees - lean + 7f * sway + 29f * fallen)
        MORTAR -> Offset(42f - strike * 11f + 4f * load, -1f).siegeTurn(Offset(3f, -1f), aimDegrees - lean)
        GLIDER, FLAGSHIP -> Offset(37f - strike * 8f, 25f).siegeTurn(Offset(13f, 25f), aimDegrees - lean)
        FROST -> Offset(33f, -5f)
        BARGE -> Offset(31f, 9f)
        MEDIC -> Offset(18f, 8f)
        else -> Offset.Zero
    }
    return local.siegeTurn(Offset(0f, 15f), lean) + Offset(shift, -rise)
}

/** All attack offsets move the torso and articulated limbs, not the soles
 * or wheel axles. The local x axis always faces the actual opponent. */
internal fun SiegeFighter.pose(
    tick: Int, fraction: Float, direction: Int, travel: Float, aimDegrees: Float,
    reach: Float, fallen: Float = 0f
): SiegePose {
    val clock = tick + fraction
    val swing = swing(tick, fraction)
    val moving = motion.moving && stun <= tick
    val rest = if (moving) 0f else ((clock - motion.halted) * .34f).coerceIn(0f, 1f)
    val gait = if (card.walker) siegeGait(card, travel + (id % 7) * 9f, rest) else null
    val breath = sin(.24f * clock + id)
    val pulse = when {
        card.flying -> sin(clock * .83f + id)
        card == FROST || card == BARGE -> sin(clock * .39f + id)
        gait != null -> gait.swing
        moving -> sin(travel * if (card == HOUND) .070f else .047f)
        else -> .22f * breath
    }
    val pushAge = clock - motion.pushedAt
    val thrown = if (pushAge in 0f..4f) pushAge * (1f - pushAge * .25f) else 0f
    val pain = maxOf(swing.stagger, fallen)
    val recoil = if (card.antiair) swing.release else 0f
    val forward = if (card == HOUND) 16f else if (card == GUARD) 11f else 9f
    val hurtBack = motion.hitDirection * direction * pain
    val shift = forward * swing.drive - 5f * swing.load - 4f * recoil + 8f * hurtBack
    val lean = 11f * swing.drive - 7f * swing.load - 6f * recoil + 12f * hurtBack
    val spring = when {
        card.flying -> 5f * sin(clock * .30f + id)
        gait != null -> gait.bob
        card == FROST || card == BARGE -> 4f * pulse
        else -> 1.65f * abs(pulse)
    }
    val rise = spring + 1.15f * breath - 4f * swing.load - 3f * pain + 10f * thrown
    val nocked = if (card == BOW) siegeEase((clock - strike - 7f) * .33f) else 1f
    return SiegePose(gait, pulse, travel, swing.load, if (card.antiair) recoil else swing.drive,
        swing.contact, pain, lean - 29f * fallen, shift - 6f * fallen, rise - 19f * fallen,
        aimDegrees, reach, fallen, nocked, if (card == HOUND) 1f - siegeEase(rest) else 0f)
}

internal data class SiegeArc(val point: Offset, val tangent: Offset)

internal fun siegeArc(from: Offset, end: Offset, t: Float, lift: Float): SiegeArc {
    val f = t.coerceIn(0f, 1f)
    val delta = end - from
    return SiegeArc(from + delta * f - Offset(0f, lift * 4f * f * (1f - f)),
        delta - Offset(0f, lift * 4f * (1f - 2f * f)))
}

/** A released blow is committed. If the attacker is gone, stunned or out of
 * reach, carry its momentum from the recorded launch point. Saves also keep
 * that point but deliberately omit the transient source id and joint pose. */
internal fun SiegeScene.meleeWave(shot: SiegeShot, progress: Float): SiegeArc? {
    val card = shot.card ?: return null
    if (card.antiair || frame.finished) return null
    val target = figure(shot.target)?.takeIf { it.downAt < 0 }
    // A fallen target's dust or a new unit on its tile cannot take its hit.
    if (shot.target != 0 && target == null) return null
    val attacker = figure(shot.sourceId)?.actor
    if (attacker != null && attacker.hp > 0 && attacker.stun <= frame.tick &&
        abs(attacker.x - (target?.actor?.x ?: shot.end)) <= card.reach) return null
    val start = g.point(shot.from, shot.lane)
    val end = target?.contactFrom(start) ?: g.point(shot.end, shot.lane)
    val t = (frame.tick - shot.born + progress) / (shot.due - shot.born)
    return siegeArc(start, end, t, 0f)
}
