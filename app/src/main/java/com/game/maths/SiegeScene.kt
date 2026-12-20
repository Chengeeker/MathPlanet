package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.game.maths.SiegeCard.*
import kotlin.math.abs
import kotlin.math.atan2

internal const val SIEGE_ROAD_WIDTH = .78f

internal class RoadLayout(val size: Size) {
    val w = size.width
    val h = size.height
    val margin = w * (1f - SIEGE_ROAD_WIDTH) / 2f
    val tile = w * SIEGE_ROAD_WIDTH / 6f
    val diameter = minOf(tile * .63f, h * .315f)
    val road = minOf(h * .34f, tile * .95f)
    val tower = minOf(margin * 1.55f, h * .78f)
    fun x(value: Int) = margin + tile * value / 200f
    fun roadY(lane: Int) = h * (if (lane == 0) .26f else .74f)
    fun gate(foe: Boolean) = Offset(if (foe) w - margin * .61f else margin * .61f, h * .49f)
    fun point(value: Int, lane: Int) = Offset(x(value), roadY(lane))
    fun x(value: Float) = margin + tile * value / 200f
    fun endpoint(foe: Boolean) = if (foe) SiegeBattle.LENGTH else 0

    /** The card radius is horizontal distance along one lane, independent of sprite scale. */
    fun area(event: SiegeSpark): Rect? {
        val radius = when (event.effect) {
            SiegeEffect.BLAST -> when (event.card) {
                MORTAR, FLAGSHIP -> SiegeBattle.BLAST_RADIUS
                METEOR -> METEOR.reach
                else -> return null // A restored, already-resolved flash has no card identity.
            }
            SiegeEffect.GUST -> GUST.reach
            SiegeEffect.WARD -> WARD.reach
            else -> return null
        }
        val cy = roadY(event.lane)
        return Rect(x(maxOf(0, event.x - radius)), cy - road * .41f,
            x(minOf(SiegeBattle.LENGTH, event.x + radius)), cy + road * .41f)
    }
}

internal class SiegeFrame(
    val tick: Int, val home: Int, val rival: Int, val integrity: Int, val active: SiegeCard?,
    val valid: Set<Int>, val fighters: List<SiegeFighter>, val shots: List<SiegeShot>,
    val sparks: List<SiegeSpark>, val preview: SiegeOrder?, val finished: Boolean
) {
    // The simulation publishes one frame per tick. Keep sorting, row placement
    // and scratch space here; interpolation only runs in the canvas draw pass.
    private var cached: SiegeScene? = null
    fun scene(size: Size): SiegeScene = cached?.takeIf { it.g.size == size }
        ?: SiegeScene(this, RoadLayout(size)).also { cached = it }
}

internal class RoadFigure(val actor: SiegeFighter, g: RoadLayout, val downAt: Int = -1) {
    val diameter = g.diameter * when {
        actor.card.boss -> 1.08f
        actor.card == PACK -> .70f
        else -> .92f
    }
    private val rowY = g.roadY(actor.lane)
    val order = rowY + actor.motion.rowTo * g.diameter
    var foot = Offset(g.x(actor.x), order)
        private set
    var facing = actor.sign
        private set
    lateinit var pose: SiegePose
        private set
    var goal = Offset.Zero
        private set

    // Boots and wheels use a constant diameter. Changing the apparent scale
    // when overtaking another fighter would make the foot skip half a cycle.
    fun locate(g: RoadLayout, tick: Int, progress: Float, finished: Boolean) {
        val t = if (finished || downAt >= 0) 1f else progress
        val row = actor.motion.run { rowFrom + (rowTo - rowFrom) * t }
        val x = if (tick - actor.motion.pushedAt in 0..4) actor.roadX(tick, progress)
            else actor.roadX(tick, t)
        foot = Offset(g.x(x), rowY + row * g.diameter)
    }

    fun contactFrom(start: Offset): Offset {
        val delta = start - foot
        val length = delta.getDistance().coerceAtLeast(1f)
        val edge = if (actor.card == GUARD) .235f else .17f
        return foot + delta * minOf(edge * diameter / length, .37f)
    }

