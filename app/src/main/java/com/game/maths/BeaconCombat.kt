package com.game.maths

import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.roundToInt

internal const val BEACON_BLAST_RADIUS = 1f
internal const val BEACON_HEAL_RADIUS = 1.5f

internal enum class BeaconAim(val label: String) { FRONT("离灯最近"), STRONG("生命最高"), FAST("速度最快") }

internal class BeaconTower(val cell: Int, val kind: BeaconKind) {
    var level = 1
    var cooldown = 0
    var aim = BeaconAim.FRONT
    var fired = false
    var heading = 0f
    val barrel = BeaconBarrel()
    val upgrade get() = when (level) { 1 -> 4; 2 -> 6; else -> 0 }
    val investment get() = kind.price + when (level) { 1 -> 0; 2 -> 4; else -> 10 }
    val refund get() = if (fired) investment * 3 / 4 else investment
    val power get() = (kind.power * (1f + .72f * (level - 1))).roundToInt()
    val reach get() = kind.reach + .20f * (level - 1)
    val interval get() = kind.interval - (level - 1)
    val point get() = beaconPoints[cell]
    fun covers(p: BeaconPoint) = point.distance2(p) <= reach * reach
}

internal class BeaconOre(val cell: Int, val kind: BeaconBlock) {
    var hp = kind.hp
}

internal class BeaconUnit(
    val id: Int, val kind: BeaconFoe, val lane: Int,
    val road: BeaconRoad, val maxHp: Int
) {
    var hp = maxHp
    var contact: BeaconContact? = null
    var pushLength = 0f
    var strideOffset = 0f
    var travelled = 0f
    var birthLead = 0f
    var age = 0
    var slow = 0
    var pushed = 0
    var flash = 0
    var healed = 0
    var distance = 0f
        set(value) {
            field = value
            point = road.point(value)
        }
    var point = road.point(0f)
        private set
    val remaining get() = road.length - distance
    val cell get() = road.cells[distance.roundToInt().coerceIn(0, road.cells.lastIndex)]
    val rushing get() = (kind == BeaconFoe.CHIEF && hp * 2 <= maxHp) ||
        (kind == BeaconFoe.ECHO && age % 54 in 37..50)
    val speed get() = kind.speed * (if (slow > 0) .52f else 1f) *
        (if (rushing && kind == BeaconFoe.CHIEF) 1.55f else if (rushing) 2.15f else 1f)
}

internal data class BeaconBeam(
    val from: BeaconPoint, val to: BeaconPoint, val kind: BeaconKind, var ticks: Int = BEACON_SHOT_LIFE
) {
    // Optional live anchors. Old checkpoints still contain only the endpoints and remaining time.
    var victim: BeaconUnit? = null
    var chain = false
}

/** All effects resolve on the shot tick. Light trails can expire without changing the hit. */
internal class BeaconCombat(val map: BeaconStage, seed: Long) {
    val random = BattleRandom(seed)
    val towers = linkedMapOf<Int, BeaconTower>()
    val blocks = map.blocks.mapValuesTo(linkedMapOf()) { BeaconOre(it.key, it.value) }
    val enemies = mutableListOf<BeaconUnit>()
    val beams = mutableListOf<BeaconBeam>()
    val exits = mutableListOf<BeaconExit>()
    val discovered = mutableSetOf<BeaconFoe>()
    var lives = map.hearts
    var crystals = 2
    var wave = 1
    var nextId = 1
    var spawned = 0
    var spawnDelay = 0
    var entrance = 0
    var kills = 0
    var impacts = 0
        private set
    var escaped = 0
    var clock = 0
    // Actual number of simulation steps committed to the current rendered frame.
    var frameSteps = 1
        private set
    var live = false
    var breach: BeaconFoe? = null
    var markedCell: Int? = null
    var markedId: Int? = null
    var notice = ""
    var noticeUntil = 0
    val script get() = map.waves[wave - 1]
    val nextLane get() = (entrance + spawned) % map.roads.size
    val remaining get() = script.size - spawned + enemies.size
    val cleared get() = map.blocks.size - blocks.size
    val breaking get() = markedCell?.let { index -> towers.values.any { it.covers(beaconPoints[index]) } } ?: false
    val moving get() = live || breaking || beams.isNotEmpty()

