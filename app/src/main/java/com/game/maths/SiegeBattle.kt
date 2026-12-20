package com.game.maths

import com.game.maths.SiegeCard.*
import kotlin.math.abs

internal data class SiegeOrder(val card: SiegeCard, val lane: Int, val x: Int, val at: Int)

internal class SiegeFighter(
    val id: Int, val card: SiegeCard, val foe: Boolean, val lane: Int, var x: Int,
    var hp: Int = card.hp, var ready: Int = 0, var distance: Int = 0,
    var chill: Int = 0, var stun: Int = 0, var ward: Int = 0,
    var strike: Int = -20, var hurt: Int = -20, var born: Int = 0
) {
    val sign get() = if (foe) -1 else 1
    val charged get() = card == HOUND && distance >= 250
    val motion = SiegeTrack(x, sign)
}

/** A null source card is a tower bolt. Target 0 represents the opposing tower.
 * A projectile tracks its target by id; a replacement at the same coordinate cannot
 * inherit the previous unit's single-target hit. */
internal data class SiegeShot(
    val card: SiegeCard?, val foe: Boolean, val lane: Int, val from: Int, val end: Int,
    val target: Int, val damage: Int, val born: Int, val due: Int
) {
    // Only for finding a moving muzzle. A loaded shot can fall back to its launch coordinates.
    var sourceId = 0
    var launchRow = 0f
}

internal enum class SiegeEffect { CAST, HEAL, BLAST, GUST, WARD, DUST, IMPACT, VANISH, ICE }
internal data class SiegeSpark(val effect: SiegeEffect, val x: Int, val lane: Int, val at: Int) {
    // Keep a fallen actor for the lifetime of its dust, never on the battlefield or in saves.
    var defeated: SiegeFighter? = null
    var sourceX: Int? = null
    var targetId = -1
    var card: SiegeCard? = null
    var wallLoss = 0
}

internal fun siegeSpot(column: Int) = 100 + column * 200
internal fun siegeRoad(lane: Int) = if (lane == 0) "上路" else "下路"
internal fun siegeSeconds(ticks: Int) = (ticks.coerceAtLeast(0) + 19) / 20

internal class SiegeBattle(val route: SiegeRoute, seed: Long) {
    private val random = BattleRandom(seed)
    private var lastId = 0
    private var orders = 0
    private var homeReady = 0
    private var rivalReady = 0
    var ticks = 0
        private set
    var home = route.integrity
        private set
    var rival = route.integrity
        private set
    var downed = 0
        private set
    var impactCount = 0
        private set
    val units = mutableListOf<SiegeFighter>()
    val shots = mutableListOf<SiegeShot>()
    val sparks = mutableListOf<SiegeSpark>()
    var next = SiegeOrder(route.opening.first(), 0, 940, 48)
        private set

    val seconds get() = siegeSeconds(route.seconds * 20 - ticks)
    val result get() = when {
        home > 0 && rival > 0 && seconds > 0 -> OrbitResult.PLAYING
        home > rival -> OrbitResult.WON
        home < rival -> OrbitResult.LOST
        else -> OrbitResult.DRAW
    }

    fun room(card: SiegeCard, foe: Boolean = false) =
        units.count { it.foe == foe } + card.amount <= SIDE_CAP

    private fun targetable(unit: SiegeFighter, spell: SiegeCard) = unit.hp > 0 &&
        if (spell == WARD) !unit.foe && unit.ward <= ticks else unit.foe

    fun hasTarget(spell: SiegeCard) = units.any { targetable(it, spell) }

    private fun spellTargets(card: SiegeCard, lane: Int, x: Int) = units.filter {
        it.lane == lane && abs(it.x - x) <= card.reach && targetable(it, card)
    }

    fun validAt(card: SiegeCard, lane: Int, column: Int): Boolean {
        if (card.boss || lane !in 0..1 || column !in 0..5 || result != OrbitResult.PLAYING) return false
        return if (card.spell) spellTargets(card, lane, siegeSpot(column)).isNotEmpty()
        else column < 3 && room(card)
    }

