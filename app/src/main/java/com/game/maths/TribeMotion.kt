package com.game.maths

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val TRIBE_RELEASE = 3
internal const val TRIBE_CONTACT = 9
internal const val TRIBE_WARRIOR_SCALE = .0098f
internal const val TRIBE_FOE_SCALE = .0097f
internal const val TRIBE_SOLDIER_SIZE = .90f
internal const val TRIBE_SOLDIER_Y = -.04f
internal val tribeOarPin = Offset(-.19f, .289f)
internal fun tribeOarGrip(stroke: Float) = Offset(-.146f + stroke * .137f, .133f + stroke * .027f)

internal fun tribeEase(time: Float, start: Float, end: Float): Float {
    val t = ((time - start) / (end - start)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun tribePulse(time: Float, begin: Float, peak: Float, end: Float) =
    tribeEase(time, begin, peak) - tribeEase(time, peak, end)

internal fun tribeStart(volley: Int) = (volley + 1) * TribeGame.SHOT_FRAMES

/** Capture once on entering a battle. Orders never change during the volley.
 * This also keeps the last moving boats visible after the engine clears
 * its orders and resets the frame for the final result. */
internal class TribeShots(game: TribeGame, row: Int) {
    val team = game.team(row).toList()
    val hp = game.hp(row)
    val reply = game.response
    private val powers = IntArray(reply + 1) { game.attackPower(row, it) }
    val end = tribeStart(reply + 1)
    val risky = shoots(reply)

    fun shoots(volley: Int) = volley in powers.indices && powers[volley] > 0

    fun hpAt(clock: Float): Int {
        var left = hp
        for (i in 0 until reply) {
            if (clock < tribeStart(i) + TRIBE_CONTACT) break
            left -= powers[i]
        }
        return left.coerceAtLeast(0)
    }

    /** Time from the most recent genuine impact, across volley boundaries.
     * Preserve the recoil during the next squad's wind-up. */
    fun sinceHit(clock: Float): Float {
        for (i in reply - 1 downTo 0) {
            val contact = tribeStart(i) + TRIBE_CONTACT
            if (shoots(i) && clock >= contact) return clock - contact
        }
        return -1f
    }
}

/** Battle poses use a three-step draw, a sharp release, then follow-through.
 * Bowstrings and loaded tips are both keyed to the same release step. */
internal data class TribePose(
    val load: Float = 0f, val thrust: Float = 0f, val spring: Float = 0f,
    val flinch: Float = 0f, val dive: Float = 0f, val cheer: Float = 0f,
    val row: Float = 0f, val fired: Boolean = false, val afloat: Boolean = false
) {
    val lean get() = 5f * thrust - 4f * load - 2.5f * spring - 4f * row - 4f * flinch
    val bend get() = 5f * load - thrust + spring + 3f * row + 4f * flinch - cheer * 3f
    val wrist get() = Offset(22f + lean + 8f * thrust - 2f * load, 14f + .5f * bend - 7f * thrust - 20f * cheer)
    val hammerAngle get() = 24f - 28f * load + 48f * thrust + 21f * spring
    val bowGrip get() = Offset(29f + lean + 6f * thrust, 11f - thrust * 5f)
    val nock get() = bowGrip + Offset(-12f - 16f * load + spring * 3f, 0f)
    val oarGrip get() = (tribeOarGrip(row) - Offset(0f, TRIBE_SOLDIER_Y)) *
        (1f / (TRIBE_SOLDIER_SIZE * TRIBE_WARRIOR_SCALE))
    /** Only the string follows the arrow forward. The drawing hand stays
     * under the cheek through release, then the elbow drops back to the oar. */
    val drawingHand: Offset get() {
        if (!afloat) return nock
        val chin = Offset(-3f - 4f * row, 11f)
        if (!fired) return chin + Offset(20f * (1f - load - thrust).coerceAtLeast(0f), 0f)
        val idle = oarGrip
        return idle + (chin - idle) * thrust - Offset(8f, 2f) * spring
    }
    val claw get() = Offset(-33f + 10f * load - 10f * thrust + 8f * flinch, -5f - 9f * load + 5f * thrust)
    val towerAngle get() = -18f * thrust - 11f * load + 11f * spring
    val towerPivot get() = Offset(2f, -11f)
    val towerTip get() = towerPivot + tribeRotate(Offset(43f - 12f * load, 0f), towerAngle)
    val foeHead get() = Offset(5f * load - 5f * thrust + 9f * flinch, 3f * load - 4f * thrust + 5f * flinch + 15f * dive)

    fun unitTip(unit: TribeUnit): Offset = when (unit) {
        TribeUnit.ARCHER -> nock + Offset(39f, 0f)
        TribeUnit.RAM -> wrist + tribeRotate(Offset(0f, -25f), hammerAngle)
        TribeUnit.SHIELD -> wrist + Offset(19f, 0f)
        TribeUnit.RIDER -> wrist
    }

    fun foeTip(foe: TribeFoe): Offset = when (foe) {
        TribeFoe.CLAW -> claw - Offset(7f, 0f)
        TribeFoe.KITE -> foeHead + Offset(-22f, 9f)
        TribeFoe.SHELL -> foeHead + Offset(-38f - 7f * thrust, 11f)
        TribeFoe.INK -> Offset(-31f - 14f * thrust + 6f * load, 23f - 19f * thrust)
    }
}

internal fun tribePose(
    elapsed: Float, impact: Float = -1f, defeated: Boolean = false, row: Float = 0f, cheer: Float = 0f
) = TribePose(
    load = tribePulse(elapsed, 0f, 1.93f, TRIBE_RELEASE.toFloat()),
    thrust = tribePulse(elapsed, 1.82f, TRIBE_RELEASE.toFloat(), 6.8f),
    spring = tribePulse(elapsed, TRIBE_RELEASE.toFloat(), 4.35f, 7.7f),
    flinch = tribePulse(impact, 0f, .95f, 3.45f) - .23f * tribePulse(impact, 3.1f, 4.08f, 5.5f),
    dive = if (defeated) tribeEase(impact, 1.7f, 7.1f) else 0f,
    row = row, cheer = cheer, fired = elapsed >= TRIBE_RELEASE, afloat = true
)

internal fun tribeRotate(v: Offset, degrees: Float): Offset {
    val r = degrees * PI.toFloat() / 180f
    val c = cos(r)
    val s = sin(r)
    return Offset(v.x * c - v.y * s, v.x * s + v.y * c)
}

internal data class TribeDeckMotion(
    val center: Offset, val roll: Float, val oar: Float, val spray: Float
) {
    /** Matches the seated soldier's transform and rotating hull. */
    fun release(tip: Offset, d: Float): Offset = center + tribeRotate(
        Offset(0f, d * TRIBE_SOLDIER_Y) + tip * (d * TRIBE_SOLDIER_SIZE * TRIBE_WARRIOR_SCALE), roll
    )
}

/** Width-limited spacing leaves a gap even between the tower and the first
 * rowing boat. An unloaded hull rides lower after the forward impulse. */
internal fun tribeDeck(
    index: Int, count: Int, clock: Float, fires: Boolean, w: Float, y: Float, d: Float
): TribeDeckMotion {
    val underway = tribeEase(clock, 0f, TribeGame.SHOT_FRAMES.toFloat())
    val row = sin(underway * 2f * PI).toFloat()
    val wave = sin(clock * .265f + 1.91f * index)
    val elapsed = if (fires) clock - tribeStart(index + 1) else -1f
    val launch = tribePulse(elapsed, 0f, TRIBE_RELEASE.toFloat(), 6f)
    val rock = tribePulse(elapsed, 3f, 5f, 8.3f)
    val start = .248f + index * .176f
    val cruise = .275f + index * .175f + (3 - count) * .035f
    val x = (start + (cruise - start) * underway) * w + d * (.022f * launch - .026f * rock)
    return TribeDeckMotion(
        center = Offset(x, y + (.021f * wave - .014f * launch + .018f * rock) * d),
        roll = wave * 2.8f - launch * 5f + rock * 4.2f - 3f * row,
        oar = .33f + .32f * row + .074f * wave,
        spray = .2f + .49f * (1f - underway) + .28f * launch + .16f * wave
    )
}

/** The building art uses an extra scale about its footing at y=33. */
internal fun tribeBuildingTip(site: TribeSite, pose: TribePose): Offset {
    val tip = when (site.type) {
        TribeBuilding.TOWER -> pose.towerTip
        TribeBuilding.LAMP -> Offset(21f, -23f)
        TribeBuilding.FORGE -> Offset(18f, -38f)
        TribeBuilding.WALL -> Offset(32f, -26f)
        TribeBuilding.PORT -> Offset(37f, 10f)
        else -> Offset(0f, -14f)
    }
    val pivot = Offset(0f, 33f)
    return pivot + (tip - pivot) * (.84f + site.level * .05f)
}

internal fun tribeFlight(origin: Offset, target: Offset, progress: Float, lift: Float): Offset {
    val p = progress.coerceIn(0f, 1f)
    return origin + (target - origin) * p - Offset(0f, lift * 4f * p * (1f - p))
}
