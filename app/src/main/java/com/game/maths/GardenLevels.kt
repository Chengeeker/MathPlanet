package com.game.maths

import android.content.Context
import com.game.maths.DefenseBattlefield.*
import com.game.maths.DefensePlant.*
import com.game.maths.GardenMode.*
import com.game.maths.GardenTask.*

internal enum class GardenMode(val title: String) {
    MINI("迷你游戏"), PUZZLE("益智模式"), SURVIVAL("生存模式")
}

internal enum class GardenTask {
    GRAFT, BOWL, REELS, RAIN, SWAP, STEALTH, STARS, AQUARIUM, TWIST, TINY,
    PORTAL, COLUMN, SLED, RUSH, HAMMER, RESERVE, GRAFT_POOL, GIANT_BOWL, POGO, MECH,
    VASES, BREACH, HOLD
}

internal data class GardenLevel(
    val mode: GardenMode, val number: Int, val task: GardenTask,
    val title: String, val field: DefenseBattlefield, val objective: String,
    val deck: List<DefensePlant> = emptyList()
) {
    val key get() = "${mode.name}_$number"
    val endless get() = when (mode) {
        MINI -> false
        PUZZLE -> number % 10 == 0
        SURVIVAL -> number == 11
    }
    val flags get() = when {
        endless -> Int.MAX_VALUE
        mode == SURVIVAL && number > 5 -> 10
        mode == SURVIVAL || task == RESERVE -> 5
        else -> 1
    }
    val rule get() = when (task) {
        HOLD -> null
        BOWL, GIANT_BOWL -> DefenseRule.BOWLING
        HAMMER -> DefenseRule.TAP
        TINY -> DefenseRule.MINI
        MECH -> DefenseRule.FINALE
        VASES -> DefenseRule.VASE
        else -> DefenseRule.DAY
    }
    val route get() = when (task) {
        VASES -> "星瓶"
        BREACH -> "突围"
        HOLD -> if (endless) "无尽" else if (number > 5) "困难" else "普通"
        else -> "挑战"
    }
    val label get() = if (endless) "${route.removeSuffix("无尽")}无尽" else
        "$route " + if (mode == MINI) number else (number - 1) % (if (mode == PUZZLE) 10 else 5) + 1
}