    fun place(card: SiegeCard, lane: Int, column: Int): Boolean {
        if (!validAt(card, lane, column)) return false
        val x = siegeSpot(column)
        if (!card.spell) {
            spawn(card, lane, x, false)
            return true
        }
        val effect = when (card) {
            METEOR -> SiegeEffect.BLAST
            GUST -> SiegeEffect.GUST
            WARD -> SiegeEffect.WARD
            else -> error("Unknown spell")
        }
        sparks += SiegeSpark(effect, x, lane, ticks).also { it.card = card }
        for (target in spellTargets(card, lane, x)) {
            if (card == WARD) {
                target.ward = ticks + 80
            } else {
                // A gust travels toward the enemy gate. A fireball pushes away from its centre.
                hurt(target, card.power, if (card == GUST) 0 else x)
                if (card == GUST) {
                    val from = target.x
                    target.x = minOf(LENGTH - 20, target.x + if (target.card.boss) 75 else 196)
                    target.motion.apply {
                        pushedAt = ticks
                        pushedBy = target.x - from
                        previousX = target.x
                    }
                    target.stun = ticks + 20
                }
            }
        }
        sweep()
        return true
    }

    private fun spawn(card: SiegeCard, lane: Int, x: Int, foe: Boolean) {
        repeat(card.amount) { index ->
            val offset = (index - card.amount / 2) * 50
            units += SiegeFighter(++lastId, card, foe, lane, x + offset, ready = ticks + 5, born = ticks)
        }
        sparks += SiegeSpark(SiegeEffect.CAST, x, lane, ticks)
    }

    private fun planNext() {
        orders++
        // Commanders are scripted once. Repeating waves contain ordinary soldiers only.
        val script = route.opening
        val repeats = script.filterNot { it.boss }
        val schedule = script.getOrNull(orders) ?: repeats[(orders - script.size) % repeats.size]
        val pressure = IntArray(2)
        for (unit in units) if (!unit.foe) {
            pressure[unit.lane] += unit.hp * (if (unit.x > 660) 3 else 1)
        }
        val alert = orders % 2 == 0 && pressure.maxOrNull()!! > 0 && !schedule.boss
        val lane = when {
            alert && pressure[0] != pressure[1] -> if (pressure[0] > pressure[1]) 0 else 1
            orders == 1 -> 1
            orders % 3 == 0 -> 1 - next.lane
            else -> random.nextInt(2)
        }
        val threats = units.filter { !it.foe && it.lane == lane }
        val card = when {
            !alert -> schedule
            threats.any { it.card.flying } && !schedule.antiair -> BOW
            threats.any { it.card == RAM } -> PACK
            threats.size >= 3 && MORTAR in script -> MORTAR
            else -> schedule
        }
        val x = when {
            card.boss -> 984
            card.antiair -> 1_024
            alert -> 865
            else -> 785 + random.nextInt(180)
        }
        // The child may stock three answers before deploying. Match that opening
        // reserve with a visible three-unit sequence, then use the regional tempo.
        val gap = when {
            orders < 3 -> 60
            seconds <= 25 -> route.interval * 4 / 5
            else -> route.interval
        }
        next = SiegeOrder(card, lane, x, ticks + gap)
    }

    private fun opponentTurn() {
        if (ticks < next.at) return
        if (!room(next.card, foe = true)) {
            next = next.copy(at = ticks + 10)
            return
        }
        spawn(next.card, next.lane, next.x, true)
        planNext()
    }

    private fun hurt(unit: SiegeFighter, amount: Int, source: Int) {
        impactCount++
        var damage = amount
        if (unit.card == GUARD) damage -= 3
        if (route.field == SiegeField.ARMOUR && unit.x in BRIDGE) damage -= 3
        if (unit.ward > ticks) damage = (damage + 1) / 2
        if (unit.hurt != ticks) unit.motion.wound = 0
        unit.motion.wound += minOf(unit.hp.coerceAtLeast(0), damage.coerceAtLeast(1))
        unit.motion.hitDirection = when {
            unit.x > source -> 1
            unit.x < source -> -1
            else -> -unit.sign
        }
        unit.hp -= damage.coerceAtLeast(1)
        unit.hurt = ticks
    }

    private fun speed(unit: SiegeFighter): Int {
        var n = unit.card.pace * 10
        if (route.field == SiegeField.BREEZE && unit.lane == 0) n = n * 13 / 10
        if (route.field == SiegeField.SLOW && unit.lane == 1 && unit.x in BRIDGE && !unit.card.flying) n /= 2
        if (unit.chill > ticks) n = n * 3 / 5
        // Distribute fractional distance deterministically across ticks.
        return (n * (ticks + 1) / 10 - n * ticks / 10).coerceAtLeast(1)
    }

    private fun shootTower(foe: Boolean) {
        if (ticks < (if (foe) rivalReady else homeReady)) return
        val x = if (foe) LENGTH else 0
        val enemy = units.filter { it.foe != foe && abs(it.x - x) <= TOWER_RANGE }
            .minByOrNull { abs(it.x - x) } ?: return
        shots += SiegeShot(null, foe, enemy.lane, x, enemy.x, enemy.id, 17, ticks, ticks + SIEGE_TURRET_TICKS)
        if (foe) rivalReady = ticks + 19 else homeReady = ticks + 19
    }

