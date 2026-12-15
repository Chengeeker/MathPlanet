package com.game.maths

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.random.Random

internal const val HAMMER_USES = 2
internal const val VASE_DEFEATS = 3
private const val VASE_ANSWERS = 5
private const val WAVE_ANSWERS = 10
private const val WAVE_DURATION_MS = 150_000L

/** Regular delivery excludes emergency pots, vase rewards and mech counters. */
internal enum class DefenseRule(val title: String, val help: String, val rotation: List<DefensePlant>,
                                val deliveryMs: Long) {
    BOWLING("坚果保龄球", "点一行发射。普通坚果碰敌换行，遇到路障先撞掉帽子，再来一颗才能击倒。爆炸坚果清除周围约 3×3 格的敌人。击倒 10 个过关。",
        listOf(DefensePlant.WALL, DefensePlant.WALL, DefensePlant.CHERRY, DefensePlant.WALL), 5_500),
    TAP("锤僵尸", "每张星锤能敲 $HAMMER_USES 次，点空不扣次数。敲中 15 个敌人过关。",
        listOf(DefensePlant.GRAVE), 8_000),
    MINI("小僵尸大麻烦", "小敌成群出现，泳池已有荷叶。答对 $WAVE_ANSWERS 题并守住两波进攻。",
        listOf(DefensePlant.PEA, DefensePlant.WALL, DefensePlant.PEA, DefensePlant.SQUASH,
            DefensePlant.DOUBLE, DefensePlant.LILYPAD, DefensePlant.PEA, DefensePlant.CHERRY), 8_000),
    VASE("砸罐子", "绿色罐子里有卡片，灯笼草能照亮附近的罐子。答对 $VASE_ANSWERS 题，用植物击倒至少 $VASE_DEFEATS 个敌人，砸完罐子并清场。",
        listOf(DefensePlant.PLANTERN, DefensePlant.SQUASH, DefensePlant.DOUBLE, DefensePlant.CHERRY), 6_000),
    RAID("屋顶空袭", "留意空降准星，提前备好投手和樱桃炸弹。答对 $WAVE_ANSWERS 题并守到最后。",
        listOf(DefensePlant.CABBAGE, DefensePlant.CHERRY, DefensePlant.KERNEL, DefensePlant.CABBAGE,
            DefensePlant.FLOWERPOT, DefensePlant.KERNEL, DefensePlant.SQUASH), 7_500),
    DAY("白天传送带", "先布置射手，再用坚果阻挡敌人。答对 $WAVE_ANSWERS 题并守住全场。",
        listOf(DefensePlant.PEA, DefensePlant.DOUBLE, DefensePlant.WALL, DefensePlant.PEA,
            DefensePlant.MINE, DefensePlant.SNOW, DefensePlant.WALL, DefensePlant.CHERRY), 9_000),
    NIGHT("黑夜传送带", "用大喷菇穿透护具，樱桃炸弹清理密集目标。答对 $WAVE_ANSWERS 题并守住全场。",
        listOf(DefensePlant.FUME, DefensePlant.DOUBLE, DefensePlant.WALL, DefensePlant.PUFF,
            DefensePlant.CHERRY, DefensePlant.FUME, DefensePlant.ICE), 8_000),
    POOL("泳池传送带", "泳池预铺荷叶。补充水路火力，留下火爆辣椒清整行。答对 $WAVE_ANSWERS 题并守住全场。",
        listOf(DefensePlant.THREEPEATER, DefensePlant.PEA, DefensePlant.WALL, DefensePlant.LILYPAD,
            DefensePlant.JALAPENO, DefensePlant.PEA, DefensePlant.SQUASH, DefensePlant.DOUBLE), 9_000),
    STORM("浓雾传送带", "雾幕会周期性散开，灯笼草能持续照亮附近。注意水路和空中。答对 $WAVE_ANSWERS 题并守住全场。",
        listOf(DefensePlant.THREEPEATER, DefensePlant.CACTUS, DefensePlant.PLANTERN, DefensePlant.PEA,
            DefensePlant.LILYPAD, DefensePlant.JALAPENO, DefensePlant.CACTUS, DefensePlant.WALL), 8_500),
    FINALE("决战僵王博士", "用投手守住各行，机甲低头时自动集火。火球用寒冰菇，冰球用同一行的火爆辣椒。击败机甲并清场。",
        listOf(DefensePlant.CABBAGE, DefensePlant.KERNEL, DefensePlant.MELON, DefensePlant.FLOWERPOT, DefensePlant.CABBAGE), 7_000);

    fun label(plant: DefensePlant): String = when (this) {
        BOWLING -> plant.bowlingKind.title
        TAP -> "星锤 ×$HAMMER_USES"
        else -> plant.title
    }

    companion object {
        fun forLevel(id: Int) = when (id) {
            5 -> BOWLING
            10 -> DAY
            15 -> TAP
            20 -> NIGHT
            25 -> MINI
            30 -> POOL
            35 -> VASE
            40 -> STORM
            45 -> RAID
            50 -> FINALE
            else -> null
        }
    }
}