    fun articulate(scene: SiegeScene, progress: Float) {
        val frame = scene.frame
        val track = actor.motion
        val g = scene.g
        val tick = frame.tick
        val committed = tick - actor.strike in 0..6 && track.swingX >= 0
        facing = when {
            committed -> track.strikeFacing
            track.moving -> actor.sign
            else -> track.facing
        }
        val target = if (committed) track.swingTarget else track.target
        val aim = if (committed) track.swingX else track.targetX
        goal = scene.figure(target)?.contactFrom(foot)
            ?: g.point(if (aim >= 0) aim else g.endpoint(!actor.foe), actor.lane)
        val delta = goal - foot
        val lift = if (actor.card.antiair) scene.lift(actor.card, foot, goal) else 0f
        val pitch = siegePitch(delta, lift).coerceIn(-54f, 48f)
        val sight = if (committed) 1f else siegeEase(1f - (track.aimLead - progress) / 11f)
        val travel = (foot.x - g.margin) * 100f / diameter * facing
        val fallen = if (downAt < 0) 0f else siegeEase((tick - downAt + progress) / 5f)
        // After a draw or timeout, unfinished attacks must not land on screen.
        // Resolved wounds, collapses and tower breaches can still finish.
        val pending = frame.finished && tick - actor.strike in 0 until actor.card.flightTicks
        pose = actor.pose(tick, if (pending) 0f else progress, facing, travel, pitch * sight,
            (delta.getDistance() * 100f / diameter).coerceIn(40f, 83f), fallen)
    }

    fun muzzle(): Offset {
        val tip = pose.muzzle(actor.card)
        return foot + Offset(facing * tip.x, tip.y) * (diameter * .01f)
    }
}

private fun siegePitch(delta: Offset, lift: Float) =
    atan2(delta.y - 4f * lift, abs(delta.x).coerceAtLeast(.1f)) * 57.29578f

/** The barrel rotates about (15,-5) in the tower painter. Pre-track the
 * nearest threat; on firing, keep the selected lane until the bolt arrives. */
internal class SiegeGun(val foe: Boolean, g: RoadLayout, frame: SiegeFrame) {
    val center = g.gate(foe)
    val gateX = g.endpoint(foe)
    val hp = if (foe) frame.rival else frame.home
    val damage = when {
        3 * hp < frame.integrity -> 2
        3 * hp < frame.integrity * 2 -> 1
        else -> 0
    }
    private val bolt = frame.shots.firstOrNull { it.card == null && it.foe == foe }
    private val target = bolt?.target ?: frame.fighters.asSequence()
        .filter { it.foe != foe && abs(it.x - gateX) <= SiegeBattle.TOWER_RANGE + 60 }
        .minByOrNull { abs(it.x - gateX) }?.id
    private val hit = frame.sparks.lastOrNull { it.x == gateX && it.targetId <= 0 }
    var recoil = 0f
        private set
    var pitch = 0f
        private set
    var impact = 0f
        private set
    var breach = 0f
        private set
    var muzzle = center
        private set

    fun aim(scene: SiegeScene, clock: Float) {
        val g = scene.g
        val direction = if (foe) -1 else 1
        val pivot = center + Offset(.15f * direction, -.05f) * g.tower
        val destination = target?.let { scene.figure(it)?.contactFrom(pivot) }
            ?: bolt?.let { g.point(it.end, it.lane) }
        pitch = if (destination != null) siegePitch(destination - pivot, 0f) else 0f
        recoil = bolt?.let { 1f - siegeEase((clock - it.born) / SIEGE_TURRET_TICKS) } ?: 0f
        impact = hit?.let { 1f - siegeEase((clock - it.at) / 6f) } ?: 0f
        breach = if (hp == 0) siegeEase((clock - scene.frame.tick) / 6f) else 0f
        val barrel = Offset((30f - recoil * 8f) * .01f * g.tower, 0f).siegeTurn(Offset.Zero, pitch)
        muzzle = pivot + Offset(direction * barrel.x, barrel.y)
    }
}

internal class RoadBar(val figure: RoadFigure) {
    val half = .345f * figure.diameter
    var track = 0
    var x = 0f
    var y = 0f
}

private val aboveBody = intArrayOf(0, 2, 1, 3)
private val belowBody = intArrayOf(1, 3, 0, 2)
private val aboveHead = intArrayOf(2, 0, 3, 1)
private val belowBoots = intArrayOf(3, 1, 2, 0)

