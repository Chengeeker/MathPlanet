package com.game.maths

import com.game.maths.DefensePlant.*
import com.game.maths.GardenTask.*
import com.game.maths.GardenTool.*
import kotlin.math.abs
import kotlin.random.Random

internal data class SeedDrop(val row: Int, val col: Int, val type: DefensePlant, val at: Long) {
    companion object {
        const val RADIUS = .46f
    }
    fun lane(now: Long) = (row + .5f - (1f - (now - at) / 2_500f).coerceAtLeast(0f) * (row + .5f))
    // The input layer passes a cell. While falling a seed may straddle two cells.
    fun covers(now: Long, tapRow: Int, tapCol: Int) =
        col == tapCol && abs(lane(now) - tapRow - .5f) <= .5f + RADIUS
}

internal class GardenFish(val row: Int, val phase: Int, val born: Long) {
    companion object {
        const val FEED_MS = 4_000L
        const val HUNGRY_MS = 24_000L
        const val LEAVE_MS = 36_000L
        // Taps are resolved in whole rows. Keep the entire reward inside this fish's row.
        const val BUBBLE_RADIUS = .16f
    }
    var fed = born
    var nextBubble = Long.MAX_VALUE
    var bubble = false
    val bubbleLane get() = row + .18f
    private fun cycle(now: Long) = (now - born + phase * 1800L) % 28_000L
    fun x(now: Long) = 1f + abs(7f - cycle(now) / 2000f)
    fun facing(now: Long) = if (cycle(now) < 14_000L) -1f else 1f
}

internal class GardenArcade(private val level: GardenLevel, private val random: Random) {
    companion object {
        const val POINT_GOAL = 500
    }
    val task = level.task
    val match = if (task == SWAP || task == TWIST) GardenMatch(task == TWIST, random) else null
    val starCells = setOf(0 to 3, 1 to 2, 1 to 4, 2 to 0, 2 to 3, 2 to 6, 3 to 2, 3 to 4, 4 to 3)
    fun lit(game: DefenseEngine) = game.plants.count { it.type == STARFRUIT && (it.row to it.col) in starCells }
    fun missingStar(game: DefenseEngine, row: Int, col: Int) = task == STARS &&
        (row to col) in starCells && game.plants.none { it.row == row && it.col == col && it.type == STARFRUIT }
    val seeds = mutableListOf<SeedDrop>()
    val fish = mutableListOf<GardenFish>()
    var trophy = false
        private set
    var points = if (task == RESERVE) 2400 else 0
    var reels = emptyList<DefensePlant>()
        private set
    var reelPrize: DefensePlant? = null
        private set
    var reelsUntil = 0L
        private set
    private var nextCardAt = 0L
    private var issued = 0
    private var spawns = 0
    private var spins = 0
    private val rotation get() = level.deck
    private val graftCycle = when (task) {
        GRAFT -> listOf(PEA, PEA, WALL)
        GRAFT_POOL -> listOf(DOUBLE, WALL, JALAPENO, PEA)
        else -> emptyList()
    }

    fun save(out: BattleWriter) = with(out) {
        writeLong(nextCardAt)
        writeInt(issued)
        writeInt(spawns)
        writeInt(spins)
        writeInt(points)
        writeBoolean(trophy)
        items(reels) { enum(it) }
        enumOrNull(reelPrize)
        writeLong(reelsUntil)
        items(seeds) {
            writeInt(it.row)
            writeInt(it.col)
            enum(it.type)
            writeLong(it.at)
        }
        items(fish) {
            writeInt(it.row)
            writeInt(it.phase)
            writeLong(it.born)
            writeLong(it.fed)
            writeLong(it.nextBubble)
            writeBoolean(it.bubble)
        }
        match?.save(out)
    }

    fun restore(input: BattleReader) = with(input) {
        nextCardAt = readLong()
        issued = readInt()
        spawns = readInt()
        spins = readInt()
        points = readInt()
        trophy = readBoolean()
        require(issued >= 0 && spawns >= 0 && spins >= 0 && points >= 0)
        reels = items { enum<DefensePlant>() }
        reelPrize = enumOrNull<DefensePlant>()
        reelsUntil = readLong()
        require(reels.isEmpty() || reels.size == 3)
        seeds.clear()
        seeds.addAll(items {
            SeedDrop(readInt(), readInt(), enum<DefensePlant>(), readLong()).also {
                require(it.row in 0 until level.field.rowCount && it.col in 0..8)
            }
        })
        fish.clear()
        fish.addAll(items {
            GardenFish(readInt(), readInt(), readLong()).also {
                require(it.row in 0 until level.field.rowCount)
                it.fed = readLong()
                it.nextBubble = readLong()
                it.bubble = readBoolean()
            }
        })
        match?.restore(input)
    }