internal class SupplyCard(val plant: DefensePlant, val arrivedAt: Long,
                          val tool: GardenTool? = null, val attacker: ZombieKind? = null,
                          val price: Int = 0) {
    var problem: MathProblem? = null
    // A partial use changes neither the selected card nor its belt position.
    // Observe the counters directly so the label and accessibility text update together.
    var unlocked by mutableStateOf(false)
    var mistakes by mutableIntStateOf(0)
    var uses by mutableIntStateOf(tool?.charges ?: if (plant == DefensePlant.GRAVE) HAMMER_USES else 1)
    fun label(rule: DefenseRule): String {
        val name = tool?.title ?: attacker?.title ?: rule.label(plant)
        return when {
            price > 0 && tool == null -> "$name · ☀ $price"
            price > 0 -> "$name · $price"
            tool != null && tool.charges > 1 -> "$name ×$uses"
            rule == DefenseRule.TAP -> "星锤 ×$uses"
            else -> name
        }
    }
}

internal enum class NutKind(val title: String) { NORMAL("普通坚果"), EXPLOSIVE("爆炸坚果"), GIANT("贯穿巨球") }

// Reuse the two existing deck slots only in bowling. Neither deploys its normal plant.
internal val DefensePlant.bowlingKind: NutKind
    get() = when (this) {
        DefensePlant.WALL -> NutKind.NORMAL
        DefensePlant.CHERRY -> NutKind.EXPLOSIVE
        DefensePlant.TALLNUT -> NutKind.GIANT
        else -> error("Invalid bowling card")
    }

internal class RollingNut(var row: Int, val kind: NutKind) {
    var x = .2f
        private set
    private var fromLane = row.toFloat()
    private var bounceMs = 0L
    private var contactMs = 0L
    private val hitIds = mutableSetOf<Long>()
    val compression get() = contactMs / 85f
    val lane get() = row + (fromLane - row) * bounceMs / 360f
    val lift: Float get() {
        val t = bounceMs / 360f
        return 4f * t * (1f - t)
    }

    // During contact the nut still overlaps its last target. Keep the hit set
    // so that loading here cannot hit that target a second time.
    fun save(out: BattleWriter) = with(out) {
        writeInt(row)
        enum(kind)
        writeFloat(x)
        writeFloat(fromLane)
        writeLong(bounceMs)
        writeLong(contactMs)
        items(hitIds) { writeLong(it) }
    }

    companion object {
        fun restore(input: BattleReader) = with(input) {
            val nut = RollingNut(readInt(), enum<NutKind>())
            nut.x = readFloat()
            nut.fromLane = readFloat()
            nut.bounceMs = readLong()
            nut.contactMs = readLong()
            nut.hitIds.addAll(items { readLong() })
            require(nut.row in 0..4 && nut.x.isFinite() && nut.fromLane.isFinite())
            require(nut.bounceMs in 0L..360L && nut.contactMs in 0L..85L)
            nut
        }
    }

