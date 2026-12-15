package com.game.maths

import kotlin.math.abs

internal const val DIGGER_EMERGE_MS = 900L
internal const val GIANT_WINDUP_MS = 600L
internal const val IMP_FLIGHT_MS = 900L
internal const val POLE_JUMP_MS = 800L
internal const val BALLOON_FALL_MS = 450L
internal const val CACTUS_STRETCH_MS = 320L
internal const val MAGNET_RECHARGE_MS = 15_000L
internal const val BOX_FUSE_MS = 1_100L
internal const val CATAPULT_AMMO = 20
internal const val CATAPULT_FIRST_MS = 5_500L
internal const val CATAPULT_INTERVAL_MS = 2_300L

internal val DefenseZombieUnit.vehicle get() = type == ZombieKind.ZAMBONI || type == ZombieKind.CATAPULT
internal val DefenseZombieUnit.nextThrowMs get() =
    if (ballsLeft == CATAPULT_AMMO) CATAPULT_FIRST_MS else CATAPULT_INTERVAL_MS

internal val DefensePlantUnit.stretch get() = stretchMs.toFloat() / CACTUS_STRETCH_MS

internal val DefenseZombieUnit.canJump get() =
    type.behavior == ZombieBehavior.VAULT && !jumped || type == ZombieKind.POGO && !equipmentRemoved

internal val DefenseZombieUnit.baseMoveSpeed get() = when {
    type == ZombieKind.BALLOON && !airborne -> ZombieKind.DRIFTER.speed
    type == ZombieKind.DIGGER && !underground && !returning -> ZombieKind.DRIFTER.speed
    type.behavior == ZombieBehavior.VAULT && jumped -> ZombieKind.DRIFTER.speed
    type == ZombieKind.POGO && equipmentRemoved -> ZombieKind.DRIFTER.speed
    else -> type.speed
}

internal val DefenseZombieUnit.inFlight get() = type == ZombieKind.IMP && jumpingMs > 0L

internal val DefenseZombieUnit.isEnemy get() =
    !friendly && totalHealth > 0 && swallowedMs == 0L && mowerCrushedMs == 0L && !inFlight

// Contact attacks need a body on the tile. A mine also has a buried trigger.
internal val DefenseZombieUnit.onSurface get() =
    !underground && !airborne && fallingMs == 0L && jumpingMs == 0L && type != ZombieKind.BUNGEE &&
        !(type == ZombieKind.SNORKEL && diveUnderwater)

internal fun DefenseZombieUnit.behaviorCanBeHitBy(kind: PlantKind): Boolean {
    if (!isEnemy || fallingMs > 0L || underground) return false
    if (jumpingMs > 0L && (kind == PlantKind.EAT || kind == PlantKind.KELP)) return false
    if (airborne) return kind == PlantKind.CACTUS || kind == PlantKind.CATTAIL
    if (type == ZombieKind.BUNGEE) return kind == PlantKind.CATTAIL || kind == PlantKind.STAR_SHOT
    if (type == ZombieKind.SNORKEL && diveUnderwater)
        return kind == PlantKind.KELP || kind == PlantKind.LOB || kind == PlantKind.LOB_SLOW ||
            kind == PlantKind.EAT
    return true
}

internal fun DefensePlantUnit.cactusTarget(enemies: List<DefenseZombieUnit>, dt: Long): DefenseZombieUnit? {
    var high: DefenseZombieUnit? = null
    var low: DefenseZombieUnit? = null
    for (z in enemies) {
        if (z.row != row || z.x < col + .5f || !z.behaviorCanBeHitBy(PlantKind.CACTUS)) continue
        if (z.airborne) {
            if (high == null || z.x < high.x) high = z
        } else if (low == null || z.x < low.x) low = z
    }
    stretchMs = (stretchMs + if (high != null) dt else -dt).coerceIn(0L, CACTUS_STRETCH_MS)
    return when (stretchMs) {
        CACTUS_STRETCH_MS -> high
        0L -> low
        else -> null
    }
}

internal fun List<DefenseZombieUnit>.cattailTarget(x: Float, lane: Float): DefenseZombieUnit? {
    var best: DefenseZombieUnit? = null
    var bestDistance = Float.MAX_VALUE
    for (z in this) {
        if (!z.behaviorCanBeHitBy(PlantKind.CATTAIL)) continue
        val distance = (z.x - x) * (z.x - x) + (z.row - lane) * (z.row - lane)
        if (best == null || z.airborne && !best.airborne ||
            z.airborne == best.airborne && distance < bestDistance) {
            best = z
            bestDistance = distance
        }
    }
    return best
}

internal fun DefensePlantUnit.inMagnetRange(lane: Int, x: Float) =
    abs(lane - row) <= 2 && x >= col - 3f && x < col + 4f

internal fun DefenseZombieUnit.surface(turnRight: Boolean) {
    underground = false
    emergingMs = DIGGER_EMERGE_MS
    turnAfterDig = turnRight
    diggerPauseMs = if (turnRight) 5_000L - DIGGER_EMERGE_MS else 0L
    equipmentRemoved = true
}

// Reverse puzzles have a separate goal on the left. Keep that rule out of the regular defense path.
internal fun DefenseZombieUnit.advanceTunnel(dt: Long, reverse: Boolean): Boolean {
    when {
        underground -> {
            val exit = if (reverse) 2f else .2f
            x -= .00085f * dt * if (slowedMs > 0L) .5f else 1f
            if (x <= exit) {
                x = exit
                surface(turnRight = !reverse)
            }
        }
        emergingMs > 0L -> {
            emergingMs = (emergingMs - dt).coerceAtLeast(0L)
            if (emergingMs == 0L) returning = turnAfterDig
        }
        diggerPauseMs > 0L -> diggerPauseMs = (diggerPauseMs - dt).coerceAtLeast(0L)
        else -> return false
    }
    return true
}