    private fun support(unit: SiegeFighter) {
        if (unit.card != MEDIC && unit.card != BARGE) return
        val wounded = units.filter {
            it.foe == unit.foe && it.id != unit.id && it.lane == unit.lane && it.hp in 1 until it.card.hp &&
                abs(unit.x - it.x) <= 260
        }
        val recipients = if (unit.card == MEDIC) wounded.sortedByDescending { it.card.hp - it.hp }.take(1)
            else wounded
        for (friend in recipients) {
            friend.hp = minOf(friend.card.hp, friend.hp + if (unit.card == MEDIC) 10 else 12)
            sparks += SiegeSpark(SiegeEffect.HEAL, friend.x, friend.lane, ticks).also { it.targetId = friend.id }
        }
    }

    private fun act(unit: SiegeFighter): Int {
        val type = unit.card
        val x = unit.x
        if (unit.stun > ticks) return x
        val tower = if (unit.foe) 0 else LENGTH
        var target: SiegeFighter? = null
        var closest = Int.MAX_VALUE
        var approaching: SiegeFighter? = null
        var gapAhead = abs(tower - x)
        if (type != RAM) for (other in units) {
            if (unit.foe == other.foe || unit.lane != other.lane || other.card.flying && !type.antiair) continue
            val gap = abs(x - other.x)
            if (gap < gapAhead && (other.x - x) * unit.sign >= 0) {
                gapAhead = gap
                approaching = other
            }
            if (gap <= type.reach && gap < closest) {
                target = other
                closest = gap
            }
        }
        // Pre-aim at an approaching enemy without altering the simulation's selection.
        unit.motion.aim(unit, target ?: approaching, tower, ticks)
        if (target == null && abs(tower - x) > type.reach) {
            val drift = speed(unit)
            unit.distance = minOf(250, unit.distance + drift)
            return x + unit.sign * drift
        }
        if (ticks < unit.ready) return x
        val period = if (route.field == SiegeField.RUSH && unit.lane == 1)
            type.period * 3 / 4 else type.period
        unit.ready = ticks + period
        unit.strike = ticks
        unit.motion.release()
        val damage = type.power + if (unit.charged) 13 else 0
        unit.distance = 0
        support(unit)
        val end = target?.x ?: tower
        shots += SiegeShot(type, unit.foe, unit.lane, x, end, target?.id ?: 0,
            damage, ticks, ticks + type.flightTicks).also {
                it.sourceId = unit.id
                it.launchRow = unit.motion.rowTo
            }
        return x
    }

    private fun impact(shot: SiegeShot) {
        val type = shot.card
        // The whole volley precedes sweep(). Keep the landing point for area damage,
        // but do not award another hit or freeze an actor already down this tick.
        val tracked = if (shot.target == 0) null else units.firstOrNull { it.id == shot.target }
        val end = tracked?.x ?: shot.end
        val victim = tracked?.takeIf { it.hp > 0 }
        val hitsWall = shot.target == 0 && (if (shot.foe) home else rival) > 0
        val before = home + rival
        if (hitsWall) {
            impactCount++
            if (shot.foe) home = maxOf(0, home - shot.damage)
            else rival = maxOf(0, rival - shot.damage)
        } else if (victim != null) {
            hurt(victim, shot.damage, shot.from)
            if (type == FROST) victim.chill = ticks + 40
        }
        val blast = type == MORTAR || type == FLAGSHIP
        val sweep = type == BLADE || type == ROLLER
        if (blast || sweep) {
            for (other in units) {
                if (other.hp <= 0 || other.id == shot.target || other.lane != shot.lane || other.foe == shot.foe) continue
                if (blast && abs(other.x - end) <= BLAST_RADIUS) hurt(other, shot.damage * 3 / 5, end)
                if (sweep && !other.card.flying && abs(shot.from - other.x) <= checkNotNull(type).reach) {
                    hurt(other, shot.damage, shot.from)
                }
            }
        }
        val effect = when {
            blast -> SiegeEffect.BLAST
            type == FROST -> SiegeEffect.ICE
            sweep -> SiegeEffect.DUST
            else -> SiegeEffect.IMPACT
        }
        if (victim != null || hitsWall || sweep || blast) {
            sparks += SiegeSpark(effect, end, shot.lane, ticks).also {
                if (victim != null || hitsWall) it.targetId = shot.target
                it.sourceX = shot.from
                it.card = type
                it.wallLoss = before - (home + rival)
            }
        }
    }