    fun advance(dt: Long, enemies: List<DefenseZombieUnit>): DefenseZombieUnit? {
        // Hold the point of contact, then sweep the diagonal path even on a slow frame.
        var left = dt - minOf(dt, contactMs)
        contactMs = (contactMs - dt).coerceAtLeast(0)
        while (left > 0) {
            val step = minOf(16L, left)
            val next = x + step * .004f
            bounceMs = (bounceMs - step).coerceAtLeast(0)
            var closest: DefenseZombieUnit? = null
            for (enemy in enemies) {
                if (enemy.totalHealth <= 0 || enemy.id in hitIds || abs(enemy.row - lane) > .5f ||
                    enemy.x !in (x - .3f)..(next + .5f)) continue
                if (closest == null || enemy.x < closest.x) closest = enemy
            }
            if (closest != null) {
                hitIds.add(closest.id)
                x = (closest.x - .5f).coerceIn(x, next)
                contactMs = 85L
                return closest
            }
            x = next
            left -= step
        }
        return null
    }

    fun rebound(destination: Int) {
        fromLane = lane
        row = destination
        bounceMs = 360L
    }
}

internal data class StarVase(val row: Int, val col: Int, val card: DefensePlant?, val marked: Boolean,
                             val enemy: ZombieKind = if (row == 2) ZombieKind.YETI else ZombieKind.DRIFTER)
internal data class AirDrop(val row: Int, val col: Int, val due: Long, val thief: Boolean)

internal enum class OrbKind(val label: String, val counter: DefensePlant) {
    FIRE("火球", DefensePlant.ICE), ICE("冰球", DefensePlant.JALAPENO)
}

/** A fixed multi-lane target. It never enters the walkers list or the bite, swallow and mower code. */
internal class RoofMech(val maxHealth: Int = 6_400) {
    companion object {
        const val ORB_START_X = 7.4f
        const val CHARGE_MS = 5_000L
        private const val ROLL_MS = 10_000L
    }

    var health = maxHealth
        private set
    val phase get() = 1 + (4 * (maxHealth - health) / maxHealth).coerceAtMost(3)
    var cycle = 0
        private set
    var row = 2
        private set
    var kind = OrbKind.FIRE
        private set
    var warningMs = 0L
        private set
    private var rollRemainingMs = 0L
    val ballX: Float? get() = if (rollRemainingMs == 0L) null else orbPosition()
    // The emitter sits in front of the cockpit. Ease into the logical track
    // before reaching the centre of the rightmost plantable tile (6.5).
    val visibleOrbX: Float get() {
        val x = ballX ?: ORB_START_X
        return if (x <= 6.5f) x else 6.5f + (x - 6.5f) * .4f
    }
    private fun orbPosition() = MOWER_START_X + (ORB_START_X - MOWER_START_X) * rollRemainingMs / ROLL_MS
    var exposedMs = 0L
        private set
    var hitMs = 0L
        private set
    var staggerMs = 0L
        private set
    var stompRow: Int? = null
        private set
    var stompMs = 0L
        private set
    private var nextCast = 12_000L
    val castStartedAtMs get() = nextCast - 25_000L
    val remainingFraction get() = health.toFloat() / maxHealth
    val remainingPercent get() = (health * 100 + maxHealth - 1) / maxHealth
    var damageTrail = 1f
        private set
    private var trailDelay = 0L
    private var nextSummon = 7_000L
    private var marked = false
    private var summons = 0
    val active get() = warningMs > 0 || rollRemainingMs > 0
    val vulnerable get() = health > 0 && exposedMs > 0

    fun save(out: BattleWriter) = with(out) {
        writeInt(health)
        writeInt(cycle)
        writeInt(row)
        enum(kind)
        writeLong(warningMs)
        writeLong(rollRemainingMs)
        writeLong(exposedMs)
        writeLong(hitMs)
        writeLong(staggerMs)
        optional(stompRow) { writeInt(it) }
        writeLong(stompMs)
        writeLong(nextCast)
        writeFloat(damageTrail)
        writeLong(trailDelay)
        writeLong(nextSummon)
        writeBoolean(marked)
        writeInt(summons)
    }

    fun restore(input: BattleReader) = with(input) {
        health = readInt()
        cycle = readInt()
        row = readInt()
        kind = enum<OrbKind>()
        warningMs = readLong()
        rollRemainingMs = readLong()
        exposedMs = readLong()
        hitMs = readLong()
        staggerMs = readLong()
        stompRow = optional { readInt() }
        stompMs = readLong()
        nextCast = readLong()
        damageTrail = readFloat()
        trailDelay = readLong()
        nextSummon = readLong()
        marked = readBoolean()
        summons = readInt()
        require(health in 0..maxHealth && row in 0..4)
        stompRow?.let { require(it in 0..4) }
        require(warningMs in 0L..CHARGE_MS && rollRemainingMs in 0L..ROLL_MS && damageTrail in 0f..1f)
    }

