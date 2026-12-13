package com.game.maths

import android.content.Context

internal enum class DefenseCampaignTheme(val title: String, val battlefield: DefenseBattlefield) {
    LAWN("白天草坪", DefenseBattlefield.DAY_LAWN),
    NIGHT("夜晚草坪", DefenseBattlefield.NIGHT_LAWN),
    POOL("白天泳池", DefenseBattlefield.DAY_POOL),
    FOG_POOL("雾夜泳池", DefenseBattlefield.FOG_POOL),
    ROOF("屋顶", DefenseBattlefield.ROOFTOP)
}

internal data class CampaignSpawnEvent(
    val notBeforeSec: Int,
    val deadlineSec: Int,
    val zombie: ZombieKind,
    val count: Int = 1,
    val telegraphSec: Int = 8
)

internal data class DefenseCampaignLevel(
    val id: Int,
    val theme: DefenseCampaignTheme,
    val battlefield: DefenseBattlefield,
    val title: String,
    val objective: String,
    val difficulty: Int,
    val activeRows: Set<Int>,
    val allowedPlants: Set<DefensePlant>,
    val allowedZombies: Set<ZombieKind>,
    val spawnEvents: List<CampaignSpawnEvent>,
    val budgetOffset: Int,
    val startingSun: Int = 200,
    val skyStarIntervalMs: Long = 9_000L,
    val postKillSpawnDelayMs: Long = 2_000L,
    val flagWaveTimesSec: List<Int> = emptyList(),
    val flagWaveSize: Int = 3,
    val normalSpawnLimit: Int = 5,
    val maxNormalGroupSize: Int = 2,
    val normalSpawnDelayMs: Long = 0L
) {
    val rule = DefenseRule.forLevel(id)
    val chapter get() = (id - 1) / 10 + 1
    val numberInChapter get() = (id - 1) % 10 + 1
    val label get() = "$chapter-${numberInChapter}"
    val columns get() = 9
    val waterRows get() = battlefield.waterRows
    val roofZombiePool: List<ZombieKind>? = if (!battlefield.roof) null else buildList {
        add(ZombieKind.DRIFTER)
        add(ZombieKind.SHELL)
        if (id in 42..49) add(ZombieKind.HEAVY)
        if (id in 43..49) add(ZombieKind.LADDER)
        // Roof raid supplies its own telegraphed drops. Random grabs bypass the warning.
        if (id == 44 || id == 49) add(ZombieKind.BUNGEE)
        if (id in 46..49) add(ZombieKind.CATAPULT)
        if (id in 48..49) add(ZombieKind.GIANT)
        if (id == 49) add(ZombieKind.JACK)
    }
}

internal object DefenseCampaign {
    val themes = DefenseCampaignTheme.entries

    private val objectives = listOf(
        listOf("只守中间一行。先收集阳光，再种豌豆射手。", "种向日葵收集阳光，三行都要有射手。", "路障能挡住不少豌豆，给这一行多种些射手。", "五行草坪都开放了。用坚果墙挡住僵尸，保护后面的射手。", "以同轨聚集与范围处理为重点，降低常规波次压力。", "撑杆僵尸会跳过第一株植物，记得在后面再种一株。", "首次遇见高速僵尸；留意其速度并及时补齐防线。", "铁桶很结实，集中火力打掉它。", "用双发射手对付路障僵尸，留意会跳过前排的撑杆僵尸。", "补给受限下维持稳定防线，预留即时应对资源。"),
        listOf("小喷菇在夜里能直接攻击。读报僵尸的报纸一破，它就会加速。", "用阳光菇收集阳光，给前排留出种蘑菇的位置。", "铁门能挡住豌豆，用大喷菇穿过铁门攻击。", "用墓碑吞噬者清掉墓碑，腾出种植物的地方。", "以障碍与短时处理为重点，压低同时来敌数量。", "橄榄球僵尸跑得快，提前种好寒冰射手。", "胆小菇害怕靠近的僵尸，把它种在后排。", "舞王僵尸会叫来伴舞，先打掉舞王。", "僵尸挤在一起时再用毁灭菇。", "有限补给下应对夜间敌群，保留关键防守卡。"),
        listOf("出现陆地与水路；水路部署需要先放荷叶。", "把窝瓜留给快冲到家门口的僵尸。", "潜水僵尸会躲到水下，等它浮出水面再攻击。", "把缠绕海草放在水里，拖走靠近的僵尸。", "以小体型密集来敌为主题，明确数量与伤害反馈。", "冰车会压坏植物并留下冰道，火爆辣椒可以融冰。", "在陆地上铺地刺拦住冰车，别忘了守住泳池。", "海豚骑士会跳过前排，给水路多留一道防线。", "用高坚果拦住想要跳过防线的僵尸。", "有限水陆补给下完成全场覆盖，荷叶供给保持稳定。"),
        listOf("留意雾里的小丑僵尸，别让它在植物旁边爆炸。", "灯笼草能照亮附近的浓雾，留意水路上的动静。", "气球僵尸会飞过防线，用仙人掌把气球打破。", "用三叶草吹走浓雾和气球僵尸。", "首次遇见雪人僵尸；留意它短暂停留后可能撤退。", "矿工僵尸会钻到后排，用分裂豆防住身后。", "杨桃能向五个方向发射星星，试试种在中间。", "跳跳僵尸能连续跳过植物，用高坚果把它拦下来。", "用磁力菇吸走僵尸的铁桶和铁门。", "短时闪光揭示战场；保留路线、方向和危险提示。"),
        listOf("在花盆里种植物，留意蹦极僵尸落下的位置。", "先放花盆，再种卷心菜投手，让卷心菜越过屋顶的斜坡。", "扶梯僵尸会搭梯子，别只靠坚果墙挡住它。", "白天蘑菇会睡觉，用咖啡豆叫醒它们。", "重点保护后排；空投目标提前标出并限制数量。", "投篮僵尸会把篮球扔向后排，留意落点。", "把叶子保护伞种在投手旁，挡住飞来的篮球。", "集中火力对付巨人僵尸，小心它扔出的小鬼。", "用西瓜投手对付成群的僵尸，保护好后排。", "夜间屋顶首领关；按阶段提示危险路线并留出反制窗口。")
    )

