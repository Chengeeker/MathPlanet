package com.game.maths

import com.game.maths.EstateGoal.*
import com.game.maths.EstateRegion.*
import com.game.maths.EstateTile.*

/** A clockwise 7 × 4 ring. The twelve shops are rearranged with the event stops on every map. */
internal const val ESTATE_COLS = 7
internal const val ESTATE_ROWS = 4
internal const val ESTATE_STOPS = 2 * (ESTATE_COLS + ESTATE_ROWS) - 4

/** Grid indices shared by the hit targets, path preview and moving pieces. */
internal data class EstateCell(val x: Int, val y: Int)
internal val estateRing = buildList {
    for (x in 0 until ESTATE_COLS) add(EstateCell(x, 0))
    for (y in 1 until ESTATE_ROWS) add(EstateCell(ESTATE_COLS - 1, y))
    for (x in ESTATE_COLS - 2 downTo 0) add(EstateCell(x, ESTATE_ROWS - 1))
    for (y in ESTATE_ROWS - 2 downTo 1) add(EstateCell(0, y))
}

internal enum class EstateTile(val title: String, val price: Int = 0, val rent: Int = 0) {
    START("车站"), BAKERY("面包店", 20, 8), FLORIST("花店", 25, 10),
    BOOKS("书店", 30, 12), TOYS("玩具店", 35, 14),
    MARKET("集市"), COUPON("折扣"), PASS("免租"), PARADE("彩车"), FUND("储蓄");

    val shop get() = price > 0
}

internal enum class EstateRegion(val title: String, val specialty: String) {
    COAST("珊瑚湾", "路过车站领 25 元，每颗店星再加 5 元"),
    GROVE("松果镇", "同类两店连锁，每家收租加 10 元"),
    ALPINE("雪绒峰", "雪季优惠，折扣券可省 15 元"),
    SKY("云上城", "每轮换一种热门店，开店或升星省 10 元")
}

internal enum class EstateGoal {
    SHOPS, STARS, VARIETY, CHAIN, LEVEL, LAPS, LEAD, FAMILY;

    fun target(n: Int): String = when (this) {
        SHOPS -> "开 ${n} 家店"
        STARS -> "店星合计 ${n} 颗"
        VARIETY -> "开 ${n} 种店"
        CHAIN -> "同类店开到 ${n} 家"
        LEVEL -> "把一家店升到 ${n} 星"
        LAPS -> "开两家店并走完 ${n} 圈"
        LEAD -> "开 ${n} 家店，总资产排第一（可并列）"
        FAMILY -> "全家轮流答题，按总资产排名"
    }
}

internal data class EstateTrip(
    val name: String,
    val region: EstateRegion,
    val goal: EstateGoal,
    val target: Int,
    val turns: Int,
    private val plan: String,
    val rivals: Int = 1,
    val skill: Int = 0,
    val bonus: Boolean = false
) {
    val tiles = listOf(START) + plan.map {
        when (it) {
            '面' -> BAKERY
            '花' -> FLORIST
            '书' -> BOOKS
            '玩' -> TOYS
            '集' -> MARKET
            '折' -> COUPON
            '免' -> PASS
            '彩' -> PARADE
            '储' -> FUND
            else -> error("未识别地块 $it")
        }
    }
    val title = if (goal == FAMILY) goal.target(target) else "${turns} 轮内，${goal.target(target)}"
    val info = OrbitStage(name, title, region.title, bonus)
}

internal object EstateTrips {
    // The first route teaches a purchase, the second introduces upgrade value, then linked shops.
    val all = listOf(
        EstateTrip("小铺开张", COAST, SHOPS, 2, 6, "面花集书玩折面书花彩玩免面玩储花书"),
        EstateTrip("港口新星", COAST, STARS, 4, 7, "书折玩面花集面花书储玩彩花免玩书面"),
        EstateTrip("海风集市", COAST, VARIETY, 3, 8, "彩书面花集玩花折面免书玩储书花面玩"),
        EstateTrip("环湾快车", COAST, LAPS, 3, 9, "花面书玩折花免书玩面储彩面书集玩花", skill = 1),

        EstateTrip("松鼠分店", GROVE, CHAIN, 2, 7, "面折面花彩书玩面花集书花免玩储书玩", skill = 1),
        EstateTrip("林间工坊", GROVE, LEVEL, 2, 8, "书花免玩集面书折花面玩储彩花面玩书", skill = 1),
        EstateTrip("树屋连廊", GROVE, SHOPS, 5, 9, "折面花集书玩免书面彩花储玩面花玩书", skill = 1),
        EstateTrip("林场掌柜", GROVE, LEAD, 3, 9, "面玩储书花彩折花玩面免书集面玩书花", skill = 1),

        EstateTrip("雪原邮路", ALPINE, STARS, 6, 9, "折玩面彩花书免花面玩书储面集书花玩", skill = 1),
        EstateTrip("冰晶百货", ALPINE, VARIETY, 4, 10, "花集书免玩面书折花玩面储花书彩玩面", skill = 2),
        EstateTrip("雪橇拉力", ALPINE, LAPS, 5, 12, "书面折免花彩玩面书花集玩储书玩花面", rivals = 2, skill = 1),
        EstateTrip("山顶招牌", ALPINE, LEVEL, 3, 12, "玩储花书面折面书彩玩免花集玩面书花", skill = 2),

        EstateTrip("云端连锁", SKY, CHAIN, 3, 11, "面书玩花折面彩书玩储花集免花玩面书", skill = 2),
        EstateTrip("银河长街", SKY, STARS, 8, 12, "书玩折花彩面玩免书面花储玩花集书面", rivals = 2, skill = 1),
        EstateTrip("星际商会", SKY, LEAD, 4, 12, "面集玩折书免花面书彩玩储花玩书花面", skill = 2),
        EstateTrip("环游冠军", SKY, LEAD, 5, 14, "玩花书储面折花书集玩免面彩玩面花书", rivals = 2, skill = 2),

        EstateTrip("家人同屏", COAST, FAMILY, 0, 6, "面花集书玩折面书花彩玩免面玩储花书", bonus = true),
        EstateTrip("四方商战", SKY, LEAD, 3, 16, "面玩花书折书花面集玩彩免花玩储书面", rivals = 3, skill = 3, bonus = true)
    )

    fun at(stage: Int) = all[stage - 1]
    fun familyMap(region: EstateRegion) = all.first { it.region == region && !it.bonus }
}
