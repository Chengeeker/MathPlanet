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
        VASES -> DefenseRule.VASE.title
        BREACH -> "我是僵尸"
        HOLD -> if (endless) "无尽" else if (number > 5) "困难" else "普通"
        else -> "挑战"
    }
    val label get() = when (mode) {
        MINI -> "挑战 $number"
        PUZZLE -> {
            val index = (number - 1) % 10 + 1
            if (index == 1 || endless) "第 $index 关" else "$route $index"
        }
        SURVIVAL -> if (endless) route else "$route ${(number - 1) % 5 + 1}"
    }
}

internal object GardenLevels {
    private val lawn = listOf(DOUBLE, WALL, PEA, SNOW, SQUASH, DOUBLE, CHERRY, PEA)
    private val pool = listOf(THREEPEATER, DOUBLE, WALL, PEA, SQUASH, JALAPENO, LILYPAD, SNOW)
    private val minis = buildList {
        fun addGame(task: GardenTask, name: String, field: DefenseBattlefield, help: String,
                    cards: List<DefensePlant> = lawn) {
            add(GardenLevel(MINI, size + 1, task, name, field, help, cards))
        }
        addGame(GRAFT, "植物僵尸", DAY_LAWN, "豌豆僵尸每 1.5 秒朝左射一颗豌豆。前排种坚果挡弹，后排种射手反击。")
        addGame(BOWL, DefenseRule.BOWLING.title, DAY_LAWN, "点一行发球。普通球反弹，红球炸开，击倒 12 个。", DefenseRule.BOWLING.rotation)
        addGame(REELS, "老虎机", DAY_LAWN, "解锁摇杆后点棋盘抽取补给。图案配对加分，积满 500 光点并击倒 5 个敌人。", listOf(DOUBLE, WALL, SNOW, CHERRY))
        addGame(RAIN, "雨中种植物", DAY_POOL, "点飘落的种子收进卡栏，再答题选卡种下。水路已有荷叶。", pool)
        addGame(SWAP, "宝石迷阵", NIGHT_LAWN, "每题两步。依次点相邻两株交换，横竖连成三个消除。累计消除 36 株。", emptyList())
        addGame(STEALTH, "隐形食脑者", DAY_POOL, "敌人隐身，观察水纹、弹着点和短暂显影。灯笼草可照亮周围。", pool + PLANTERN)
        addGame(STARS, "看星星", DAY_LAWN, "用杨桃点亮全部九个星位，保护图案并击倒 4 个敌人。", listOf(STARFRUIT, STARFRUIT, DOUBLE, STARFRUIT, WALL))
        addGame(AQUARIUM, "小鱼水族馆", DAY_POOL, "解锁饲料，点小鱼喂食，再点金泡收集。可用 75 光点添鱼，攒够 500 换奖杯。别让鱼全部饿跑。", emptyList())
        addGame(TWIST, "宝石迷阵转转看", NIGHT_LAWN, "每题两步。点方块左上角，将四株顺时针转动。横竖三连，累计消除 42 株。", emptyList())
        addGame(TINY, DefenseRule.MINI.title, DAY_POOL, "微型敌人成对涌入，三线火力可兼顾水陆。", DefenseRule.MINI.rotation)
        addGame(PORTAL, "传送门大战", NIGHT_LAWN, "同色门连接两行。敌人向左穿门，直射弹向右穿门，留意门的位置变化。", listOf(DOUBLE, FUME, WALL, SNOW, PEA, CHERRY))
        addGame(COLUMN, "你看，他们像柱子一样", ROOFTOP, "点有空盆的位置，投手会种满同一列的空盆。花盆卡也能一次补齐一列。", listOf(CABBAGE, KERNEL, FLOWERPOT, MELON, WALL, FLOWERPOT))
        addGame(SLED, "雪橇区", DAY_POOL, "陆路冰车铺冰，雪橇沿冰加速。辣椒融冰，地刺拦车。", listOf(SPIKEWEED, JALAPENO, THREEPEATER, SPIKEWEED, DOUBLE, SQUASH, JALAPENO))
        addGame(RUSH, "僵尸快跑", DAY_POOL, "全场加速，卡片和攻击也变快。先备好水陆两侧的火力。", pool)
        addGame(HAMMER, DefenseRule.TAP.title, NIGHT_LAWN, "一题两锤。点准从墓碑旁冒出的僵尸，敲中 18 个过关。", listOf(GRAVE))
        addGame(RESERVE, "坚不可摧", DAY_POOL, "用 2400 阳光布阵，出击后不能种植。每次整备补 300 阳光，守过五旗。", listOf(DOUBLE, THREEPEATER, WALL, SNOW, MELON, LILYPAD, TALLNUT, CACTUS))
        addGame(GRAFT_POOL, "植物僵尸2", DAY_POOL, "双发僵尸每轮连射两颗。用坚果挡弹，趁辣椒僵尸到中场前先击倒它。", pool + TALLNUT)
        addGame(GIANT_BOWL, "坚果保龄球2", DAY_LAWN, "铁桶要撞三次。用蓝色巨球一路贯穿，累计击倒 18 个。", listOf(WALL, CHERRY, WALL, TALLNUT, WALL))
        addGame(POGO, "跳跳舞会", ROOFTOP, "跳跳僵尸能连续跳过植物。用高坚果截停，再用投手越坡攻击。", listOf(TALLNUT, CABBAGE, MELON, TALLNUT, KERNEL, SQUASH, FLOWERPOT))
        addGame(MECH, "僵王博士的复仇", NIGHT_ROOF, "加强机甲会呼叫护卫。火球用任意行寒冰菇，冰球用同行辣椒，趁低头集火并清场。", DefenseRule.FINALE.rotation + listOf(ICE, JALAPENO))
    }