internal object GardenLevels {
    private val lawn = listOf(DOUBLE, WALL, PEA, SNOW, SQUASH, DOUBLE, CHERRY, PEA)
    private val pool = listOf(THREEPEATER, DOUBLE, WALL, PEA, SQUASH, JALAPENO, LILYPAD, SNOW)
    private val minis = buildList {
        fun addGame(task: GardenTask, name: String, field: DefenseBattlefield, help: String,
                    cards: List<DefensePlant> = lawn) {
            add(GardenLevel(MINI, size + 1, task, name, field, help, cards))
        }
        addGame(GRAFT, "反向光束", DAY_LAWN, "带芽的敌人会远射。坚果吸收伤害，射手在后排反击。")
        addGame(BOWL, "弧线球场", DAY_LAWN, "点一行发球。普通球反弹，红球炸开，击倒 12 个。", DefenseRule.BOWLING.rotation)
        addGame(REELS, "三格补给站", DAY_LAWN, "解锁摇杆后点棋盘抽取补给。图案配对加分，积满 500 光点并击倒 5 个敌人。", listOf(DOUBLE, WALL, SNOW, CHERRY))
        addGame(RAIN, "流星种子雨", DAY_POOL, "点飘落的种子存入传送带，再答题种下。水路已有荷叶。", pool)
        addGame(SWAP, "花圃连线", NIGHT_LAWN, "每题两步。依次点相邻两株交换，横竖连成三个消除。累计消除 36 株。", emptyList())
        addGame(STEALTH, "听风辨影", DAY_POOL, "敌人隐身，观察水纹、弹着点和短暂显影。灯笼草可照亮周围。", pool + PLANTERN)
        addGame(STARS, "星座拼图", DAY_LAWN, "用杨桃点亮全部九个星位，保护图案并击倒 4 个敌人。", listOf(STARFRUIT, STARFRUIT, DOUBLE, STARFRUIT, WALL))
        addGame(AQUARIUM, "星湾水族馆", DAY_POOL, "解锁饲料，点小鱼喂食，再点金泡收集。可用 75 光点添鱼，攒够 500 换奖杯。别让鱼全部饿跑。", emptyList())
        addGame(TWIST, "旋转花圃", NIGHT_LAWN, "每题两步。点方块左上角，将四株顺时针转动。横竖三连，累计消除 42 株。", emptyList())
        addGame(TINY, "双路微粒", DAY_POOL, "微型敌人成对涌入，三线火力可兼顾水陆。", DefenseRule.MINI.rotation)
        addGame(PORTAL, "折光隧道", NIGHT_LAWN, "同色门连接两行。敌人向左穿门，直射弹向右穿门，留意门的位置变化。", listOf(DOUBLE, FUME, WALL, SNOW, PEA, CHERRY))
        addGame(COLUMN, "一列花开", ROOFTOP, "点有空盆的位置，投手会种满同一列的空盆。花盆卡也能一次补齐一列。", listOf(CABBAGE, KERNEL, FLOWERPOT, MELON, WALL, FLOWERPOT))
        addGame(SLED, "冰道接力", DAY_POOL, "陆路冰车铺冰，雪橇沿冰加速。辣椒融冰，地刺拦车。", listOf(SPIKEWEED, JALAPENO, THREEPEATER, SPIKEWEED, DOUBLE, SQUASH, JALAPENO))
        addGame(RUSH, "追光快线", DAY_POOL, "全场加速，卡片和攻击也变快。先备好水陆两侧的火力。", pool)
        addGame(HAMMER, "遗迹快敲", NIGHT_LAWN, "一题两锤。点准从遗迹中冒出的敌人，敲中 18 个过关。", listOf(GRAVE))
        addGame(RESERVE, "最后的储备", DAY_POOL, "先用 2400 点预算答题布阵，点出击后不能种植。每旗后补 300 点，守过五旗。", listOf(DOUBLE, THREEPEATER, WALL, SNOW, MELON, LILYPAD, TALLNUT, CACTUS))
        addGame(GRAFT_POOL, "潮汐反击", DAY_POOL, "带芽敌人有连射、坚甲和行爆三种变化。用坚果掩护，先解决红芽。", pool + TALLNUT)
        addGame(GIANT_BOWL, "重力球场", DAY_LAWN, "铁桶要撞三次。用蓝色巨球一路贯穿，累计击倒 18 个。", listOf(WALL, CHERRY, WALL, TALLNUT, WALL))
        addGame(POGO, "云端跳跃", ROOFTOP, "跳跃者能越过普通防线。用高坚果截停，再用投手越坡攻击。", listOf(TALLNUT, CABBAGE, MELON, TALLNUT, KERNEL, SQUASH, FLOWERPOT))
        addGame(MECH, "二次着陆", NIGHT_ROOF, "加强机甲会呼叫护卫。火球用任意行寒冰菇，冰球用同行辣椒，趁低头集火并清场。", DefenseRule.FINALE.rotation + listOf(ICE, JALAPENO))
    }

