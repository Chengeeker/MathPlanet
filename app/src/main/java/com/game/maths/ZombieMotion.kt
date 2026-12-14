package com.game.maths

import androidx.compose.ui.geometry.Offset
import com.game.maths.ZombieKind.*
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/** Distances are measured from the body centre, not the outermost end of a tool. */
internal enum class ZombieShape(val scale: Float, val width: Float, val top: Float = 1.24f,
    val bottom: Float = 1.20f, val touchWidth: Float = width) {
    WALK(.318f, 1.04f), HAT(.318f, 1.05f, 1.44f), FLAG(.318f, 1.52f, 1.48f, touchWidth = 1.1f),
    TOOL(.326f, 1.42f, 1.33f, touchWidth = 1.17f), RUN(.329f, 1.14f),
    POLE(.334f, 1.98f, touchWidth = 1.08f), PADDED(.367f, 1.27f),
    DANCE(.328f, 1.28f), WATER(.32f, 1.21f), DOLPHIN_RIDE(.363f, 1.73f),
    TRUCK(.386f, 1.74f), CREW(.38f, 2.00f), FLOAT(.305f, 1.17f, 1.82f, 1.02f),
    CABLE(.323f, 1.08f, 1.37f, 1.10f), SPRING(.342f, 1.01f),
    FUR(.358f, 1.05f), LARGE(.452f, 1.49f), SMALL(.232f, 1.05f), MACHINE(.464f, 1.50f)
}

internal val ZombieKind.shape: ZombieShape get() = when (this) {
    DRIFTER, JACK -> ZombieShape.WALK
    SHELL, HEAVY -> ZombieShape.HAT
    SIGNAL -> ZombieShape.FLAG
    DIGGER, LADDER, SCREEN, NEWSPAPER -> ZombieShape.TOOL
    DASHER -> ZombieShape.RUN
    VAULT -> ZombieShape.POLE
    FOOTBALL -> ZombieShape.PADDED
    DANCER, BACKUP -> ZombieShape.DANCE
    DUCK, SNORKEL -> ZombieShape.WATER
    DOLPHIN -> ZombieShape.DOLPHIN_RIDE
    ZAMBONI, CATAPULT -> ZombieShape.TRUCK
    BOBSLED -> ZombieShape.CREW
    BALLOON -> ZombieShape.FLOAT
    BUNGEE -> ZombieShape.CABLE
    POGO -> ZombieShape.SPRING
    YETI -> ZombieShape.FUR
    GIANT -> ZombieShape.LARGE
    IMP -> ZombieShape.SMALL
    BOSS -> ZombieShape.MACHINE
}

internal const val BALLOON_LANE_Y = .12f
internal const val GIANT_RELEASE_OFFSET = .4f

/** The giant's hand and the first frame of free flight use the same screen-space anchor. */
internal data class ImpGrip(val center: Offset, val radius: Float)

internal fun impGrip(giantX: Float, row: Int, w: Float, h: Float, field: DefenseBattlefield, mini: Boolean): ImpGrip {
    val ground = (row + .887f) * h + field.roofSurfaceOffset(giantX, h)
    val giantR = GIANT.shape.radius(w, h, ground, mini)
    val impR = IMP.shape.radius(w, h, ground, mini)
    val releaseY = (ground - 2.15f * giantR).coerceAtLeast(IMP.shape.top * impR + .03f * h)
    return ImpGrip(Offset((giantX + GIANT_RELEASE_OFFSET) * w, releaseY), impR)
}

internal val DefenseZombieUnit.thrownImp: Boolean
    get() = inFlight && jumpDurationMs == IMP_FLIGHT_MS

internal val DefenseZombieUnit.bodyShape: ZombieShape
    get() = if (type == BALLOON && !airborne && fallingMs == 0L) ZombieShape.WALK else type.shape

internal val DefenseZombieUnit.emergeDepth: Float
    get() {
        val left = (emergingMs / DIGGER_EMERGE_MS.toFloat()).coerceIn(0f, 1f)
        return (ZombieShape.TOOL.top + ZombieShape.TOOL.bottom) * left * left
    }

internal fun pogoLift(clock: Long): Float {
    val t = (clock % 660L) / 660f
    return 4f * t * (1f - t)
}

internal fun ZombieShape.radius(w: Float, h: Float, ground: Float, mini: Boolean): Float {
    val maxR = (ground - .02f * h) / (top + bottom)
    return min(maxR, min(w * 1.16f, h) * scale * if (mini) .60f else 1f)
}