    private fun toolCards(): List<SupplyCard> {
        fun tool(type: GardenTool, price: Int = 0) = SupplyCard(PEA, 0L, type, price = price)
        return when (task) {
            AQUARIUM -> listOf(tool(FEED), tool(FEED), tool(BUY, 75), tool(CUP, POINT_GOAL))
            SWAP, TWIST -> List(3) { tool(if (task == SWAP) TRADE else ROTATE) }
            REELS -> List(3) { tool(SPIN) }
            else -> emptyList()
        }
    }

    private fun plantCard(type: DefensePlant, time: Long) =
        SupplyCard(type, time, price = if (task == RESERVE) type.cost else 0)

    fun previewCards() = toolCards().distinctBy { it.tool } + rotation.distinct().map { plantCard(it, 0L) }

    fun start(game: DefenseEngine) {
        val cards = game.special!!.cards
        cards += toolCards()
        when (task) {
            AQUARIUM -> {
                game.mowerRows.clear()
                fish += GardenFish(2, 1, 0)
                fish += GardenFish(4, 3, 0)
            }
            SWAP, TWIST -> match!!.start(game)
            REELS -> Unit
            RESERVE -> rotation.forEach { cards += plantCard(it, 0L) }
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
        game.special!!.cards += plantCard(type, game.elapsedMs)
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
                fish.removeAll { time - it.fed > GardenFish.LEAVE_MS }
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
                if (task == PORTAL) transport(game)
            }
        }
    }

    private fun attachGraft(unit: DefenseZombieUnit, bud: DefensePlant) {
        // Waves are exactly seven firing periods apart. Stagger the first wind-up only.
        unit.graft = GraftAttack(bud, (spawns % 4) * 350L)
        if (bud == WALL) unit.armor += 280
    }

    fun previewGrafts() = graftCycle.distinct().map { bud ->
        DefenseZombieUnit(0L, ZombieKind.DRIFTER, 0, 0f).also { attachGraft(it, bud) }
    }

    val nextGraft get() = if (graftCycle.isEmpty()) null else graftCycle[spawns % graftCycle.size]

    fun onArrival(unit: DefenseZombieUnit) {
        nextGraft?.let { attachGraft(unit, it) }
        spawns++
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
            for (shot in game.shots) if (shot.delayMs == 0L && shot.row == a && shot.x in 3.5f..3.95f && shot.direction > 0) {
                shot.row = b
                shot.lane = b.toFloat()
                shot.x = 6.55f
            }
        }
    }

    fun tap(game: DefenseEngine, row: Int, col: Int, card: SupplyCard?): String? {
        val time = game.elapsedMs
        if (task == RAIN && card == null) {
            val seed = seeds.firstOrNull { it.covers(time, row, col) }
            if (seed != null) {
                if (game.special!!.cards.size >= 8) return "卡栏已满，请先使用卡片"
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
            if (card == null) return "先解锁饲料喂鱼，点金泡收光点"
            when (card.tool) {
                FEED -> {
                    if (f == null) return "点准小鱼，饲料保留"
                    if (f.nextBubble != Long.MAX_VALUE) return "小鱼正在进食"
                    f.fed = time
                    f.nextBubble = time + GardenFish.FEED_MS
                }
                BUY -> {
                    if (points < card.price) return "添鱼还差 ${card.price - points} 光点"
                    if (fish.size >= 5) return "鱼缸已满"
                    points -= card.price
                    fish += GardenFish((1..5).first { lane -> fish.none { it.row == lane } }, fish.size, time)
                }
                CUP -> {
                    if (points < card.price) return "奖杯还差 ${card.price - points} 光点"
                    trophy = true
                }
                else -> return "先解锁饲料喂鱼，点金泡收光点"
            }
            game.spendCard(card)
            return "已使用${card.tool?.title}"
        }
        if (card == null) return null
        if (match != null) return match.play(game, card, row, col)
        if (card.tool == SPIN) {
            if (game.special!!.cards.size >= 8) return "先种下一株植物，留出补给位置"
            spins++
            val result = List(3) { rotation.random(random) }.toMutableList()
            if (spins % 3 == 0) result[1] = result[0]
            // Preserve the roll's pairs, payout and guaranteed repeater. Swap the two
            // symbols so the guaranteed card is also the winning symbol on the board.
            val winner = result.groupBy { it }.maxBy { it.value.size }.key
            val award = if (spins % 3 == 1) DOUBLE else winner
            reels = if (award == winner) result else result.map {
                when (it) { winner -> award; award -> winner; else -> it }
            }
            reelPrize = award
            reelsUntil = time + 2_400L
            val reward = when (reels.distinct().size) { 1 -> 150; 2 -> 75; else -> 25 }
            points += reward
            game.spendCard(card)
            val cards = game.special!!.cards
            cards += SupplyCard(award, time)
            return "获得 ${award.title}卡和 $reward 光点"
        }
        if (task == RESERVE) {
            if (!game.garden!!.planning) return "出击后不能种植"
            game.sunShortage(card)?.let { return it }
        }
        if (task == STARS && card.plant == STARFRUIT && (row to col) !in starCells) return "请把杨桃种到星位上"
        return null
    }

    fun planted(game: DefenseEngine, unit: DefensePlantUnit, card: SupplyCard) {
        if (task == RESERVE) {
            points -= card.price
            game.noteSunChange(unit.row, unit.col, -card.price, "种下${unit.type.title}")
        }
        if (task != COLUMN) return
        for (row in 0..4) {
            val cell = game.plants.filter { it.col == unit.col && it.row == row }
            if (unit.type == FLOWERPOT && cell.isEmpty() || unit.type != FLOWERPOT && cell.singleOrNull()?.type == FLOWERPOT)
                game.plants += unit.copy(row = row)
        }
    }

    private fun List<SupplyCard>.priorityCard() = firstOrNull { it.unlocked } ?: lockedCard()

    private fun needsShovel(game: DefenseEngine) = starCells.none { cell ->
        game.plants.none { it.row == cell.first && it.col == cell.second }
    }

    fun promptCard(game: DefenseEngine): SupplyCard? {
        val run = game.garden!!
        val battle = game.special!!
        val cards = battle.cards
        val target = when {
            task == AQUARIUM -> cards.firstOrNull { it.tool == CUP && points >= it.price }
            task == REELS && battle.picked != null -> null
            task == REELS && points < POINT_GOAL -> {
                val full = cards.size >= 8
                cards.filter { if (full) it.tool == null else it.tool == SPIN }.priorityCard()
            }
            run.sideBoard || run.reserve || run.nextEnemy != null || game.zombies.isNotEmpty() -> null
            task == STARS && lit(game) < starCells.size -> if (needsShovel(game)) null else
                cards.filter { it.plant == STARFRUIT }.priorityCard()
            run.answersLeft(game) > 0 -> cards.lockedCard()
            else -> null
        }
        return target?.takeUnless { it === battle.picked }
    }

    fun status(game: DefenseEngine): String {
        val battle = game.special!!
        val picked = battle.picked
        val cards = battle.cards
        if (match != null) {
            if (match.done) return if (game.zombies.isEmpty()) "三连完成！" else
                "三连完成，清理剩余 ${game.zombies.size} 个敌人"
            return "消除 ${match.cleared}/${match.target} · " +
                if (match.twist) "点方块左上角" else "点相邻两株"
        }
        val step = when (task) {
            AQUARIUM -> {
                val cup = cards.firstOrNull { it.tool == CUP }
                when {
                    trophy -> "已换得奖杯！"
                    fish.isEmpty() -> "小鱼饿跑了"
                    cup != null && points >= cup.price -> when {
                        !cup.unlocked -> "点奖杯答题"
                        picked !== cup -> "再点一次选奖杯"
                        else -> "点水面兑换奖杯"
                    }
                    fish.any { it.bubble } -> "点金泡收光点"
                    fish.all { it.nextBubble != Long.MAX_VALUE } -> "小鱼在进食，等金泡出现"
                    picked?.tool == FEED -> "点小鱼喂食"
                    cards.any { it.tool == FEED && it.unlocked } -> "选饲料，点小鱼喂食"
                    else -> "解锁饲料，喂鱼收金泡"
                }
            }
            REELS -> when {
                points >= POINT_GOAL -> "光点达标"
                picked != null && picked.tool == null -> picked.plant.plantingHint()
                cards.size >= 8 -> "卡栏已满，先种植物"
                picked?.tool == SPIN -> "点棋盘抽卡"
                cards.any { it.tool == SPIN && it.unlocked } -> "选摇杆再点棋盘"
                else -> "点摇杆答题"
            }
            STARS -> {
                val progress = "星位 ${lit(game)}/${starCells.size}"
                if (game.garden!!.nextEnemy != null || game.zombies.isNotEmpty() || lit(game) >= starCells.size)
                    return progress
                return "$progress · " + when {
                    needsShovel(game) -> "先铲除占星位的其他植物"
                    picked?.plant == STARFRUIT -> "点空星位种杨桃"
                    cards.none { it.plant == STARFRUIT } -> "等杨桃卡送达"
                    cards.any { it.plant == STARFRUIT && it.unlocked } -> "选杨桃补亮星位"
                    else -> "点杨桃答题，补亮星位"
                }
            }
            RAIN -> return when {
                picked != null -> picked.plant.plantingHint()
                cards.size >= 8 && cards.all { it.unlocked } -> "先用一张卡腾位置"
                cards.any { !it.unlocked } -> "点卡答题"
                seeds.isEmpty() -> "等种子落下"
                else -> "空手点种子，再点卡答题"
            }
            else -> return ""
        }
        return "光点 $points/$POINT_GOAL · $step"
    }
}
