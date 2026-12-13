package com.game.maths

import com.game.maths.DefensePlant.*
import com.game.maths.GardenTask.*
import com.game.maths.GardenTool.*
import kotlin.math.abs
import kotlin.random.Random

internal data class SeedDrop(val row: Int, val col: Int, val type: DefensePlant, val at: Long) {
    fun lane(now: Long) = (row + .5f - (1f - (now - at) / 2_500f).coerceAtLeast(0f) * (row + .5f))
}

internal class GardenFish(val row: Int, val phase: Int, val born: Long) {
    var fed = born
    var nextBubble = Long.MAX_VALUE
    var bubble = false
    fun x(now: Long): Float {
        val t = ((now - born + phase * 1800L) % 28_000L) / 2000f
        return 1f + abs(7f - t)
    }
}

internal class GardenArcade(private val level: GardenLevel, private val random: Random) {
    val task = level.task
    val match = if (task == SWAP || task == TWIST) GardenMatch(task == TWIST, random) else null
    val starCells = setOf(0 to 3, 1 to 2, 1 to 4, 2 to 0, 2 to 3, 2 to 6, 3 to 2, 3 to 4, 4 to 3)
    fun lit(game: DefenseEngine) = game.plants.count { it.type == STARFRUIT && (it.row to it.col) in starCells }
    val seeds = mutableListOf<SeedDrop>()
    val fish = mutableListOf<GardenFish>()
    var trophy = false
        private set
    var points = if (task == RESERVE) 2400 else 0
    var reels = emptyList<DefensePlant>()
        private set
    private var nextCardAt = 0L
    private var issued = 0
    private var spawns = 0
    private var spins = 0
    private var lastShot = 0L
    private val rotation get() = level.deck

    fun start(game: DefenseEngine) {
        val cards = game.special!!.cards
        fun toolCard(type: GardenTool) = SupplyCard(PEA, 0, type)
        when (task) {
            AQUARIUM -> {
                game.mowerRows.clear()
                fish += GardenFish(2, 1, 0)
                fish += GardenFish(4, 3, 0)
                cards += listOf(toolCard(FEED), toolCard(FEED), toolCard(BUY), toolCard(CUP))
            }
            SWAP, TWIST -> {
                match!!.start(game)
                repeat(3) { cards += toolCard(if (task == SWAP) TRADE else ROTATE) }
            }
            REELS -> repeat(3) { cards += toolCard(SPIN) }
            RESERVE -> rotation.forEach { cards += SupplyCard(it, 0, price = it.cost) }
            RAIN -> repeat(3) { rain(game, it) }
            else -> {
                if (task == SLED) for (row in listOf(0, 1, 4, 5)) for (col in 5..8)
                    game.iceTrails[row to col] = 60_000L
                repeat(3) { deal(game) }
            }
        }
    }

    private fun rain(game: DefenseEngine, slot: Int) {
        val col = listOf(1, 4, 7)[slot]
        seeds += SeedDrop(random.nextInt(1, 6), col, rotation[issued++ % rotation.size], game.elapsedMs)
        nextCardAt = game.elapsedMs + 6_000L
    }

    private fun deal(game: DefenseEngine) {
        val type = rotation[issued++ % rotation.size]
        game.special!!.cards += SupplyCard(type, game.elapsedMs)
        nextCardAt = game.elapsedMs + when (task) {
            STARS -> 5_000L
            COLUMN -> 9_000L
            SLED, POGO -> 6_500L
            else -> 7_500L
        }
    }

