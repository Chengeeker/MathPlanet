package com.game.maths

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

// All lengths here are in cells. No animation data goes into a checkpoint.
internal const val BEACON_BEND = .28f
internal const val BEACON_SHOT_LIFE = 5
internal const val BEACON_CONTACT = .84f

internal val BeaconFoe.radius get() = when (this) {
    BeaconFoe.CHIEF -> .455f
    BeaconFoe.DROP -> .235f
    else -> .344f
}

internal fun beaconEase(t: Float): Float {
    val p = t.coerceIn(0f, 1f)
    return p * p * (3f - 2f * p)
}

/** Follow the painted quadratic bends. Square centres and the hit test remain authoritative. */
internal data class BeaconPathPose(val x: Float, val y: Float, val dx: Float, val dy: Float)
internal fun BeaconRoad.pose(distance: Float): BeaconPathPose {
    val d = distance.coerceIn(0f, length)
    val turn = d.roundToInt()
    if (turn > 0 && turn < cells.lastIndex && abs(d - turn) < BEACON_BEND) {
        val a = beaconPoints[cells[turn - 1]]
        val b = beaconPoints[cells[turn]]
        val c = beaconPoints[cells[turn + 1]]
        val t = .5f + (d - turn) / (2f * BEACON_BEND)
        val s = 1f - t
        return BeaconPathPose(
            b.x + BEACON_BEND * ((a.x - b.x) * s * s + (c.x - b.x) * t * t),
            b.y + BEACON_BEND * ((a.y - b.y) * s * s + (c.y - b.y) * t * t),
            (b.x - a.x) * s + (c.x - b.x) * t, (b.y - a.y) * s + (c.y - b.y) * t
        )
    }
    val i = minOf(d.toInt(), cells.lastIndex - 1)
    val a = beaconPoints[cells[i]]
    val b = beaconPoints[cells[i + 1]]
    return BeaconPathPose(a.x + (b.x - a.x) * (d - i), a.y + (b.y - a.y) * (d - i), b.x - a.x, b.y - a.y)
}

/** A foot travels backwards at ground speed until toe-off. The other takes the weight. */
internal class BeaconFoot(cycles: Float) {
    private val phase = cycles - floor(cycles)
    private val swing = ((phase - .52f) / .48f).coerceIn(0f, 1f)
    val lead = .26f - phase + beaconEase(swing)
    val lift = 4f * swing * (1f - swing)
    val toe = sin(swing * 6.283185f) * lift
}

internal class BeaconStride(kind: BeaconFoe, travel: Float, id: Int) {
    val stride = when (kind) {
        BeaconFoe.CHIEF -> .56f
        BeaconFoe.RUNNER -> .74f
        BeaconFoe.SHELL -> .52f
        BeaconFoe.DROP -> .42f
        else -> .60f
    }
    val cycles = travel / stride + (id % 7) * .17f
    val angle = cycles * 6.283185f
    val rear = BeaconFoot(cycles)
    val front = BeaconFoot(cycles + .5f)
    val weight = sin(angle)
    val lift = maxOf(front.lift, rear.lift)
}

internal data class BeaconContact(val from: BeaconPoint, val health: Int, val tick: Int)
internal data class BeaconExit(val unit: BeaconUnit, val tick: Int)

/** Movement correction is visual only. A gust must not wind the walk cycle backwards. */
internal fun BeaconUnit.drawDistance(phase: Float, elapsed: Float = phase): Float {
    val shove = pushLength * (1f - beaconEase((56 - pushed + elapsed - BEACON_CONTACT) / 3.5f))
    val split = birthLead * (1f - beaconEase((age + elapsed) / 4f))
    return travelledTo(phase) + shove + split
}

// Interpolate only a move that already happened. An unexpected KO never snaps the
// actor backwards from an extrapolated position, even when a fast step ran twice.
private fun BeaconUnit.travelledTo(phase: Float) = distance - travelled * (1f - phase.coerceIn(0f, 1f))

internal fun BeaconUnit.stride(phase: Float) = BeaconStride(kind, travelledTo(phase) + strideOffset, id)

internal data class BeaconAnkle(val x: Float, val y: Float, val directionY: Float)

/** Sample the supporting shoe on the same curve as the actor, in actual screen proportions. */
internal fun BeaconRoad.ankle(
    p: BeaconPathPose, d: Float, lead: Float, widthScale: Float, heightScale: Float
): BeaconAnkle {
    val planted = pose(d + lead)
    return BeaconAnkle((planted.x - p.x) * widthScale, (planted.y - p.y) * heightScale, planted.dy)
}