    private val starRatings = listOf(
        listOf(1, 1, 2, 2, 2, 2, 2, 3, 3, 2),
        listOf(2, 2, 3, 3, 2, 3, 3, 3, 4, 3),
        listOf(2, 2, 3, 3, 2, 4, 3, 4, 4, 3),
        listOf(3, 3, 4, 4, 3, 4, 4, 4, 5, 4),
        listOf(3, 3, 4, 4, 3, 4, 4, 5, 5, 5)
    )

    private data class Introduction(val chapter: Int, val level: Int, val zombies: List<ZombieKind>)

    private val introductions = listOf(
        Introduction(1, 3, listOf(ZombieKind.SHELL)),
        Introduction(1, 6, listOf(ZombieKind.VAULT)),
        Introduction(1, 7, listOf(ZombieKind.DASHER)),
        Introduction(1, 8, listOf(ZombieKind.HEAVY)),
        Introduction(2, 1, listOf(ZombieKind.NEWSPAPER)),
        Introduction(2, 3, listOf(ZombieKind.SCREEN)),
        Introduction(2, 6, listOf(ZombieKind.FOOTBALL)),
        Introduction(2, 8, listOf(ZombieKind.DANCER, ZombieKind.BACKUP)),
        Introduction(3, 1, listOf(ZombieKind.DUCK)),
        Introduction(3, 3, listOf(ZombieKind.SNORKEL)),
        Introduction(3, 6, listOf(ZombieKind.ZAMBONI, ZombieKind.BOBSLED)),
        Introduction(3, 8, listOf(ZombieKind.DOLPHIN)),
        Introduction(4, 1, listOf(ZombieKind.JACK)),
        Introduction(4, 3, listOf(ZombieKind.BALLOON)),
        Introduction(4, 5, listOf(ZombieKind.YETI)),
        Introduction(4, 6, listOf(ZombieKind.DIGGER)),
        Introduction(4, 8, listOf(ZombieKind.POGO)),
        Introduction(5, 1, listOf(ZombieKind.BUNGEE)),
        Introduction(5, 3, listOf(ZombieKind.LADDER)),
        Introduction(5, 6, listOf(ZombieKind.CATAPULT)),
        Introduction(5, 8, listOf(ZombieKind.GIANT)),
        Introduction(5, 10, listOf(ZombieKind.BOSS))
    )