    fun step(game: DefenseEngine) {
        val time = game.elapsedMs
        val cards = game.special!!.cards
        when (task) {
            AQUARIUM -> {
                fish.removeAll { time - it.fed > 36_000 }
                for (f in fish) if (time >= f.nextBubble) {
                    f.bubble = true
                    f.nextBubble = Long.MAX_VALUE
                }
            }
            SWAP, TWIST -> match!!.repair(game)
            RAIN -> {
                seeds.removeAll { time - it.at > 17_000 }
                if (time >= nextCardAt) {
                    val free = (0..2).firstOrNull { n -> seeds.none { it.col == 1 + n * 3 } }
                    if (free != null) rain(game, free)
                }
            }
            REELS, RESERVE -> Unit
            else -> {
                if (time >= nextCardAt && cards.size < 8) deal(game)
                if (task == STARS && cards.none { it.plant == STARFRUIT } && lit(game) < starCells.size)
                    cards.add(0, SupplyCard(STARFRUIT, time))
                if (level.field.roof && cards.none { it.plant == FLOWERPOT } &&
                    game.plants.none { pot -> pot.type == FLOWERPOT && game.plants.none {
                        it.row == pot.row && it.col == pot.col && it.stackLayer > 0 } })
                    cards.add(0, SupplyCard(FLOWERPOT, time))
                if (task == GRAFT || task == GRAFT_POOL) graftFire(game)
                if (task == PORTAL) transport(game)
            }
        }
    }

    fun onArrival(unit: DefenseZombieUnit) {
        if (task == GRAFT || task == GRAFT_POOL) {
            unit.bud = if (task == GRAFT) {
                if (spawns % 3 == 2) WALL else PEA
            } else listOf(DOUBLE, WALL, JALAPENO, PEA)[spawns % 4]
            if (unit.bud == WALL) unit.armor += 280
        }
        spawns++
    }

    private fun graftFire(game: DefenseEngine) {
        if (game.elapsedMs < lastShot + 3_800L) return
        lastShot = game.elapsedMs
        for (z in game.zombies) {
            if (z.totalHealth <= 0 || z.stunnedMs > 0 || z.bud == WALL) continue
            if (z.bud == JALAPENO) {
                if (z.x < 5.5f) {
                    game.plants.removeAll { it.row == z.row && it.stackLayer > 0 }
                    game.explosions += DefenseExplosion(z.row, 0f, 700L, 700L, .55f, DefenseEffectKind.FLAME_ROW, z.row, 9f)
                    z.health = 0
                    z.armor = 0
                }
                continue
            }
            val target = game.plants.filter { it.row == z.row && it.col < z.x && it.stackLayer > 0 }.maxByOrNull { it.col } ?: continue
            repeat(if (z.bud == DOUBLE) 2 else 1) { index ->
                val ms = 700L + index * 280L
                game.zombieShots += DefenseZombieShot(z.row, z.x.toInt(), z.row, target.col, ms, ms, 32)
            }
        }
    }

    fun visible(game: DefenseEngine, unit: DefenseZombieUnit) = task != STEALTH ||
        game.elapsedMs % 9_000L < 1_500L || unit.actionMs > 0 || unit.slowedMs > 0 ||
        unit.gearLostMs > 0 || game.plants.any { it.type == PLANTERN && abs(unit.row - it.row) <= 2 &&
            abs(unit.x - (it.col + .5f)) <= 3.5f }

    fun portals(time: Long): List<Pair<Int, Int>> = if (time % 44_000L < 22_000L)
        listOf(0 to 3, 4 to 1) else listOf(2 to 0, 3 to 4)

    private fun transport(game: DefenseEngine) {
        for ((a, b) in portals(game.elapsedMs)) {
            for (unit in game.zombies) if (unit.row == b && unit.x in 6.35f..6.5f) {
                unit.row = a
                unit.x = 3.45f
                game.explosions += DefenseExplosion(a, 3.5f, kind = DefenseEffectKind.TRANSFORM)
            }
            for (shot in game.shots) if (shot.row == a && shot.x in 3.5f..3.95f && shot.direction > 0) {
                shot.row = b
                shot.lane = b.toFloat()
                shot.x = 6.55f
            }
        }
    }

