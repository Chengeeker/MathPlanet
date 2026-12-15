package com.game.maths

import com.game.maths.ZombieKind.*

// Six answers and four automatic pickups per minute yield about 340 sun
// with ordinary generators. Budget 300 so missing a pickup is recoverable.
private const val SUN_PER_MINUTE = 300
private fun earnMs(cost: Int) = cost * 60_000L / SUN_PER_MINUTE

internal val ZombieKind.majorThreat get() = when (this) {
    LADDER, BALLOON, SCREEN, ZAMBONI, DANCER, CATAPULT, HEAVY, FOOTBALL, GIANT, DIGGER, POGO -> true
    else -> false
}

// One featured threat per flag. Keep miners and balloons in separate refits so
// a single flexible card slot can cover both routes through the rotation.
private val poolPairs = listOf(
    LADDER to DANCER, CATAPULT to POGO, DIGGER to SCREEN, BALLOON to LADDER,
    DANCER to CATAPULT, SCREEN to DIGGER, POGO to BALLOON, DANCER to POGO
)

private fun latePoolEnemies(flag: Int): List<ZombieKind> = buildList {
    val pair = poolPairs[((flag - 13) / 2) % poolPairs.size]
    val first = flag % 2 == 1
    add(SIGNAL)
    add(DUCK)
    add(if (first) pair.first else ZAMBONI)
    add(VAULT)
    if (flag >= 17) add(SHELL)
    add(SNORKEL)
    add(if (first) HEAVY else pair.second)
    add(DRIFTER)
    add(if (first) DOLPHIN else DUCK)
    if (flag >= 25) add(if (first) SNORKEL else DOLPHIN)
    add(FOOTBALL)
    add(VAULT)
    add(DUCK)
    if (flag >= 33) add(NEWSPAPER)
    add(GIANT)
}

// The preview and the scheduler share this list. Looking at either flag must
// not consume a random draw or commit a lane before the battle begins.
internal fun GardenLevel.survivalEnemies(flag: Int): List<ZombieKind> {
    if (endless && flag >= 13) return latePoolEnemies(flag)
    val walker = if (field.waterRows.isEmpty()) DRIFTER else DUCK
    val jumper = if (field.night) NEWSPAPER else VAULT
    val hard = number > 5
    val specialty = when {
        field.roof -> LADDER
        field.fog -> BALLOON
        field.night -> SCREEN
        // Alternate ice and dolphin pressure while the two water lanes are being built.
        field.hasPool -> if (flag % 2 == 0) ZAMBONI else SHELL
        else -> DANCER
    }
    val armor = if (field.roof) CATAPULT else HEAVY
    // Fix the threats before assigning lanes. A shuffled water lane must never
    // erase the giant or turn a moderate flag into several simultaneous vehicles.
    return when (flag) {
        1 -> listOf(DRIFTER, DRIFTER, DRIFTER, walker)
        2 -> listOf(DRIFTER, walker, DRIFTER, walker, SHELL)
        3 -> buildList {
            addAll(listOf(DRIFTER, walker, SHELL, DRIFTER, walker, jumper))
            if (hard) add(SIGNAL)
        }
        else -> buildList {
            addAll(listOf(SIGNAL, walker, specialty, if (flag == 4) DRIFTER else jumper))
            add(if (field.hasPool) SNORKEL else DRIFTER)
            add(if (flag >= 7) armor else SHELL)
            add(DRIFTER)
            if (flag >= 5) {
                add(when {
                    !field.hasPool -> SHELL
                    flag % 2 == 1 -> DOLPHIN
                    else -> DUCK
                })
                add(if (flag == 5) armor else FOOTBALL)
            }
            if (flag >= 6) add(jumper)
            if (flag >= 7) add(walker)
            if (flag >= 8) add(GIANT)
        }
    }
}

internal fun GardenLevel.survivalPreview(first: Int): List<Pair<Int, List<ZombieKind>>> {
    val count = if (number > 5 && first < flags) 2 else 1
    return List(count) { index -> (first + index).let { it to survivalEnemies(it) } }
}

internal fun GardenLevel.survivalArrivals(
    flag: Int, start: Long, rows: List<Int>, lastMajor: Long?
): List<GardenArrival> {
    val (water, land) = rows.partition { it in field.waterRows }
    val enemies = survivalEnemies(flag)
    // Five sunflowers take at least 30s. Then leave time for a decision after
    // each card recharge. Regular arrivals never shorten the eight-second warning.
    var at = start + if (flag == 1) 4 * DefensePlant.SUN.rechargeMs + 6_000L else 8_000L
    val baseGap = when (flag) {
        1 -> 12_000L
        2 -> 9_000L
        else -> maxOf(8_000L, DefensePlant.PEA.rechargeMs)
    }
    // A sixth shooter plus two pads cost 150 more than a lawn. Spread the
    // 30s needed to fund them over the ten intervals of pool flags two and three.
    val gap = baseGap + when {
        !field.hasPool || flag == 1 -> 0L
        flag <= 3 -> earnMs(DefensePlant.PEA.cost + 2 * DefensePlant.LILYPAD.cost) / 10
        flag <= 6 -> earnMs(DefensePlant.LILYPAD.cost) / 2
        else -> 0L
    }
    // Until flag seven one emergency card can recharge between major threats.
    // Later the player can rotate counters, but still needs time to pay for one.
    val counter = DefensePlant.JALAPENO
    val recovery = if (flag < 7) counter.rechargeMs else earnMs(counter.cost)
    var nextMajor = lastMajor?.plus(recovery) ?: start
    var dry = 0
    var wet = 0
    return enemies.map { enemy ->
        if (enemy.majorThreat) {
            at = maxOf(at, nextMajor)
            nextMajor = at + recovery
        }
        val row = if (enemy == DUCK || enemy == SNORKEL || enemy == DOLPHIN) {
            water[wet++ % water.size]
        } else {
            // Offset the second lap of the pool so the heavy enemies use all four dry lanes.
            val offset = if (field.hasPool) dry / land.size else 0
            land[(dry++ + offset) % land.size]
        }
        GardenArrival(at, row, enemy).also { at += gap }
    }
}

internal fun endlessHealth(base: Int, flag: Int): Int {
    val extraPercent = (flag - 10).coerceIn(0, 20) * 3
    return base + base * extraPercent / 100
}