    fun hit(amount: Int): Boolean {
        if (!vulnerable) return false
        health = (health - amount).coerceAtLeast(0)
        hitMs = 160
        if (trailDelay == 0L) trailDelay = 380L
        if (health == 0) {
            rollRemainingMs = 0
            warningMs = 0
            exposedMs = 0
            stompRow = null
        }
        return true
    }

    fun counter(game: DefenseEngine) {
        game.explosions += DefenseExplosion(row, visibleOrbX, radiusCells = 1.1f,
            kind = if (kind == OrbKind.FIRE) DefenseEffectKind.FREEZE else DefenseEffectKind.BLAST)
        rollRemainingMs = 0
        warningMs = 0
        staggerMs = 3_000
        exposedMs += staggerMs
    }

    fun step(game: DefenseEngine, dt: Long, random: Random, supply: SpecialBattle) {
        if (health == 0) return
        val time = game.elapsedMs
        hitMs = (hitMs - dt).coerceAtLeast(0)
        trailDelay = (trailDelay - dt).coerceAtLeast(0)
        if (trailDelay == 0L) damageTrail = maxOf(remainingFraction, damageTrail - dt * .00024f)
        staggerMs = (staggerMs - dt).coerceAtLeast(0)
        exposedMs = (exposedMs - dt).coerceAtLeast(0)
        if (time >= nextSummon) {
            val lane = (summons * 2 + 2) % 5
            val type = when {
                phase >= 3 && summons % 4 == 3 -> ZombieKind.HEAVY
                phase >= 2 && summons % 2 == 1 -> ZombieKind.SHELL
                else -> ZombieKind.DRIFTER
            }
            game.specialEnemy(type, lane, 7.1f)
            if (phase == 3 || maxHealth > 6_400 && phase >= 2)
                game.specialEnemy(ZombieKind.DRIFTER, (lane + 1) % 5, 7.1f)
            summons++
            nextSummon = time + when (phase) { 2 -> 10_000L; 3 -> 9_000L; else -> 13_000L }
        }
        if (stompRow != null) {
            stompMs -= dt
            if (stompMs <= 0) {
                val target = checkNotNull(stompRow)
                game.plants.removeAll { it.row == target && it.col in 4..6 }
                game.explosions += DefenseExplosion(target, 5.5f, radiusCells = 1.4f)
                stompRow = null
            }
        }
        if (!marked && time >= nextCast - 8_000L) {
            marked = true
            kind = if (cycle % 2 == 0) OrbKind.FIRE else OrbKind.ICE
            row = random.nextInt(5)
            if (phase in 2..3) {
                stompRow = game.plants.firstOrNull { it.col in 4..6 }?.row
                stompMs = 3_500
            }
        }
        if (time >= nextCast) {
            marked = false
            cycle++
            warningMs = CHARGE_MS
            exposedMs = 12_000
            nextCast = time + 25_000L
        } else if (warningMs > 0) {
            val remaining = warningMs - dt
            warningMs = remaining.coerceAtLeast(0)
            if (remaining <= 0) rollRemainingMs = ROLL_MS + remaining
        } else if (rollRemainingMs > 0) {
            val x = orbPosition()
            rollRemainingMs = (rollRemainingMs - dt).coerceAtLeast(0)
            val next = orbPosition()
            game.plants.removeAll { it.row == row && it.col + .5f in next..x }
            if (rollRemainingMs == 0L) game.mowerRows.remove(row)
        }
        if (marked || active) supply.ensureCounter(kind.counter, time)
    }
}