    private val vases = listOf(
        DefenseRule.VASE.title to "先砸绿色罐子，部署双发射手。",
        "向左看" to "敌人藏在近侧，用分裂豆向后防守。",
        "第三个罐子" to "用灯笼草照亮罐子，留意会召集同伴的敌人。",
        "连锁反应" to "小丑爆炸会震碎旁边的罐子，先留好空间。",
        "M代表金属" to "铁桶和铁门藏在罐子里，磁力菇和大喷菇能破甲。",
        "巨人藏在罐子里" to "巨人藏在后排，留好窝瓜和樱桃。",
        "跳跳僵尸" to "用高坚果和减速拦截连续跳跃。",
        "又一次连锁反应" to "两边的小丑僵尸可能同时炸开罐子，分行准备火力。",
        "罐子王牌" to "巨人、重甲和跳跃者混合，先照亮再砸罐子。",
        "砸罐子无尽版" to "过盘后带着生命和剩余清扫车继续，看你能连过几盘！"
    )
    private val breaches = listOf(
        "我是僵尸" to "优先找火力薄弱的路线，吃掉一株向日葵获得 125 阳光。",
        "我也是僵尸" to "用撑杆越过前排地雷或坚果。",
        "你能挖过去吗" to "派矿工从地下穿过地刺和坚果，靠近星星时钻出。",
        "全是坚果" to "扶梯可在厚墙留下一条通路。",
        "气球僵尸" to "气球可绕过地面防线，留意仙人掌。",
        "巨人砸坚果" to "巨人僵尸能砸开高坚果，受伤时扔出小鬼。",
        "僵尸摇摆" to "舞王僵尸会叫来伴舞，帮你攻打相邻两行。",
        "三连击" to "选好出场的僵尸，先吃掉挡路的植物。",
        "星星全是我的" to "避开仙人掌和土豆地雷，先找向日葵。",
        "我是僵尸无尽版" to "每盘换阵，吃掉向日葵得 125 阳光，最多带 200 阳光到下一盘。"
    )
    val all = minis + vases.mapIndexed { i, (title, tip) ->
        GardenLevel(PUZZLE, i + 1, VASES, title, NIGHT_LAWN, tip + "砸完所有罐子，用植物完成击倒并清场。")
    } + breaches.mapIndexed { i, (title, tip) ->
        GardenLevel(PUZZLE, i + 11, BREACH, title, NIGHT_LAWN, tip + "答题选兵，点右侧蓝区出发，夺取五颗星。")
    } + (1..11).map { n ->
        val field = if (n == 11) DAY_POOL else DefenseCampaign.themes[(n - 1) % 5].battlefield
        val name = when (field) {
            DAY_LAWN -> "白天"
            NIGHT_LAWN -> "黑夜"
            DAY_POOL -> "泳池"
            FOG_POOL -> "浓雾"
            ROOFTOP -> "屋顶"
            else -> field.title
        }
        val opening = if (field.hasPool) "首旗先守草地，再守水路" else "首旗按提示逐行布防"
        val goal = when { n == 11 -> "每两旗换卡"; n > 5 -> "每两旗整备，守过十旗"; else -> "每旗整备，守过五旗" }
        val deck = when (field) {
            ROOFTOP -> listOf(SUN, CABBAGE, KERNEL, MELON, TALLNUT, CHERRY, UMBRELLA, FLOWERPOT)
            NIGHT_LAWN -> listOf(SUNSHROOM, PUFF, FUME, DOUBLE, WALL, MINE, CHERRY, GRAVE)
            FOG_POOL -> listOf(SUNSHROOM, FUME, SEASHROOM, CACTUS, PLANTERN, JALAPENO, PUFF, LILYPAD)
            DAY_POOL -> listOf(SUN, PEA, DOUBLE, SNOW, TALLNUT, SPIKEWEED, JALAPENO, LILYPAD)
            else -> listOf(SUN, PEA, DOUBLE, SNOW, WALL, MINE, CHERRY, SQUASH)
        }
        GardenLevel(SURVIVAL, n, HOLD, name, field, "$opening。$goal。每旗答对 3 题、植物击倒 2 个，整备保留阵地和阳光。" +
            when (field) {
                ROOFTOP -> "后期用保护伞拦截投篮。"
                DAY_POOL -> "地刺拦冰车，水上高坚果挡海豚。"
                else -> ""
            }, deck)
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