    fun note(message: String) {
        notice = message
        noticeUntil = clock + 42
    }

    fun start() {
        clearFocus()
        live = true
        spawned = 0
        spawnDelay = 0
        entrance = random.nextInt(map.roads.size)
        notice = ""
        towers.values.forEach { it.cooldown = 0 }
    }

    fun clearFocus() {
        markedCell = null
        markedId = null
    }

    fun make(kind: BeaconFoe, lane: Int): BeaconUnit {
        val hp = max(1, kind.health * (map.strength + (wave - 1) * 12) / 100)
        discovered += kind
        return BeaconUnit(nextId++, kind, lane, map.roads[lane], hp)
    }

    /** Advance exactly one 50 ms step. Includes prep-time salvage but never spawns in prep. */
    fun tick(continued: Boolean = false) {
        frameSteps = if (continued) 2 else 1
        clock++
        beams.removeAll { --it.ticks <= 0 }
        exits.removeAll { clock - it.tick >= BEACON_SHOT_LIFE }
        if (live && spawned < script.size && --spawnDelay <= 0) {
            enemies += make(script[spawned], nextLane)
            spawned++
            spawnDelay = map.interval + random.nextInt(-2, 3)
        }
        for (enemy in enemies) {
            if (!continued) enemy.travelled = 0f
            enemy.age++
            if (enemy.slow > 0) enemy.slow--
            if (enemy.pushed > 0) enemy.pushed--
            if (enemy.flash > 0) enemy.flash--
            if (enemy.healed > 0) enemy.healed--
            if (enemy.kind == BeaconFoe.MENDER && enemy.age % 40 == 0) {
                for (other in enemies) {
                    if (other !== enemy && other.hp < other.maxHp && other.hp > 0 &&
                        other.point.distance2(enemy.point) <= BEACON_HEAL_RADIUS * BEACON_HEAL_RADIUS) {
                        other.hp = minOf(other.hp + 12, other.maxHp)
                        other.healed = 8
                    }
                }
            }
        }
        for (tower in towers.values) {
            if (tower.cooldown > 0) tower.cooldown--
            if (tower.cooldown != 0) continue
            val ore = markedCell?.let(blocks::get)
            if (ore != null && tower.covers(beaconPoints[ore.cell])) {
                fire(tower, beaconPoints[ore.cell])
                ore.hp -= tower.power
                if (ore.hp <= 0) {
                    crystals += ore.kind.loot
                    blocks.remove(ore.cell)
                    markedCell = null
                    note("拆开${ore.kind.title} · 晶石 +${ore.kind.loot}")
                }
                continue
            }
            val foe = target(tower) ?: continue
            fire(tower, foe.point).victim = foe
            hit(tower, foe)
        }
        if (live) resolve()
        for (tower in towers.values) tower.barrel.follow(this, tower)
    }

    private fun fire(tower: BeaconTower, p: BeaconPoint): BeaconBeam {
        impacts++
        tower.cooldown = tower.interval
        tower.fired = true
        tower.heading = atan2(p.y - tower.point.y, p.x - tower.point.x)
        tower.barrel.fired(this, tower)
        return BeaconBeam(tower.point, p, tower.kind).also { beams += it }
    }