internal class SiegeScene(val frame: SiegeFrame, val g: RoadLayout) {
    val figures = frame.fighters.map { RoadFigure(it, g) }.sortedBy { it.order }
    val fallen = frame.sparks.mapNotNull { event ->
        event.defeated?.let { RoadFigure(it, g, event.at) }
    }
    val guns = arrayOf(SiegeGun(false, g, frame), SiegeGun(true, g, frame))
    val bars = Array(2) { lane ->
        figures.filter { it.actor.lane == lane }.sortedBy { it.actor.x }.map { RoadBar(it) }
    }
    val barHeight = .09f * g.diameter
    private val edge = FloatArray(4)
    fun figure(id: Int): RoadFigure? {
        if (id <= 0) return null
        return figures.firstOrNull { it.actor.id == id } ?: fallen.firstOrNull { it.actor.id == id }
    }

    fun prepare(progress: Float) {
        for (f in figures) f.locate(g, frame.tick, progress, frame.finished)
        for (f in fallen) f.locate(g, frame.tick, progress, frame.finished)
        for (f in figures) f.articulate(this, progress)
        for (f in fallen) f.articulate(this, progress)
        for (gun in guns) gun.aim(this, frame.tick + progress)
        for (lane in 0..1) packBars(lane)
    }

    /** Four tracks per road. Prefer the outer tracks for a low boot or tall
     * helmet. The return pass packs the rightmost group back inside the gate. */
    private fun packBars(lane: Int) {
        val y = g.roadY(lane)
        val u = g.diameter
        val gap = .035f * u
        val outer = minOf(.76f * u, g.h * .228f)
        val inner = outer - barHeight - gap
        val group = bars[lane]
        edge.fill(g.margin * .55f)
        for (bar in group) {
            val f = bar.figure
            val order = when {
                f.order > y + .11f * u -> belowBoots
                f.order < y - .10f * u || f.actor.card.flying || f.actor.card.boss -> aboveHead
                f.order > y + .064f * u -> belowBody
                else -> aboveBody
            }
            val at = f.foot.x
            val track = order.firstOrNull { edge[it] <= at - bar.half } ?: order.minBy { edge[it] }
            bar.track = track
            bar.x = maxOf(at, edge[track] + bar.half)
            bar.y = y + when (track) { 0 -> -inner; 1 -> inner; 2 -> -outer; else -> outer }
            edge[track] = bar.x + bar.half + gap
        }
        edge.fill(g.w - g.margin * .55f)
        for (i in group.indices.reversed()) {
            val bar = group[i]
            bar.x = minOf(bar.x, edge[bar.track] - bar.half)
            edge[bar.track] = bar.x - bar.half - gap
        }
    }

    fun lift(card: SiegeCard?, start: Offset, end: Offset): Float {
        val arch = when (card) {
            null -> 0f
            MORTAR, FLAGSHIP -> .44f
            BOW -> .23f
            else -> .10f
        }
        return minOf(arch * g.diameter, abs(end.x - start.x) * .18f,
            minOf(start.y, end.y) - .12f * g.diameter).coerceAtLeast(0f)
    }

    fun flight(shot: SiegeShot, progress: Float): SiegeArc {
        val start = if (shot.card == null) guns[if (shot.foe) 1 else 0].muzzle else {
            // Old saves have no transient shooter id. Match their launch
            // position and tick without retargeting a dead victim.
            val shooter = if (shot.sourceId != 0) figure(shot.sourceId)
                else figures.firstOrNull { f ->
                    val a = f.actor
                    a.card == shot.card && a.foe == shot.foe && a.lane == shot.lane &&
                        a.x == shot.from && a.strike == shot.born
                }
            val launch = g.point(shot.from, shot.lane)
            if (shooter == null) launch
            else if (shot.sourceId == 0 || frame.tick == shot.born) shooter.muzzle()
            else {
                // The launch site cannot move with an archer thrown back by a gust.
                val offset = shooter.muzzle() - shooter.foot
                launch + Offset(0f, shot.launchRow * g.diameter) + offset
            }
        }
        // A departing body is kept for its dust animation only. Once the target
        // is gone, area attacks resolve at the original landing point.
        val end = figures.firstOrNull { it.actor.id == shot.target }?.contactFrom(start)
            ?: g.point(shot.end, shot.lane)
        val f = (frame.tick - shot.born + progress) / (shot.due - shot.born)
        return siegeArc(start, end, f, lift(shot.card, start, end))
    }
}