    private data class PlantUnlock(val levelId: Int, val plant: DefensePlant)
    private val plantUnlocks = listOf(
        PlantUnlock(1, DefensePlant.PEA), PlantUnlock(2, DefensePlant.SUN),
        PlantUnlock(3, DefensePlant.CHERRY), PlantUnlock(4, DefensePlant.WALL),
        PlantUnlock(6, DefensePlant.MINE), PlantUnlock(7, DefensePlant.SNOW),
        PlantUnlock(8, DefensePlant.CHOMPER), PlantUnlock(9, DefensePlant.DOUBLE),
        PlantUnlock(11, DefensePlant.PUFF), PlantUnlock(12, DefensePlant.SUNSHROOM),
        PlantUnlock(13, DefensePlant.FUME), PlantUnlock(14, DefensePlant.GRAVE),
        PlantUnlock(16, DefensePlant.HYPNO), PlantUnlock(17, DefensePlant.SCAREDY),
        PlantUnlock(18, DefensePlant.ICE), PlantUnlock(19, DefensePlant.DOOM),
        PlantUnlock(21, DefensePlant.LILYPAD), PlantUnlock(22, DefensePlant.SQUASH),
        PlantUnlock(23, DefensePlant.THREEPEATER), PlantUnlock(24, DefensePlant.TANGLE),
        PlantUnlock(26, DefensePlant.JALAPENO), PlantUnlock(27, DefensePlant.SPIKEWEED),
        PlantUnlock(28, DefensePlant.TORCHWOOD), PlantUnlock(29, DefensePlant.TALLNUT),
        PlantUnlock(31, DefensePlant.SEASHROOM), PlantUnlock(32, DefensePlant.PLANTERN),
        PlantUnlock(33, DefensePlant.CACTUS), PlantUnlock(34, DefensePlant.BLOVER),
        PlantUnlock(36, DefensePlant.SPLITPEA), PlantUnlock(37, DefensePlant.STARFRUIT),
        PlantUnlock(38, DefensePlant.PUMPKIN), PlantUnlock(39, DefensePlant.MAGNET),
        PlantUnlock(41, DefensePlant.CABBAGE), PlantUnlock(42, DefensePlant.FLOWERPOT),
        PlantUnlock(43, DefensePlant.KERNEL), PlantUnlock(44, DefensePlant.COFFEE),
        PlantUnlock(46, DefensePlant.GARLIC), PlantUnlock(47, DefensePlant.UMBRELLA),
        PlantUnlock(48, DefensePlant.MARIGOLD), PlantUnlock(49, DefensePlant.MELON)
    )