internal class SpecialBattle(val rule: DefenseRule, private val random: Random, val level: GardenLevel? = null) {
    val cards = mutableListOf<SupplyCard>()
    val nuts = mutableListOf<RollingNut>()
    val vases = mutableListOf<StarVase>()
    val mech = if (rule == DefenseRule.FINALE) RoofMech(if (level == null) 6_400 else 7_600) else null
    var drop: AirDrop? = null
        private set
    var picked: SupplyCard? = null
    var hits = 0
        private set
    private var issued = 0
    private var nextCardAt = 0L
    private var started = false
    val vasesOpened get() = started && rule == DefenseRule.VASE && vases.isEmpty()
    private var replaceCounterAt = 0L
    private var nextEnemyAt = if (rule == DefenseRule.TAP) 2_000L else 5_000L
    private var enemies = 0
    private var nextDropAt = 18_000L
    private var drops = 0
    var practiceRow: Int? = null
        private set
    private var practiceAt = 0L
    fun practiceSeconds(game: DefenseEngine) = secondsUntil(practiceAt, game.elapsedMs)
    fun secondsLeft(game: DefenseEngine) = secondsUntil(WAVE_DURATION_MS, game.elapsedMs)
    val usesWaves = rule in listOf(DefenseRule.DAY, DefenseRule.NIGHT, DefenseRule.POOL,
        DefenseRule.STORM, DefenseRule.RAID, DefenseRule.MINI)
    val actionOnly get() = rule == DefenseRule.BOWLING || rule == DefenseRule.TAP
    val goal get() = when (level?.task) {
        GardenTask.GIANT_BOWL, GardenTask.HAMMER -> 18
        GardenTask.BOWL -> 12
        else -> when (rule) {
        DefenseRule.BOWLING -> 10
        DefenseRule.TAP -> 15
        DefenseRule.VASE -> VASE_ANSWERS
        else -> WAVE_ANSWERS
        }
    }
    val customSupply get() = level != null && !actionOnly && mech == null
    // Persistent choices stay in place. Collected rewards form an inventory.
    // Only a timed supply stream has a moving track and incoming cards.
    val fixedDeck = when (level?.task) {
        GardenTask.BREACH, GardenTask.RESERVE, GardenTask.AQUARIUM,
        GardenTask.SWAP, GardenTask.TWIST, GardenTask.REELS -> true
        else -> false
    }
    val conveyor = !fixedDeck && rule != DefenseRule.VASE && level?.task != GardenTask.RAIN

    fun save(out: BattleWriter) = with(out) {
        enum(rule)
        writeBoolean(started)
        writeInt(hits)
        writeInt(issued)
        writeLong(nextCardAt)
        writeLong(replaceCounterAt)
        writeLong(nextEnemyAt)
        writeInt(enemies)
        writeLong(nextDropAt)
        writeInt(drops)
        optional(practiceRow) { writeInt(it) }
        writeLong(practiceAt)
        optional(drop) {
            writeInt(it.row)
            writeInt(it.col)
            writeLong(it.due)
            writeBoolean(it.thief)
        }
        items(cards) { card ->
            enum(card.plant)
            writeLong(card.arrivedAt)
            enumOrNull(card.tool)
            enumOrNull(card.attacker)
            writeInt(card.price)
            optional(card.problem) { problem(it) }
            writeBoolean(card.unlocked)
            writeInt(card.mistakes)
            writeInt(card.uses)
        }
        // Identical supplies can each carry a different problem and use count.
        optional(picked) { card ->
            val index = cards.indexOf(card)
            require(index >= 0)
            writeInt(index)
        }
        items(nuts) { it.save(out) }
        items(vases) {
            writeInt(it.row)
            writeInt(it.col)
            enumOrNull(it.card)
            writeBoolean(it.marked)
            enum(it.enemy)
        }
        mech?.save(out)
    }