/** Hit-test the visible path at pointer down. Retain a full cell tap target for small actors. */
internal fun BeaconCombat.figureAt(
    cell: Int, phase: Float, dx: Float = .5f, dy: Float = .5f, width: Float = 1f, height: Float = 1f
): BeaconUnit? {
    val square = beaconPoints[cell]
    val unit = minOf(width, height)
    var nearest: BeaconUnit? = null
    var best = Float.POSITIVE_INFINITY
    for (enemy in enemies) {
        val p = enemy.road.pose(enemy.drawDistance(phase, phase * frameSteps))
        val x = (p.x - square.x + .5f - dx) * width
        val y = (p.y - square.y + .5f - dy) * height
        val distance = x * x + y * y
        val radius = (enemy.kind.radius * 1.1f + .04f) * unit
        if (distance > radius * radius && (abs(p.x - square.x) > .5f || abs(p.y - square.y) > .5f)) continue
        if (distance <= best) {
            best = distance
            nearest = enemy
        }
    }
    return nearest
}

internal fun beaconFlinch(ticks: Float): Float {
    val t = ticks - BEACON_CONTACT
    return if (t < .65f) beaconEase(t / .65f)
    else 1f - beaconEase((t - .65f) / 2.85f)
}

internal fun beaconTurn(from: Float, to: Float): Float {
    val change = to - from
    return atan2(sin(change), cos(change))
}

/** Aim a little ahead during reload. Never choose a hit from this prediction. */
internal class BeaconBarrel {
    private var aim: Float? = null
    private var turn = 0f
    var shot = -100
        private set
    private var tracking = false

    fun bearing(b: BeaconCombat, t: BeaconTower, sub: Float): Float {
        val current = aim ?: return rest(b, t)
        val phase = if (shot == b.clock) beaconEase(sub / .48f) else sub.coerceIn(0f, 1f)
        return current - turn * (1f - phase)
    }

    private fun rest(b: BeaconCombat, t: BeaconTower): Float {
        if (t.fired) return t.heading
        val road = b.map.roads[b.nextLane]
        val gate = beaconPoints[road.cells.firstOrNull { t.covers(beaconPoints[it]) } ?: road.cells.first()]
        return atan2(gate.y - t.point.y, gate.x - t.point.x)
    }

    fun fired(b: BeaconCombat, t: BeaconTower) {
        shot = b.clock
        val old = aim ?: t.heading
        aim = t.heading
        turn = beaconTurn(old, t.heading)
        tracking = true
    }

    fun follow(b: BeaconCombat, t: BeaconTower) {
        if (t.kind != BeaconKind.ARROW && t.kind != BeaconKind.BOMB) return
        if (b.clock == shot) return
        if (b.clock == shot + 1) {
            turn = 0f
            return
        }
        val current = aim ?: rest(b, t)
        val mark = b.markedCell?.let { beaconPoints[it] }?.takeIf(t::covers)
        val foe = if (mark == null) b.target(t) else null
        val p = mark ?: foe?.road?.point(foe.distance + foe.speed * .05f) ?: approaching(b, t)
        val next = p?.let { atan2(it.y - t.point.y, it.x - t.point.x) } ?: current
        val delta = beaconTurn(current, next)
        val maxTurn = if (tracking) .56f else .38f
        turn = delta.coerceIn(-maxTurn, maxTurn)
        val goal = current + turn
        aim = when {
            goal > PI -> goal - 2 * PI.toFloat()
            goal < -PI -> goal + 2 * PI.toFloat()
            else -> goal
        }
        tracking = p != null
    }

    private fun approaching(b: BeaconCombat, t: BeaconTower): BeaconPoint? {
        if (!b.live) return null
        for (enemy in b.enemies) {
            val near = t.reach + .55f
            if (t.point.distance2(enemy.point) > near * near) continue
            val future = enemy.road.point(enemy.distance + enemy.speed * .30f)
            if (t.covers(future)) return enemy.point
        }
        if (b.spawned >= b.script.size || b.spawnDelay > 7) return null
        return beaconPoints[b.map.roads[b.nextLane].cells.first()].takeIf(t::covers)
    }
}

internal fun beaconBarrelLength(recoil: Float, tension: Float) = .73f - .217f * recoil + .056f * tension

internal fun beaconRecoil(time: Float): Float {
    if (time < 0f || time >= 4.5f) return 0f
    return if (time < .65f) .15f + .85f * beaconEase(time / .65f)
    else 1f - beaconEase((time - .65f) / 3.85f)
}