    fun tap(game: DefenseEngine, row: Int, col: Int, card: SupplyCard?): String? {
        val time = game.elapsedMs
        if (task == RAIN && card == null) {
            val seed = seeds.firstOrNull { it.col == col && it.lane(time).toInt() == row }
            if (seed != null) {
                if (game.special!!.cards.size >= 8) return "传送带已满，请先使用卡片"
                seeds.remove(seed)
                game.special!!.cards += SupplyCard(seed.type, time)
                return "已接住${seed.type.title}，点卡答题"
            }
        }
        if (task == AQUARIUM) {
            val f = fish.firstOrNull { it.row == row && abs(it.x(time) - col - .5f) <= .9f }
            if (f?.bubble == true) {
                f.bubble = false
                points += 50
                return "已收集 50 光点"
            }
            when (card?.tool) {
                FEED -> {
                    if (f == null) return "点准小鱼，饲料保留"
                    if (f.nextBubble != Long.MAX_VALUE) return "小鱼正在进食"
                    f.fed = time
                    f.nextBubble = time + 4_000
                }
                BUY -> {
                    if (points < 75) return "添鱼还差 ${75 - points} 光点"
                    if (fish.size >= 5) return "鱼缸已满"
                    points -= 75
                    fish += GardenFish((1..5).first { lane -> fish.none { it.row == lane } }, fish.size, time)
                }
                CUP -> {
                    if (points < 500) return "奖杯还差 ${500 - points} 光点"
                    trophy = true
                }
                else -> return "先解锁饲料喂鱼，点金泡收光点"
            }
            game.spendCard(checkNotNull(card))
            return "已使用${card.tool?.title}"
        }
        if (card == null) return null
        if (match != null) return match.play(game, card, row, col)
        if (card.tool == SPIN) {
            if (game.special!!.cards.size >= 8) return "先种下一株植物，留出补给位置"
            spins++
            val result = List(3) { rotation.random(random) }.toMutableList()
            if (spins % 3 == 0) result[1] = result[0]
            reels = result
            val reward = when (reels.distinct().size) { 1 -> 150; 2 -> 75; else -> 25 }
            points += reward
            val award = result.groupBy { it }.maxBy { it.value.size }.key
            game.spendCard(card)
            val cards = game.special!!.cards
            cards += SupplyCard(if (spins % 3 == 1) DOUBLE else award, time)
            return "已获得 $reward 光点，配对可加分"
        }
        if (task == RESERVE) {
            if (!game.garden!!.planning) return "出击后不能种植"
            if (points < card.price) return "预算不足，还差 ${card.price - points} 点"
        }
        if (task == STARS && card.plant == STARFRUIT && (row to col) !in starCells) return "请把杨桃种到星位上"
        return null
    }

    fun planted(game: DefenseEngine, unit: DefensePlantUnit, card: SupplyCard) {
        if (task == RESERVE) points -= card.price
        if (task != COLUMN) return
        for (row in 0..4) {
            val cell = game.plants.filter { it.col == unit.col && it.row == row }
            if (unit.type == FLOWERPOT && cell.isEmpty() || unit.type != FLOWERPOT && cell.singleOrNull()?.type == FLOWERPOT)
                game.plants += unit.copy(row = row)
        }
    }

    fun status(game: DefenseEngine) = when (task) {
        REELS -> "光点 $points/500 · " + reels.joinToString(" ") { it.title.take(1) }
        AQUARIUM -> "光点 $points/500 · ${fish.size} 条鱼 · 喂食后点金泡 · 添鱼 75"
        SWAP, TWIST -> if (match!!.done) "三连完成，守到清场" else
            "消除 ${match.cleared}/${match.target} · " + if (match.twist) "点方块左上角" else "点相邻两株"
        STARS -> "星位 ${lit(game)}/9"
        RAIN -> "空手点种子"
        RUSH -> "快速战场"
        else -> level.title
    }
}