    fun restore(input: BattleReader) = with(input) {
        require(enum<DefenseRule>() == rule)
        started = readBoolean()
        hits = readInt()
        issued = readInt()
        nextCardAt = readLong()
        replaceCounterAt = readLong()
        nextEnemyAt = readLong()
        enemies = readInt()
        nextDropAt = readLong()
        drops = readInt()
        practiceRow = optional { readInt() }
        practiceAt = readLong()
        drop = optional { AirDrop(readInt(), readInt(), readLong(), readBoolean()) }
        practiceRow?.let { require(it in 0..4) }
        drop?.let { require(it.row in 0..4 && it.col in 0..8) }
        cards.clear()
        cards.addAll(items {
            val card = SupplyCard(enum<DefensePlant>(), readLong(), enumOrNull<GardenTool>(),
                enumOrNull<ZombieKind>(), readInt())
            card.problem = optional { problem() }
            card.unlocked = readBoolean()
            card.mistakes = readInt()
            card.uses = readInt()
            require(card.uses > 0 && card.price >= 0 && card.mistakes >= 0)
            card
        })
        picked = optional { requireNotNull(cards.getOrNull(readInt())) }
        nuts.clear()
        nuts.addAll(items { RollingNut.restore(input) })
        vases.clear()
        vases.addAll(items {
            val vase = StarVase(readInt(), readInt(), enumOrNull<DefensePlant>(), readBoolean(), enum<ZombieKind>())
            require(vase.row in 0..4 && vase.col in 0..8)
            vase
        })
        mech?.restore(input)
    }

    fun start(game: DefenseEngine) {
        if (started) return
        started = true
        if (customSupply) return
        if (rule == DefenseRule.TAP) {
            game.gravestones.clear()
            repeat(5) { game.gravestones += it to (5 + it % 3) }
        }
        if (game.battlefield.hasPool) for (row in game.battlefield.waterRows) {
            for (col in 0..1) game.plants += DefensePlantUnit(DefensePlant.LILYPAD, row, col)
        }
        if (rule == DefenseRule.VASE) {
            for (r in 0..4) {
                val rewards = listOf(DefensePlant.DOUBLE, DefensePlant.SQUASH, null).shuffled(random)
                rewards.forEachIndexed { i, plant -> vases += StarVase(r, i + 5, plant, plant == DefensePlant.DOUBLE) }
            }
        }
        repeat(if (rule == DefenseRule.VASE) 1 else 3) { deliver(0L) }
    }

    private fun deliver(time: Long) {
        val rotation = if (level?.task == GardenTask.GIANT_BOWL) level.deck else rule.rotation
        cards += SupplyCard(rotation[issued++ % rotation.size], time)
        nextCardAt = time + if (level?.task == GardenTask.GIANT_BOWL) 4_500 else rule.deliveryMs
    }

    fun ensureCounter(type: DefensePlant, time: Long) {
        if (time < replaceCounterAt || cards.firstOrNull()?.plant == type) return
        // Keep an unused counter's question and unlock, even when the next attack brings it back up.
        val index = cards.indexOfFirst { it.plant == type }
        val counter = if (index >= 0) cards.removeAt(index) else SupplyCard(type, time)
        cards.add(0, counter)
    }

    fun discard(card: SupplyCard, time: Long) {
        val index = cards.indexOf(card)
        if (index < 0) return
        if (picked === card) picked = null
        if (fixedDeck && (card.tool != null || card.attacker != null || level?.task == GardenTask.RESERVE || !card.unlocked)) {
            // Keep neighbours and their pending questions intact, even on a nightmare miss.
            cards[index] = SupplyCard(card.plant, time, card.tool, card.attacker, card.price)
            return
        }
        cards.removeAt(index)
        if (customSupply && !card.unlocked && level?.task != GardenTask.RAIN)
            cards += SupplyCard(card.plant, time)
        if (mech != null && card.plant in listOf(DefensePlant.ICE, DefensePlant.JALAPENO))
            replaceCounterAt = time + 2_000
        // Spending a card must not turn every conveyor into a three-second conveyor.
        if (!card.unlocked || rule == DefenseRule.VASE)
            nextCardAt = minOf(nextCardAt, time + 3_000L)
    }

    fun reveal(game: DefenseEngine, vase: StarVase): String {
        vases.remove(vase)
        game.explosions += DefenseExplosion(vase.row, vase.col + .5f, radiusCells = .5f)
        if (vase.card != null) {
            cards.add(0, SupplyCard(vase.card, game.elapsedMs))
            return "找到${vase.card.title}，点卡答题"
        }
        val enemy = game.specialEnemy(vase.enemy, vase.row, vase.col + .5f)
        if (enemy.type == ZombieKind.JACK) enemy.boxOpensMs = 0L
        return "罐子里有僵尸，守住第 ${vase.row + 1} 行"
    }

