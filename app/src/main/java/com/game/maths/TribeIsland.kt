package com.game.maths

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64

internal data class TribeCost(val wood: Int, val stone: Int) {
    val label get() = "木 $wood · 石 $stone"
    operator fun times(n: Int) = TribeCost(wood * n, stone * n)
    operator fun plus(other: TribeCost) = TribeCost(wood + other.wood, stone + other.stone)
    operator fun minus(other: TribeCost) = TribeCost(wood - other.wood, stone - other.stone)
}

internal enum class TribeBuilding(
    val title: String, val price: TribeCost, val unique: Boolean = false
) {
    HALL("议事厅", TribeCost(3, 3), true),
    MILL("伐木场", TribeCost(3, 1), true),
    MINE("采石场", TribeCost(1, 3), true),
    CAMP("兵营", TribeCost(3, 2), true),
    PORT("船坞", TribeCost(2, 4), true),
    WALL("木墙", TribeCost(3, 1)),
    TOWER("箭塔", TribeCost(2, 2)),
    LAMP("灯塔", TribeCost(2, 3)),
    FORGE("熔炉", TribeCost(3, 3));

    fun effect(level: Int, harvest: Int = 1): String = when (this) {
        HALL -> "建筑最高可升到 $level 级"
        MILL -> "每答对一题，多采 ${level * harvest} 木材"
        MINE -> "每答对一题，多采 ${level * harvest} 石料"
        CAMP -> "可把各兵种训练至 ${level + 1} 级，回收后保留已练等级"
        PORT -> "攻岛时，每一路援助 +$level"
        WALL -> "守岛时，本路对钳甲蟹和岩壳龟援助 +${2 * level}"
        TOWER -> "守岛时，本路援助 +${level + 1}"
        LAMP -> "攻守时，本路对铁翼鸥和墨团章援助 +${2 * level}"
        FORGE -> "攻岛时，本路援助 +${level + 1}"
    }
}

internal data class TribeSite(val type: TribeBuilding, val level: Int) {
    val cost get() = type.price * if (type == TribeBuilding.HALL) level * 2 else level + 1
    val refund get() = type.price * (level * (level + 1) / 2)
}

/** The home island persists across journeys, including losses. A flag, an enemy or a
 * temporarily hired squad belongs only to the current voyage and is never written here. */