    private val vases = listOf(
        "第一束光" to "先开绿瓶，部署双发射手。",
        "回望" to "敌人藏在近侧，用分裂豆向后防守。",
        "三色侦察" to "灯笼草照瓶，留意会召集同伴的敌人。",
        "连锁反应" to "小丑爆炸会震开邻瓶，先留好空间。",
        "磁场" to "铁桶和铁门混入瓶中，磁力菇和大喷菇能破甲。",
        "暗夜巨影" to "巨人藏在后排，留好窝瓜和樱桃。",
        "越障" to "用高坚果和减速拦截连续跳跃。",
        "双重连锁" to "两侧爆点可能同时开瓶，分行准备火力。",
        "棱镜密室" to "巨人、重甲和跳跃者混合，先侦察再拆瓶。",
        "无尽星瓶" to "逐盘变阵，保留生命和剩余清扫器，挑战连续清场纪录。"
    )
    private val breaches = listOf(
        "探路" to "优先找火力薄弱的路线，吃掉向日葵补充预算。",
        "跨栏" to "用撑杆越过前排地雷或坚果。",
        "地下捷径" to "矿工从地下穿过前线，靠近目标时钻出。",
        "翻越城墙" to "扶梯可在厚墙留下一条通路。",
        "高空走廊" to "气球可绕过地面防线，留意仙人掌。",
        "开路先锋" to "重型先锋能撞开高坚果，受伤时派出小队员。",
        "节拍小队" to "领舞定时召集同伴，照应相邻行。",
        "三路选择" to "在轻兵、跨栏和重甲间选择，先拆火力再突破。",
        "交错防线" to "高墙、防空和地雷交错，先找能补充预算的路线。",
        "无尽突围" to "每盘轮换阵型，结余预算可带到下一盘。"
    )
    val all = minis + vases.mapIndexed { i, (title, tip) ->
        GardenLevel(PUZZLE, i + 1, VASES, title, NIGHT_LAWN, tip + "开完全部星瓶，用植物完成击倒并清场。")
    } + breaches.mapIndexed { i, (title, tip) ->
        GardenLevel(PUZZLE, i + 11, BREACH, title, NIGHT_LAWN, tip + "答题选兵，点右侧蓝区出发，夺取五颗星。")
    } + (1..11).map { n ->
        val field = if (n == 11) DAY_POOL else DefenseCampaign.themes[(n - 1) % 5].battlefield
        val goal = when { n == 11 -> "挑战连续守旗纪录"; n > 5 -> "每两旗整备，守过十旗"; else -> "每旗整备，守过五旗" }
        val deck = when (field) {
            ROOFTOP -> listOf(SUN, CABBAGE, KERNEL, MELON, TALLNUT, CHERRY, UMBRELLA, FLOWERPOT)
            NIGHT_LAWN -> listOf(SUNSHROOM, PUFF, FUME, DOUBLE, WALL, MINE, CHERRY, GRAVE)
            FOG_POOL -> listOf(SUNSHROOM, FUME, SEASHROOM, CACTUS, PLANTERN, JALAPENO, PUFF, LILYPAD)
            DAY_POOL -> listOf(SUN, PEA, DOUBLE, THREEPEATER, CACTUS, WALL, JALAPENO, LILYPAD)
            else -> listOf(SUN, PEA, DOUBLE, SNOW, WALL, MINE, CHERRY, SQUASH)
        }
        GardenLevel(SURVIVAL, n, HOLD, field.title, field, "$goal。每旗至少答对 3 题、植物击倒 2 个，整备可换卡，保留阵地和阳光。" +
            if (field.roof) "后期用保护伞拦截投篮。" else "", deck)
    }
    fun get(key: String) = all.firstOrNull { it.key == key }
    fun unlocked(level: GardenLevel, cleared: Set<String>, developer: Boolean): Boolean {
        if (developer || level.key in cleared) return true
        val n = level.number
        return when (level.mode) {
            MINI -> n <= 3 + minis.count { it.key in cleared }
            PUZZLE -> n == 1 || n == 11 || "PUZZLE_${n - 1}" in cleared
            SURVIVAL -> when {
                n <= 5 -> true
                n <= 10 -> "SURVIVAL_${n - 5}" in cleared
                else -> (1..10).all { "SURVIVAL_$it" in cleared }
            }
        }
    }
}

internal class GardenProgress(context: Context, private val developer: Boolean = BuildConfig.UNLOCK_DEFENSE_CAMPAIGN) {
    private val prefs = context.getSharedPreferences(if (developer) "garden_lab" else "garden_records", Context.MODE_PRIVATE)
    val cleared get() = prefs.getStringSet("cleared", emptySet()).orEmpty()
    fun best(level: GardenLevel) = prefs.getInt(level.key, 0)
    fun record(level: GardenLevel, score: Int, won: Boolean) {
        if (level.endless && score > best(level)) prefs.edit().putInt(level.key, score).apply()
        if (won && !level.endless && level.key !in cleared)
            prefs.edit().putStringSet("cleared", cleared + level.key).apply()
    }
}