    fun strike(game: DefenseEngine, target: DefenseZombieUnit) {
        target.armor = 0
        target.health = 0
        hits++
        if (rule == DefenseRule.TAP) game.explosions += DefenseExplosion(target.row, target.x, radiusCells = .55f)
    }

    fun recordVaseDefeat() {
        if (rule == DefenseRule.VASE) hits++
    }

    // A missed vase enemy can leave via a cleaner or retreat. Give the player another
    // opportunity with a visible lane and time to plant, without credit for either exit.
    private fun prepareExtraTarget(game: DefenseEngine) {
        if (vases.isNotEmpty() || hits >= VASE_DEFEATS || game.zombies.isNotEmpty()) return
        val row = practiceRow
        if (row == null) {
            practiceRow = enemies++ % game.battlefield.rowCount
            practiceAt = game.elapsedMs + 8_000
        } else if (game.elapsedMs >= practiceAt) {
            game.specialEnemy(ZombieKind.DRIFTER, row, 8.8f)
            practiceRow = null
        }
    }

    fun step(game: DefenseEngine, dt: Long) {
        if (customSupply) return
        val time = game.elapsedMs
        val needsPot = game.battlefield.roof && time >= nextCardAt &&
            cards.none { it.plant == DefensePlant.FLOWERPOT } &&
            game.plants.none { pot -> pot.type == DefensePlant.FLOWERPOT && game.plants.none {
                it.row == pot.row && it.col == pot.col && it.stackLayer > 0
            } }
        if (needsPot) {
            cards.add(0, SupplyCard(DefensePlant.FLOWERPOT, time))
            nextCardAt = time + rule.deliveryMs
        }
        if (time >= nextCardAt && cards.size < 8 &&
            (rule != DefenseRule.VASE || cards.isEmpty())) deliver(time)
        mech?.step(game, dt, random, this)
        if (rule == DefenseRule.VASE) {
            // A full belt of unlocked rewards cannot supply the last question.
            if (vasesOpened && game.answeredCorrectly < goal && cards.all { it.unlocked })
                cards.add(0, SupplyCard(DefensePlant.SQUASH, time))
            prepareExtraTarget(game)
        }
        if (rule == DefenseRule.RAID && time >= nextDropAt && time < 145_000L && drop == null) {
            val target = game.plants.firstOrNull { it.stackLayer > 0 }
            drop = AirDrop(target?.row ?: random.nextInt(5), target?.col ?: 2, time + 5_000, drops++ % 2 == 0)
            // The 119-second flag wave needs its own response window.
            nextDropAt = time + 27_000L
        }
        drop?.let { event ->
            if (time >= event.due) {
                if (event.thief) {
                    game.specialEnemy(ZombieKind.BUNGEE, event.row, event.col + 1.1f).apply {
                        targetRow = event.row
                        targetCol = event.col
                    }
                } else game.specialEnemy(ZombieKind.DRIFTER, event.row, event.col + .5f)
                drop = null
            }
        }
        if (!actionOnly) return
        if (time >= nextEnemyAt && hits < goal) {
            val tap = rule == DefenseRule.TAP
            val grave = if (tap) game.gravestones.randomOrNull(random) else null
            val row = grave?.first ?: random.nextInt(5)
            val x = grave?.second?.plus(.5f) ?: 8.8f
            val giant = level?.task == GardenTask.GIANT_BOWL
            val kind = when {
                giant && enemies % 5 == 3 -> ZombieKind.HEAVY
                tap && level != null && enemies % 3 == 2 -> ZombieKind.DASHER
                !tap && enemies % 4 == 3 -> ZombieKind.SHELL
                else -> ZombieKind.DRIFTER
            }
            game.specialEnemy(kind, row, x)
            enemies++
            nextEnemyAt = time + if (tap || giant) 5_000L else if (level != null) 6_500L else 7_500L
        }
        val rolling = nuts.iterator()
        while (rolling.hasNext()) {
            val nut = rolling.next()
            val target = nut.advance(dt, game.zombies)
            if (target == null) {
                if (nut.x > 9.4f) rolling.remove()
                continue
            }
            game.nutImpact(target, nut.kind)
            if (nut.kind == NutKind.GIANT) {
                hits++
            } else if (nut.kind == NutKind.EXPLOSIVE) {
                game.zombies.filter { it.totalHealth > 0 && abs(it.row - target.row) <= 1 && abs(it.x - target.x) <= 1.5f }
                    .forEach { strike(game, it) }
                rolling.remove()
            } else {
                if (target.totalHealth <= 0) hits++
                nut.rebound(when (target.row) { 0 -> 1; 4 -> 3; else -> target.row + if (random.nextBoolean()) 1 else -1 })
            }
        }
    }