    private fun sweep() {
        for (i in units.indices.reversed()) {
            val actor = units[i]
            if (actor.hp > 0) continue
            units.removeAt(i)
            if (actor.foe) downed++
            sparks += SiegeSpark(SiegeEffect.VANISH, actor.x, actor.lane, ticks).also { it.defeated = actor }
        }
    }

    private val destinations = IntArray(2 * SIDE_CAP)
    fun step() {
        if (result != OrbitResult.PLAYING) return
        ticks++
        sparks.removeAll { ticks - it.at >= 11 }
        val iterator = shots.iterator()
        while (iterator.hasNext()) {
            val shot = iterator.next()
            if (shot.due <= ticks) {
                impact(shot)
                iterator.remove()
            }
        }
        sweep()
        // Resolve the whole volley before checking the result, including the last tick.
        if (result != OrbitResult.PLAYING) return
        opponentTurn()
        shootTower(false)
        shootTower(true)
        // All fighters observe the same positions, even when both enter range together.
        for (i in units.indices) destinations[i] = act(units[i])
        for (i in units.indices) {
            val unit = units[i]
            unit.motion.moved(unit.x, destinations[i], ticks)
            unit.x = destinations[i]
        }
        siegeRows(units)
    }

    fun save(out: BattleWriter) = with(out) {
        writeLong(random.state)
        writeInt(lastId)
        writeInt(orders)
        writeInt(homeReady)
        writeInt(rivalReady)
        writeInt(ticks)
        writeInt(home)
        writeInt(rival)
        writeInt(downed)
        enum(next.card)
        writeInt(next.lane)
        writeInt(next.x)
        writeInt(next.at)
        items(units) {
            writeInt(it.id); enum(it.card); writeBoolean(it.foe); writeInt(it.lane)
            writeInt(it.x); writeInt(it.hp); writeInt(it.ready); writeInt(it.distance)
            writeInt(it.chill); writeInt(it.stun); writeInt(it.ward)
            writeInt(it.strike); writeInt(it.hurt); writeInt(it.born)
        }
        items(shots) {
            enumOrNull(it.card); writeBoolean(it.foe); writeInt(it.lane); writeInt(it.from)
            writeInt(it.end); writeInt(it.target); writeInt(it.damage); writeInt(it.born); writeInt(it.due)
        }
        items(sparks) { enum(it.effect); writeInt(it.x); writeInt(it.lane); writeInt(it.at) }
    }

    fun restore(input: BattleReader) = with(input) {
        random.state = readLong()
        lastId = readInt()
        orders = readInt()
        homeReady = readInt()
        rivalReady = readInt()
        ticks = readInt()
        home = readInt()
        rival = readInt()
        downed = readInt()
        next = SiegeOrder(enum(), readInt(), readInt(), readInt())
        require(ticks in 0..route.seconds * 20 && home in 0..route.integrity && rival in 0..route.integrity)
        require(lastId in 0..500 && orders in 0..100 && downed in 0..lastId)
        require(!next.card.spell && next.lane in 0..1 && next.x in 600..LENGTH && next.at >= ticks)
        units.clear()
        units.addAll(items {
            SiegeFighter(readInt(), enum(), readBoolean(), readInt(), readInt(), readInt(),
                readInt(), readInt(), readInt(), readInt(), readInt(), readInt(), readInt(), readInt()).also {
                require(it.id in 1..lastId && it.lane in 0..1 && it.x in 0..LENGTH &&
                    it.hp in 1..it.card.hp && (it.foe || !it.card.boss) && it.distance in 0..250)
            }
        })
        require(units.map { it.id }.distinct().size == units.size)
        require(units.count { it.foe } <= SIDE_CAP && units.count { !it.foe } <= SIDE_CAP)
        shots.clear()
        shots.addAll(items {
            SiegeShot(enumOrNull(), readBoolean(), readInt(), readInt(), readInt(), readInt(),
                readInt(), readInt(), readInt()).also {
                require(it.lane in 0..1 && it.from in 0..LENGTH && it.end in 0..LENGTH &&
                    it.target in 0..lastId && it.damage in 1..99 && it.born in 0..ticks && it.due in ticks + 1..ticks + 6)
            }
        })
        sparks.clear()
        sparks.addAll(items {
            SiegeSpark(enum(), readInt(), readInt(), readInt()).also {
                require(it.lane in 0..1 && it.x in 0..LENGTH && it.at in ticks - 10..ticks)
            }
        })
    }

    companion object {
        const val LENGTH = 1200
        const val SIDE_CAP = 18
        const val TOWER_RANGE = 312
        const val BLAST_RADIUS = 133
        val BRIDGE = 435..765
    }
}