internal fun DefenseZombieShot.ballPosition(w: Float, h: Float, field: DefenseBattlefield, mini: Boolean): Offset {
    val t = (1f - remainingMs / durationMs.toFloat()).coerceIn(0f, 1f)
    val shape = source.shape
    val ground = (row + .887f) * h
    val r = shape.radius(w, h, ground + field.roofSurfaceOffset(launchX, h), mini)
    val originX = launchX * w + (if (source == BOSS) -1.06f else .20f) * r
    val originY = ground - (shape.bottom + if (source == BOSS) .07f else .65f) * r
    val x = originX + ((targetCol + .5f) * w - originX) * t
    val y = originY + ((targetRow + .45f) * h - originY) * t - .7f * h * 4 * t * (1 - t)
    return Offset(x, y + field.roofSurfaceOffset(x / w, h))
}

internal data class ZombiePose(val center: Offset, val radius: Float, val lift: Float, val ground: Float) {
    fun contains(point: Offset, unit: DefenseZombieUnit): Boolean {
        val shape = unit.bodyShape
        val width = if (unit.graft == null) shape.touchWidth else 1.17f
        val top = when {
            unit.type == SNORKEL && unit.diveUnderwater -> .52f
            unit.emergingMs > 0L -> shape.top - unit.emergeDepth
            else -> shape.top
        }
        return abs(point.x - center.x) <= radius * width &&
            point.y in (center.y - top * radius)..(center.y + radius * shape.bottom)
    }
}

internal fun DefenseZombieUnit.pose(w: Float, h: Float, field: DefenseBattlefield, mini: Boolean): ZombiePose {
    val shape = bodyShape
    val air = jumpingMs > 0 && jumpDurationMs > 0
    val remaining = if (air) (jumpingMs.toFloat() / jumpDurationMs).coerceIn(0f, 1f) else 0f
    val jump = 4f * remaining * (1f - remaining)
    val across = air && (type == VAULT || type == POGO || type == DOLPHIN || thrownImp)
    val xNow = if (across) x + (jumpStartX - x) * remaining else x
    val surface = field.roofSurfaceOffset(xNow, h)
    val ground = (row + .887f) * h + surface
    // Keep graft mouths on the same anchor as outgoing peas.
    if (graft != null) return ZombiePose(Offset(x * w, (row + .53f) * h + surface),
        min(w, h) * .28f, 0f, ground)
    val riding = type == POGO && !equipmentRemoved && !biting
    val bounce = if (riding) pogoLift(animationMs) else 0f
    val lift = if (air) jump else bounce
    val bob = sin(animationMs * .0037f)
    val r = shape.radius(w, h, ground, mini)
    if (thrownImp) {
        val start = impGrip(jumpStartX - GIANT_RELEASE_OFFSET, row, w, h, field, mini)
        val endY = (row + .887f) * h + field.roofSurfaceOffset(x, h) - shape.bottom * r
        val limit = shape.top * r + .01f * h
        val arc = min(.62f * h, .67f * ((start.center.y + endY) * .5f - limit))
        val y = endY + (start.center.y - endY) * remaining - arc * jump
        return ZombiePose(Offset(xNow * w, y.coerceAtLeast(limit)), r, jump, ground)
    }
    if (shape == ZombieShape.FLOAT) {
        // Keep even miniature balloons in the high spike lane. Leave room above the first row.
        val floatY = ((row + BALLOON_LANE_Y + .027f * bob) * h + surface + 1.22f * r)
            .coerceAtLeast(shape.top * r + .01f * h)
        val t = if (airborne) 0f else 1f - fallingMs / BALLOON_FALL_MS.toFloat()
        val y = floatY + (ground - shape.bottom * r - floatY) * t * t
        return ZombiePose(Offset(xNow * w, y), r, 1f - t, ground)
    }
    val height = when {
        air -> .38f * jump
        riding -> .145f * bounce
        type == BUNGEE -> if (attackTriggered && !retreating) .035f else .14f + .045f * bob
        type == DANCER || type == BACKUP -> .018f * abs(bob)
        else -> 0f
    }
    // Keep feet on the same lane. Only the first row needs a hard top clearance.
    val y = (ground - shape.bottom * r - height * h).coerceAtLeast(shape.top * r + .01f * h)
    return ZombiePose(Offset(xNow * w, y), r, lift, ground)
}