    fun won(game: DefenseEngine): Boolean = when {
        actionOnly -> hits >= goal
        mech != null -> mech.health == 0 && game.zombies.isEmpty()
        rule == DefenseRule.VASE -> vasesOpened && game.question == null && hits >= VASE_DEFEATS &&
            game.answeredCorrectly >= goal && game.zombies.isEmpty()
        else -> secondsLeft(game) == 0L && game.zombies.isEmpty() && game.answeredCorrectly >= goal
    }
}

internal fun secondsUntil(at: Long, now: Long) = ((at - now).coerceAtLeast(0L) + 999L) / 1000L

/** A card can move on the belt. Highlight the actual instance carrying the unfinished problem. */
internal fun List<SupplyCard>.lockedCard() =
    firstOrNull { !it.unlocked && it.problem != null } ?: firstOrNull { !it.unlocked }

internal fun SpecialBattle.promptRow(game: DefenseEngine): Int? =
    if (game.finished || game.question != null) null else practiceRow ?: game.garden?.promptRow(game)

internal fun SpecialBattle.promptCard(game: DefenseEngine): SupplyCard? {
    if (game.finished || game.question != null || game.garden?.resting == true) return null
    val run = game.garden
    return when {
        rule == DefenseRule.VASE -> {
            val answers = run?.answersLeft(game) ?: (goal - game.answeredCorrectly)
            val kills = run?.killsLeft() ?: (VASE_DEFEATS - hits)
            if (answers > 0 && (vases.isNotEmpty() && picked == null ||
                    vasesOpened && kills <= 0 && game.zombies.isEmpty())) cards.lockedCard() else null
        }
        run?.arcade != null -> run.arcade.promptCard(game)
        run == null && usesWaves && secondsLeft(game) == 0L && game.zombies.isEmpty() &&
            game.answeredCorrectly < goal -> cards.lockedCard()
        else -> null
    }
}

internal fun SpecialBattle.answerHint(left: Int, ending: String = "过关"): String = when {
    cards.any { !it.unlocked } -> "点金框里的卡，再答对 ${left} 题就$ending"
    rule == DefenseRule.VASE -> "还差 ${left} 题，正在补发锁卡"
    cards.size >= 8 -> "还差 ${left} 题，先用一张卡腾位置"
    else -> "还差 ${left} 题，等新卡到达再答题"
}

internal fun SpecialBattle.vaseHint(game: DefenseEngine): String {
    val run = game.garden
    val answers = run?.answerGoal ?: goal
    val kills = run?.killGoal ?: VASE_DEFEATS
    val missing = run?.answersLeft(game) ?: (answers - game.answeredCorrectly).coerceAtLeast(0)
    val needed = run?.killsLeft() ?: (kills - hits).coerceAtLeast(0)
    if (vases.isNotEmpty()) {
        val left = "剩 ${vases.size} 个罐子"
        if (picked != null) return "$left · 先种下或取消选卡"
        val action = if (vases.size <= 5 && missing > 0 && cards.any { !it.unlocked })
            "点金框先解锁卡" else "植物击倒${kills - needed}/$kills"
        return "$left · 答对${answers - missing}/$answers · $action"
    }
    if (game.zombies.isNotEmpty()) return "罐子全开！还剩 ${game.zombies.size} 个敌人"
    if (needed > 0) {
        val row = practiceRow ?: run?.nextEnemy?.row
        val seconds = run?.nextEnemy?.let { secondsUntil(it.at, game.elapsedMs) } ?: practiceSeconds(game)
        val target = if (row == null) "准备补防" else "第${row + 1}行${seconds}秒后来敌"
        return "还差${needed}次植物击倒 · $target"
    }
    if (missing > 0) return answerHint(missing, if (level?.endless == true) "过盘" else "过关")
    return "罐子全开！已清场"
}