internal class TribeIsland private constructor(
    stock: TribeCost,
    private val plots: MutableList<TribeSite?>,
    private val ranks: IntArray
) {
    var stock = stock
        private set
    val buildings get() = plots.count { it != null } - 1
    val hall get() = checkNotNull(plots[HALL]).level
    val income get() = TribeCost(2 + level(TribeBuilding.MILL), 2 + level(TribeBuilding.MINE))
    val capacity get() = TribeCost(STORE - stock.wood, STORE - stock.stone)

    fun site(cell: Int) = plots.getOrNull(cell)
    fun find(type: TribeBuilding) = plots.indexOfFirst { it?.type == type }
    fun rank(unit: TribeUnit) = ranks[unit.ordinal]
    fun level(type: TribeBuilding) = plots.firstOrNull { it?.type == type }?.level ?: 0
    fun fits(cost: TribeCost) = stock.wood >= cost.wood && stock.stone >= cost.stone

    fun accepted(amount: TribeCost) = TribeCost(minOf(capacity.wood, amount.wood), minOf(capacity.stone, amount.stone))
    fun collect(harvest: Int) { stock += accepted(income * harvest) }

    private fun debit(cost: TribeCost) {
        require(fits(cost))
        stock -= cost
    }

    fun buildReason(cell: Int, type: TribeBuilding): String? = when {
        cell !in plots.indices || plots[cell] != null -> "请选择一块空地"
        type == TribeBuilding.HALL -> "议事厅在中湾"
        type.unique && find(type) >= 0 -> "已有一座${type.title}，可移位"
        else -> null
    }

    fun build(cell: Int, type: TribeBuilding): Boolean {
        if (buildReason(cell, type) != null || !fits(type.price)) return false
        debit(type.price)
        plots[cell] = TribeSite(type, 1)
        return true
    }

    fun upgradeReason(cell: Int): String? {
        val site = site(cell) ?: return "先在这块地建造"
        return when {
            site.level >= 3 -> "已满级"
            site.type == TribeBuilding.HALL && buildings < site.level * 2 ->
                "岛上还需要 ${site.level * 2 - buildings} 座建筑"
            site.type != TribeBuilding.HALL && site.level >= hall ->
                "先把议事厅升到 ${site.level + 1} 级"
            else -> null
        }
    }

    fun upgrade(cell: Int): Boolean {
        val site = site(cell) ?: return false
        if (upgradeReason(cell) != null || !fits(site.cost)) return false
        debit(site.cost)
        plots[cell] = site.copy(level = site.level + 1)
        return true
    }

    fun trainReason(unit: TribeUnit): String? = when {
        rank(unit) == MAX_RANK -> "已满级"
        level(TribeBuilding.CAMP) < rank(unit) -> "需要 ${rank(unit)} 级兵营"
        else -> null
    }

    fun tuition(unit: TribeUnit) = TribeCost(3, 2) * rank(unit)

    fun train(unit: TribeUnit): Boolean {
        val cost = tuition(unit)
        if (trainReason(unit) != null || !fits(cost)) return false
        debit(cost)
        ranks[unit.ordinal]++
        return true
    }

    fun move(from: Int, to: Int): Boolean {
        if (from == HALL || to == HALL || to !in plots.indices || from == to || site(from) == null) return false
        val item = plots[from]
        plots[from] = plots[to]
        plots[to] = item
        return true
    }

    fun recycle(cell: Int): Boolean {
        val site = site(cell) ?: return false
        if (cell == HALL) return false
        stock += accepted(site.refund)
        plots[cell] = null
        return true
    }

    fun support(row: Int, foe: TribeFoe, defending: Boolean): Int {
        val ground = foe == TribeFoe.CLAW || foe == TribeFoe.SHELL
        var strength = if (!defending) level(TribeBuilding.PORT) else 0
        for (i in 0 until COLUMNS) {
            val site = site(row * COLUMNS + i) ?: continue
            strength += when (site.type) {
                TribeBuilding.WALL -> if (ground && defending) site.level * 2 else 0
                TribeBuilding.LAMP -> if (!ground) site.level * 2 else 0
                TribeBuilding.TOWER -> if (defending) site.level + 1 else 0
                TribeBuilding.FORGE -> if (!defending) site.level + 1 else 0
                else -> 0
            }
        }
        return strength.coerceAtMost(SUPPORT)
    }

    fun encode(): String {
        val bytes = ByteArrayOutputStream()
        with(BattleWriter(bytes)) {
            writeByte(1)
            writeInt(stock.wood)
            writeInt(stock.stone)
            items(plots) { site -> optional(site) { enum(it.type); writeInt(it.level) } }
            items(ranks.asList()) { writeInt(it) }
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    companion object {
        const val COLUMNS = 4
        const val CELLS = 3 * COLUMNS
        const val HALL = COLUMNS
        const val STORE = 36
        const val SUPPORT = 8
        const val MAX_RANK = 4

        fun read(profile: String): TribeIsland {
            if (profile.isEmpty()) {
                val plots = MutableList<TribeSite?>(CELLS) { null }
                plots[HALL] = TribeSite(TribeBuilding.HALL, 1)
                return TribeIsland(TribeCost(1, 1), plots, IntArray(TribeUnit.entries.size) { 1 })
            }
            require(profile.length <= 2048)
            return with(BattleReader(ByteArrayInputStream(Base64.getDecoder().decode(profile)))) {
                require(readUnsignedByte() == 1)
                val stock = TribeCost(readInt(), readInt())
                require(stock.wood in 0..STORE && stock.stone in 0..STORE)
                val sites = items { optional { TribeSite(enum<TribeBuilding>(), readInt()) } }
                val ranks = items { readInt() }
                require(sites.size == CELLS && sites[HALL]?.type == TribeBuilding.HALL)
                val hall = checkNotNull(sites[HALL]).level
                require(hall in 1..3 && sites.all { it == null || it.level in 1..hall })
                val types = sites.filterNotNull().map { it.type }.filter { it.unique }
                require(types.size == types.distinct().size)
                require(available() == 0 && ranks.size == TribeUnit.entries.size && ranks.all { it in 1..MAX_RANK })
                TribeIsland(stock, sites.toMutableList(), ranks.toIntArray())
            }
        }
    }
}