    val levels: List<DefenseCampaignLevel> = (1..50).map { id ->
        val chapter = (id - 1) / 10
        val local = (id - 1) % 10 + 1
        val levelIntro = introductions.firstOrNull { it.chapter == chapter + 1 && it.level == local }
        val available = introductions.filter { it.chapter < chapter + 1 ||
            it.chapter == chapter + 1 && it.level <= local }.flatMap { it.zombies }.toMutableSet()
        available += ZombieKind.DRIFTER
        if (id >= 2) available += ZombieKind.SIGNAL
        val theme = themes[chapter]
        val battlefield = when (id) {
            35 -> DefenseBattlefield.NIGHT_GARDEN
            50 -> DefenseBattlefield.NIGHT_ROOF
            else -> theme.battlefield
        }
        val rows = when {
            chapter == 0 && local == 1 -> setOf(2)
            chapter == 0 && local in 2..3 -> setOf(1, 2, 3)
            else -> (0 until battlefield.rowCount).toSet()
        }
        val availablePlants = plantUnlocks.filter { it.levelId <= id }.mapTo(mutableSetOf()) { it.plant }
        // The original 5-1 supplies pots during play; this deck-based mode needs them before the reward unlock.
        if (id == 41) availablePlants += DefensePlant.FLOWERPOT
        val eventAt = when {
            id == 41 -> 60
            id == 43 -> 68
            id == 46 -> 72
            id == 48 -> 82
            local in 1..2 -> 32
            local in 3..6 -> 48
            else -> 78
        }
        val event = levelIntro?.takeUnless { id == 35 }?.zombies?.filterNot {
            it in setOf(ZombieKind.BOSS, ZombieKind.BACKUP, ZombieKind.DASHER)
        }
            ?.mapIndexed { index, zombie ->
            val startsAt = eventAt + index * 30
            CampaignSpawnEvent(startsAt, startsAt + 40, zombie, telegraphSec = 8)
        }.orEmpty()
        val budgetOffset = when (local) {
            1, 5 -> -1
            7, 8, 9, 10 -> 1
            else -> 0
        }
        // The 150-second educational battles use fewer, later flag waves.
        val flagSchedule = when {
            id in setOf(1, 5, 15, 35) -> emptyList()
            id <= 8 -> listOf(116)
            id <= 10 -> listOf(96, 135)
            id <= 16 -> listOf(112)
            id <= 20 -> listOf(100, 135)
            id <= 30 -> listOf(103, 135)
            id <= 40 -> listOf(100, 134)
            id == 50 -> emptyList() // The boss is the finale.
            id <= 43 || id == 45 -> listOf(119)
            else -> listOf(104, 135)
        }
        val regularLimit = when {
            id == 1 -> 3
            id <= 4 -> 3
            id <= 10 -> 4
            id <= 20 -> 5
            id in 41..43 || id == 50 -> 3
            id in 44..49 -> 4
            else -> 6
        }
        val groupMax = when {
            id <= 3 -> 1
            id == 25 -> 1 // One pair per regular spawn; flags still bring groups.
            id <= 10 -> 2
            id <= 30 -> 2
            id in 41..43 || id == 50 -> 1
            id in 44..49 -> 2
            else -> 3
        }
        val spawnBonus = when {
            id <= 4 -> 10_000L
            id <= 10 -> 7_000L
            id <= 20 -> 4_000L
            id in 41..43 -> 10_000L
            id in 44..50 -> 7_000L
            else -> 2_000L
        }
        val flagSize = when {
            id <= 4 -> 2
            id <= 10 -> 3
            id <= 20 -> 4
            id == 25 -> 4 // Micro enemies arrive in pairs, including every flag escort.
            id in 41..43 -> 3
            id in 44..50 -> 4
            else -> 5
        }
        DefenseCampaignLevel(
            id = id,
            theme = theme,
            battlefield = battlefield,
            // Keep the classic chapter number and name the new enemy or plant shown in the almanac.
            title = DefenseRule.forLevel(id)?.title
                ?: levelIntro?.zombies?.firstOrNull()?.title?.substringBefore('（')
                ?: plantUnlocks.firstOrNull { it.levelId == id }?.plant?.title ?: theme.title,
            objective = DefenseRule.forLevel(id)?.help ?: objectives[chapter][local - 1],
            difficulty = starRatings[chapter][local - 1],
            activeRows = rows,
            allowedPlants = availablePlants,
            allowedZombies = available,
            spawnEvents = event,
            budgetOffset = budgetOffset.coerceIn(-2, 2),
            startingSun = when { id == 1 -> 150; DefenseRule.forLevel(id) != null -> 0; else -> 200 },
            postKillSpawnDelayMs = (10_000L - starRatings[chapter][local - 1] * 1_000L).coerceAtLeast(5_000L),
            flagWaveTimesSec = flagSchedule,
            flagWaveSize = flagSize,
            normalSpawnLimit = regularLimit,
            maxNormalGroupSize = groupMax,
            normalSpawnDelayMs = spawnBonus
        )
    }

    fun level(id: Int) = levels.getOrNull(id - 1)
    fun defaultDeck(level: DefenseCampaignLevel): List<DefensePlant> {
        level.rule?.let { rule ->
            return (rule.rotation + if (rule == DefenseRule.FINALE)
                listOf(DefensePlant.ICE, DefensePlant.JALAPENO) else emptyList()).distinct()
        }
        if (level.battlefield.roof) return listOf(
            DefensePlant.SUN, DefensePlant.CABBAGE, DefensePlant.WALL, DefensePlant.SQUASH,
            DefensePlant.CHERRY, DefensePlant.UMBRELLA, DefensePlant.KERNEL, DefensePlant.FLOWERPOT
        ).filter { it in level.allowedPlants }
        val required = when {
            level.battlefield.hasPool -> DefensePlant.LILYPAD
            else -> null
        }
        return (level.allowedPlants.filter { it != required }.take(7) +
            listOfNotNull(required?.takeIf { it in level.allowedPlants })).take(8)
    }
}

internal object DefenseCampaignProgress {
    private const val FILE = "star_guard_campaign"
    private const val KEY_UNLOCKED = "unlocked_level"

    fun unlockedThrough(context: Context): Int {
        if (BuildConfig.UNLOCK_DEFENSE_CAMPAIGN) return DefenseCampaign.levels.size
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getInt(KEY_UNLOCKED, 1).coerceIn(1, 50)
    }

    fun complete(context: Context, id: Int) {
        if (BuildConfig.UNLOCK_DEFENSE_CAMPAIGN) return
        val preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val next = (id + 1).coerceAtMost(50)
        if (next > preferences.getInt(KEY_UNLOCKED, 1)) {
            preferences.edit().putInt(KEY_UNLOCKED, next).apply()
        }
    }
}