    fun target(tower: BeaconTower): BeaconUnit? {
        var best: BeaconUnit? = null
        for (enemy in enemies) {
            if (enemy.hp <= 0 || !tower.covers(enemy.point)) continue
            if (enemy.id == markedId) return enemy
            val old = best
            if (old == null || when (tower.aim) {
                    BeaconAim.FRONT -> enemy.remaining < old.remaining
                    BeaconAim.STRONG -> enemy.hp > old.hp
                    BeaconAim.FAST -> enemy.speed > old.speed
                }) best = enemy
        }
        return best
    }

    fun hit(tower: BeaconTower, enemy: BeaconUnit) {
        fun damage(unit: BeaconUnit, from: BeaconPoint = tower.point) {
            val damage = when {
                tower.kind == BeaconKind.RAY -> tower.power
                tower.kind == BeaconKind.ARROW && unit.kind.armor > 0 -> tower.power / 3
                else -> max(1, tower.power - unit.kind.armor)
            }
            val last = unit.contact
            if (last?.tick != clock) unit.contact = BeaconContact(from, unit.hp, clock)
            unit.hp -= damage
            unit.flash = 4
        }
        damage(enemy)
        when (tower.kind) {
            BeaconKind.ICE -> if (enemy.kind != BeaconFoe.FROST) enemy.slow = 32
            BeaconKind.WIND -> if (enemy.pushed == 0) {
                val amount = if (enemy.kind == BeaconFoe.CHIEF) .20f else .72f
                val old = enemy.distance
                enemy.distance = (old - amount).coerceAtLeast(0f)
                enemy.pushLength = old - enemy.distance
                enemy.strideOffset += enemy.pushLength
                enemy.pushed = 56
            }
            BeaconKind.BOMB -> for (other in enemies) {
                if (other !== enemy && other.hp > 0 &&
                    other.point.distance2(enemy.point) <= BEACON_BLAST_RADIUS * BEACON_BLAST_RADIUS) {
                    damage(other, enemy.point)
                }
            }
            BeaconKind.FORK -> {
                val seen = mutableSetOf(enemy.id)
                var from = enemy
                repeat(2) {
                    var best: BeaconUnit? = null
                    var nearest = 1.35f * 1.35f
                    for (other in enemies) {
                        if (other.id in seen || other.hp <= 0) continue
                        val d = from.point.distance2(other.point)
                        if (d <= nearest) {
                            nearest = d
                            best = other
                        }
                    }
                    val next = best ?: return
                    beams += BeaconBeam(from.point, next.point, tower.kind).apply {
                        victim = next
                        chain = true
                    }
                    damage(next, from.point)
                    seen += next.id
                    from = next
                }
            }
            else -> Unit
        }
    }

    private fun resolve() {
        var fragments: MutableList<BeaconUnit>? = null
        val iterator = enemies.iterator()
        while (iterator.hasNext()) {
            val enemy = iterator.next()
            if (enemy.hp <= 0) {
                exits += BeaconExit(enemy, clock)
                if (enemy.kind == BeaconFoe.TWIN) {
                    val children = fragments ?: mutableListOf<BeaconUnit>().also { fragments = it }
                    repeat(2) { i ->
                        children += make(BeaconFoe.DROP, enemy.lane).also {
                            it.distance = (enemy.distance - i * .48f).coerceAtLeast(0f)
                            it.birthLead = enemy.drawDistance(1f, 0f) - it.distance
                        }
                    }
                }
                kills++
                if (kills % 4 == 0) {
                    crystals++
                    note("击退 4 只 · 晶石 +1")
                }
            } else {
                val movement = enemy.speed * .05f
                enemy.distance += movement
                enemy.travelled += movement
                if (enemy.remaining > 0f) continue
                escaped++
                if (lives > 0) {
                    breach = enemy.kind
                    lives = if (enemy.kind == BeaconFoe.CHIEF) 0 else lives - 1
                    note("${enemy.kind.title}碰到灯笼 · 剩 ${lives} 颗心")
                }
            }
            if (markedId == enemy.id) markedId = null
            iterator.remove()
        }
        fragments?.let(enemies::addAll)
    }
}
