package com.game.maths

import android.content.Context
import kotlin.random.Random

internal const val MINE_ARMING_MS = 6_000L
internal const val STAR_REWARD = 25
internal const val SMALL_SUN_REWARD = 15
private const val LARGE_SUN_REWARD = 75
private const val MARIGOLD_COIN_REWARD = 50
internal const val CHOMPER_BITE_MS = 720L
internal const val CHERRY_FUSE_MS = 650L
internal const val DOOM_CRATER_MS = 180_000L
private const val DOOM_RADIUS = 3.5f
internal const val STAR_FLIGHT_MS = 620L
internal const val SUN_CHANGE_MS = 1_500L
internal const val MOWER_START_X = .20f

private val SHIELD_BYPASS_SHOTS = setOf(PlantKind.PIERCE, PlantKind.LOB, PlantKind.LOB_SLOW,
    PlantKind.GLOOM, PlantKind.SPIKE, PlantKind.KELP, PlantKind.COB, PlantKind.BLAST,
    PlantKind.ROW_BLAST)
private val DAMAGEABLE_GEAR = setOf(ZombieKind.SHELL, ZombieKind.HEAVY, ZombieKind.NEWSPAPER,
    ZombieKind.SCREEN, ZombieKind.FOOTBALL, ZombieKind.LADDER)
private val TOOL_GEAR = setOf(ZombieKind.DIGGER, ZombieKind.JACK, ZombieKind.POGO)
private val POOL_ZOMBIES = setOf(ZombieKind.DUCK, ZombieKind.SNORKEL, ZombieKind.DOLPHIN)
internal val FLOAT_VARIANT_ZOMBIES = setOf(ZombieKind.DRIFTER, ZombieKind.SIGNAL, ZombieKind.SHELL, ZombieKind.HEAVY)
private val POOL_ROWS = setOf(2, 3)
private val WATER_PLANTS = setOf(DefensePlant.LILYPAD, DefensePlant.TANGLE,
    DefensePlant.SEASHROOM, DefensePlant.CATTAIL)
private val WATER_LANE_ZOMBIES = POOL_ZOMBIES + ZombieKind.ZAMBONI + ZombieKind.BOBSLED
private val MAGNETIZABLE_ZOMBIES = setOf(ZombieKind.HEAVY, ZombieKind.SCREEN, ZombieKind.FOOTBALL,
    ZombieKind.DIGGER, ZombieKind.JACK, ZombieKind.POGO, ZombieKind.LADDER)
private val MUSHROOMS = setOf(DefensePlant.PUFF, DefensePlant.SUNSHROOM, DefensePlant.FUME,
    DefensePlant.SCAREDY, DefensePlant.ICE, DefensePlant.DOOM, DefensePlant.SEASHROOM, DefensePlant.HYPNO,
    DefensePlant.GLOOM, DefensePlant.MAGNET)

internal enum class DefenseDifficulty(
    val title: String, val keepsRunningWhileAnswering: Boolean,
    val firstSpawnMs: Long, val baseSpawnMs: Long, val minSpawnMs: Long, val waveThreatBudget: Int
) {
    RELAXED("简单", false, 32_000, 30_000, 27_000, 3),
    HARD("困难", true, 26_000, 25_000, 22_000, 4),
    NIGHTMARE("噩梦", true, 20_000, 21_000, 18_000, 5)
}

internal enum class DefenseBattlefield(
    val title: String, val detail: String, val hasPool: Boolean = false,
    val night: Boolean = false, val fog: Boolean = false, val roof: Boolean = false
) {
    LAWN_POOL("草坪 + 泳池", "两侧草地；中央两行需要荷叶", hasPool = true),
    NIGHT_GARDEN("夜间墓园", "月色草地、墓碑与会散开的迷雾", night = true, fog = true),
    ROOFTOP("白天屋顶", "左侧五列斜坡、右侧平顶；直射弹会撞瓦", roof = true),
    DAY_LAWN("白天草坪", "五行草地；天空每 9 秒生成阳光"),
    NIGHT_LAWN("夜晚草坪", "月光与暗色草地；夜间蘑菇自然苏醒", night = true),
    DAY_POOL("白天泳池", "六行场地；中央两行为水路", hasPool = true),
    FOG_POOL("雾夜泳池", "夜色、双水路与移动迷雾", hasPool = true, night = true, fog = true),
    NIGHT_ROOF("夜间屋顶", "暗色瓦顶；左坡挡直射弹，投手越坡", night = true, roof = true);

    val rowCount get() = if (hasPool) 6 else 5
    val waterRows get() = if (hasPool) POOL_ROWS else emptySet()
    val graveCells get() = if (hasPool) setOf(0 to 2, 1 to 6, 4 to 4, 5 to 7)
        else setOf(0 to 2, 1 to 6, 3 to 4, 4 to 7)
}

internal object DefensePreferences {
    private const val FILE = "star_guard_settings"
    fun load(context: Context): DefenseDifficulty {
        val value = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString("difficulty", DefenseDifficulty.RELAXED.name)
        return DefenseDifficulty.entries.firstOrNull { it.name == value }
            ?: DefenseDifficulty.RELAXED
    }
    fun save(context: Context, value: DefenseDifficulty) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("difficulty", value.name).apply()
    }
}

internal enum class DefensePlant(
    val title: String, val cost: Int, val rechargeMs: Long,
    val health: Int, val damage: Int, val intervalMs: Long,
    val kind: PlantKind
) {
    SUN("向日葵", 50, 7_500, 240, 0, 24_000, PlantKind.GENERATOR),
    PEA("豌豆射手", 100, 7_500, 300, 20, 1_425, PlantKind.SHOT),
    CHERRY("樱桃炸弹", 150, 50_000, 300, 1_800, 0, PlantKind.BLAST),
    WALL("坚果墙", 50, 30_000, 4_000, 0, 0, PlantKind.WALL),
    MINE("土豆地雷", 25, 30_000, 300, 1_800, 0, PlantKind.MINE),
    SNOW("寒冰射手", 175, 7_500, 300, 20, 1_425, PlantKind.SLOW_SHOT),
    CHOMPER("大嘴花", 150, 7_500, 300, 1_800, 42_000, PlantKind.EAT),
    DOUBLE("双发射手", 200, 7_500, 300, 40, 1_425, PlantKind.DOUBLE_SHOT),
    PUFF("小喷菇", 0, 7_500, 300, 20, 1_425, PlantKind.SHOT),
    SUNSHROOM("阳光菇", 25, 7_500, 240, 0, 24_000, PlantKind.GENERATOR),
    FUME("大喷菇", 75, 7_500, 300, 20, 1_000, PlantKind.PIERCE),
    GRAVE("墓碑吞噬者", 75, 7_500, 300, 0, 0, PlantKind.SUPPORT),
    HYPNO("魅惑菇", 75, 30_000, 300, 0, 0, PlantKind.SUPPORT),
    SCAREDY("胆小菇", 25, 7_500, 300, 20, 1_425, PlantKind.SHOT),
    ICE("寒冰菇", 75, 50_000, 300, 0, 0, PlantKind.FREEZE),
    DOOM("毁灭菇", 125, 50_000, 300, 1_800, 0, PlantKind.BLAST),
    LILYPAD("荷叶", 25, 7_500, 300, 0, 0, PlantKind.AQUATIC),
    SQUASH("窝瓜", 50, 30_000, 300, 1_800, 0, PlantKind.EAT),
    THREEPEATER("三线射手", 325, 7_500, 300, 20, 1_425, PlantKind.TRIPLE_SHOT),
    TANGLE("缠绕海草", 25, 7_500, 300, 1_800, 0, PlantKind.KELP),
    JALAPENO("火爆辣椒", 125, 50_000, 300, 1_800, 0, PlantKind.ROW_BLAST),
    SPIKEWEED("地刺", 100, 7_500, 300, 20, 1_000, PlantKind.SPIKE),
    TORCHWOOD("火炬树桩", 175, 7_500, 1_200, 0, 0, PlantKind.TORCH),
    TALLNUT("高坚果", 125, 30_000, 8_000, 0, 0, PlantKind.WALL),
    SEASHROOM("海蘑菇", 0, 30_000, 300, 20, 1_425, PlantKind.SHOT),
    PLANTERN("灯笼草", 25, 30_000, 300, 0, 0, PlantKind.SUPPORT),
    CACTUS("仙人掌", 125, 7_500, 300, 20, 1_425, PlantKind.CACTUS),
    BLOVER("三叶草", 100, 7_500, 300, 0, 0, PlantKind.SUPPORT),
    SPLITPEA("分裂豆", 125, 7_500, 300, 20, 1_425, PlantKind.SPLIT_SHOT),
    STARFRUIT("杨桃", 125, 7_500, 300, 20, 1_425, PlantKind.STAR_SHOT),
    PUMPKIN("南瓜头", 125, 30_000, 4_000, 0, 0, PlantKind.PUMPKIN),
    MAGNET("磁力菇", 100, 7_500, 300, 0, 0, PlantKind.MAGNET),
    CABBAGE("卷心菜投手", 100, 7_500, 300, 40, 2_000, PlantKind.LOB),
    FLOWERPOT("花盆", 25, 7_500, 300, 0, 0, PlantKind.SUPPORT),
    KERNEL("玉米投手", 100, 7_500, 300, 20, 2_000, PlantKind.LOB_SLOW),
    COFFEE("咖啡豆", 75, 7_500, 300, 0, 0, PlantKind.COFFEE),
    GARLIC("大蒜", 50, 7_500, 400, 0, 0, PlantKind.GARLIC),
    UMBRELLA("叶子保护伞", 100, 7_500, 300, 0, 0, PlantKind.UMBRELLA),
    MARIGOLD("金盏花", 50, 7_500, 240, 0, 30_000, PlantKind.GENERATOR),
    MELON("西瓜投手", 300, 7_500, 300, 80, 3_000, PlantKind.LOB),
    GATLING("机枪豌豆", 250, 50_000, 300, 80, 1_425, PlantKind.GATLING),
    TWINSUN("双子向日葵", 150, 50_000, 240, 0, 24_000, PlantKind.TWIN_GENERATOR),
    GLOOM("忧郁菇", 150, 50_000, 300, 20, 1_900, PlantKind.GLOOM),
    CATTAIL("香蒲", 225, 50_000, 300, 20, 1_425, PlantKind.CATTAIL),
    WINTERMELON("冰西瓜投手", 200, 50_000, 300, 80, 3_000, PlantKind.LOB_SLOW),
    GOLDMAGNET("金磁力菇", 50, 50_000, 300, 0, 0, PlantKind.MAGNET),
    SPIKEROCK("地刺王", 125, 50_000, 900, 40, 1_000, PlantKind.SPIKE),
    COB("玉米加农炮", 500, 50_000, 3_000, 1_800, 34_750, PlantKind.COB),
    IMITATER("模仿者", 0, 0, 300, 0, 0, PlantKind.UPGRADE)
}

internal enum class PlantKind {
    GENERATOR, TWIN_GENERATOR, SHOT, SLOW_SHOT, DOUBLE_SHOT, TRIPLE_SHOT,
    WALL, BLAST, MINE, PIERCE, EAT, FREEZE, ROW_BLAST, SPIKE, SUPPORT, AQUATIC,
    TORCH, CACTUS, SPLIT_SHOT, STAR_SHOT, PUMPKIN, MAGNET, LOB, LOB_SLOW,
    COFFEE, GARLIC, UMBRELLA, GATLING, GLOOM, CATTAIL, COB, KELP, UPGRADE
}

internal enum class ZombieKind(
    val title: String, val health: Int, val armor: Int, val speed: Float,
    val biteMs: Long, val behavior: ZombieBehavior
) {
    DRIFTER("普通僵尸", 190, 0, .22f, 1_000, ZombieBehavior.WALK),
    SIGNAL("旗帜僵尸", 190, 0, .22f, 1_000, ZombieBehavior.WALK),
    SHELL("路障僵尸", 190, 370, .22f, 1_000, ZombieBehavior.ARMOR),
    VAULT("撑杆僵尸", 335, 0, .30f, 1_000, ZombieBehavior.VAULT),
    HEAVY("铁桶僵尸", 190, 1_100, .18f, 1_000, ZombieBehavior.ARMOR),
    DASHER("高速僵尸", 190, 0, .48f, 1_000, ZombieBehavior.FAST),
    NEWSPAPER("读报僵尸", 190, 150, .22f, 1_000, ZombieBehavior.RAGE),
    SCREEN("铁门僵尸", 190, 1_100, .22f, 1_000, ZombieBehavior.SHIELD),
    FOOTBALL("橄榄球僵尸", 190, 1_500, .40f, 1_000, ZombieBehavior.FAST),
    DANCER("舞王僵尸", 340, 0, .30f, 1_000, ZombieBehavior.SUMMON),
    BACKUP("伴舞僵尸", 190, 0, .22f, 1_000, ZombieBehavior.WALK),
    DUCK("鸭子救生圈僵尸", 190, 0, .22f, 1_000, ZombieBehavior.WALK),
    SNORKEL("潜水僵尸", 190, 0, .25f, 1_000, ZombieBehavior.DIVE),
    ZAMBONI("冰车僵尸", 1_350, 0, .30f, 1_000, ZombieBehavior.CRUSH),
    BOBSLED("雪橇僵尸小队", 760, 300, .52f, 1_000, ZombieBehavior.SLED),
    DOLPHIN("海豚骑士僵尸", 340, 0, .80f, 1_000, ZombieBehavior.VAULT),
    JACK("小丑僵尸", 340, 0, .42f, 1_000, ZombieBehavior.EXPLODE),
    BALLOON("气球僵尸", 190, 20, .40f, 1_000, ZombieBehavior.AIRBORNE),
    DIGGER("矿工僵尸", 290, 100, .32f, 1_000, ZombieBehavior.DIGGER),
    POGO("跳跳僵尸", 340, 0, .52f, 1_000, ZombieBehavior.POGO),
    YETI("雪人僵尸", 1_000, 0, .32f, 1_000, ZombieBehavior.YETI),
    BUNGEE("蹦极僵尸", 400, 0, .35f, 1_000, ZombieBehavior.BUNGEE),
    LADDER("扶梯僵尸", 340, 500, .24f, 1_000, ZombieBehavior.LADDER),
    CATAPULT("投篮僵尸", 1_350, 0, .20f, 1_000, ZombieBehavior.CATAPULT),
    GIANT("巨人僵尸", 3_000, 0, .12f, 1_000, ZombieBehavior.GIANT),
    IMP("小鬼僵尸", 70, 0, .52f, 800, ZombieBehavior.FAST),
    BOSS("僵王博士", 8_000, 1_500, .12f, 1_000, ZombieBehavior.BOSS)
}

internal enum class ZombieBehavior {
    WALK, FAST, ARMOR, VAULT, RAGE, SHIELD, SUMMON, DIVE, CRUSH, SLED,
    EXPLODE, AIRBORNE, BUNGEE, DIGGER, POGO, LADDER, CATAPULT, GIANT, YETI, BOSS
}

internal data class DefensePlantUnit(
    var type: DefensePlant, val row: Int, val col: Int,
    var health: Int = type.health,
    var elapsedMs: Long = if (type.kind == PlantKind.EAT) type.intervalMs else 0L,
    var armed: Boolean = type.kind != PlantKind.MINE,
    var attackMs: Long = 0L, var frightened: Boolean = false,
    var awake: Boolean = type !in MUSHROOMS,
    var ageMs: Long = 0L,
    var laddered: Boolean = false, var activated: Boolean = false,
    var targetZombieId: Long = -1L, var disguiseType: DefensePlant? = null,
    var transformingMs: Long = 0L, var hurtMs: Long = 0L, var facingLeft: Boolean = false,
    var fumesLeft: Int = 0, var nextFumeMs: Long = 0L,
    var stretchMs: Long = 0L, var magnetCooldownMs: Long = 0L
)

internal val DefensePlantUnit.mature get() = type != DefensePlant.SUNSHROOM || ageMs >= 120_000L

internal fun DefensePlantUnit.inNineCells(zombie: DefenseZombieUnit) =
    zombie.row in row-1..row+1 && zombie.x >= col - 1f && zombie.x < col + 2f

internal const val FUME_STEP_MS = 240L
private const val FUME_END_FROM_COLUMN = .5f + 4f

internal val DefensePlant.stackLayer: Int
    get() = when (this) {
        DefensePlant.FLOWERPOT, DefensePlant.LILYPAD -> 0
        DefensePlant.PUMPKIN -> 2
        else -> 1
    }

internal val DefensePlant.upgradeBase: DefensePlant?
    get() = when (this) {
        DefensePlant.GATLING -> DefensePlant.DOUBLE
        DefensePlant.TWINSUN -> DefensePlant.SUN
        DefensePlant.GLOOM -> DefensePlant.FUME
        DefensePlant.CATTAIL -> DefensePlant.LILYPAD
        DefensePlant.WINTERMELON -> DefensePlant.MELON
        DefensePlant.GOLDMAGNET -> DefensePlant.MAGNET
        DefensePlant.SPIKEROCK -> DefensePlant.SPIKEWEED
        DefensePlant.COB -> DefensePlant.KERNEL
        else -> null
    }

internal fun DefensePlant.plantingHint(): String = when (this) {
    DefensePlant.COFFEE -> "点沉睡的蘑菇唤醒"
    DefensePlant.GRAVE -> "点墓碑清除"
    DefensePlant.COB -> "点两株相邻玉米投手中的一株"
    DefensePlant.PUMPKIN -> "点高亮格套上南瓜头"
    else -> upgradeBase?.let { "点${it.title}升级" } ?: "点高亮格种下"
}

internal val DefensePlantUnit.stackLayer: Int
    get() = (disguiseType ?: type).stackLayer

internal fun DefensePlantUnit.occupiesColumn(column: Int) =
    column == col || type == DefensePlant.COB && column == col + 1

internal val DefensePlantUnit.centerColumn: Float
    get() = col + if (type == DefensePlant.COB) 1f else .5f

private val FRONT_PLANT_ORDER = compareBy<DefensePlantUnit> {
    if (it.type == DefensePlant.COB) it.col + 1 else it.col
}.thenBy { it.stackLayer }
private val REAR_PLANT_ORDER = compareByDescending<DefensePlantUnit> { it.col }.thenBy { it.stackLayer }

private fun DefenseZombieUnit.hasMetalGear() = !equipmentRemoved && type in MAGNETIZABLE_ZOMBIES &&
    (type != ZombieKind.DIGGER || underground)
private fun DefenseZombieUnit.isMowerTarget() = !underground && !friendly && !inFlight &&
    type.behavior != ZombieBehavior.BUNGEE && type.behavior != ZombieBehavior.BOSS

internal data class DefenseZombieUnit(
    val id: Long, val type: ZombieKind, var row: Int,
    var x: Float, var health: Int = type.health, var armor: Int = type.armor,
    var biteElapsedMs: Long = 0L, var slowedMs: Long = 0L, var jumped: Boolean = false,
    var specialMs: Long = 0L, var angry: Boolean = false, var underground: Boolean = type == ZombieKind.DIGGER,
    var returning: Boolean = false,
    var summoned: Boolean = false, var friendly: Boolean = false, var spawnBudgetCost: Int = 0,
    var equipmentRemoved: Boolean = false,
    var swallowedMs: Long = 0L, var swallowedByCol: Int = -1, var stunnedMs: Long = 0L,
    var actionMs: Long = 0L, var jumpingMs: Long = 0L, var retreating: Boolean = false,
    var diveUnderwater: Boolean = true, var targetRow: Int = -1, var targetCol: Int = -1,
    var attackTriggered: Boolean = false, var gearLostMs: Long = 0L,
    var capturedPlantType: DefensePlant? = null, var mowerCrushedMs: Long = 0L,
    var graft: GraftAttack? = null,
    val sledSeat: Int = -1,
    var emergingMs: Long = 0L, var turnAfterDig: Boolean = false,
    var diggerPauseMs: Long = 0L, var fallingMs: Long = 0L, var throwMs: Long = 0L,
    val dancerId: Long = -1L, val danceSlot: Int = -1,
    var ballsLeft: Int = if (type == ZombieKind.CATAPULT) CATAPULT_AMMO else 0,
    var boxOpensMs: Long = -1L, var boxFuseMs: Long = 0L
) {
    val airborne get() = type == ZombieKind.BALLOON && armor > 0
    val bud get() = graft?.type
    // Presentation only. Lane ownership and combat keep their original timing.
    var animationMs = 0L
    var jumpStartX = x
    var jumpDurationMs = jumpingMs
    var biting = false
    val totalHealth get() = health + armor
    val spawnArmor = armor
    var spawnHealth = totalHealth
    val healthFraction get() = (totalHealth.toFloat() / spawnHealth.coerceAtLeast(1)).coerceIn(0f, 1f)
}

internal data class DefenseShot(
    var row: Int, var x: Float, var damage: Int, var slows: Boolean,
    var splash: Float = 0f, val pierces: Boolean = false, val speed: Float = .004f,
    val direction: Float = 1f, val targetKind: PlantKind = PlantKind.SHOT,
    val splashRows: Int = 0, val launchX: Float = x, val landingX: Float = x,
    val flightDurationMs: Long = 0L, var flightElapsedMs: Long = 0L,
    val arcHeightCells: Float = 0f, var arcOffsetCells: Float = 0f,
    val sourceType: DefensePlant = DefensePlant.PEA,
    val sourceCol: Int = launchX.toInt(),
    val homing: Boolean = false, var targetId: Long = -1L,
    var lane: Float = row.toFloat(), var targetX: Float = landingX, var targetLane: Float = row.toFloat(),
    val vectorShot: Boolean = false, val laneDirection: Float = 0f,
    val stuns: Boolean = false, val butter: Boolean = false,
    val roofBlockAtX: Float? = null,
    val impactAtEnd: Boolean = false, val impactRow: Int = row, val impactX: Float = landingX,
    var burning: Boolean = false, var spent: Boolean = false,
    val hitIds: MutableSet<Long> = mutableSetOf(), val aimsAtMech: Boolean = false,
    val sourceRow: Int = row, val burstIndex: Int = 0, var delayMs: Long = 0,
    val highSpike: Boolean = false
)
internal data class FallingStar(
    val id: Long, val row: Int, val col: Int, var progress: Float = 0f, var ageMs: Long = 0L,
    val value: Int = STAR_REWARD, val coin: Boolean = false, val largeSun: Boolean = false
)
internal data class StarFlight(
    val row: Int, val col: Int, val dropProgress: Float, val delayMs: Long = 0L,
    var elapsedMs: Long = 0L, val largeSun: Boolean = false
)
internal data class SunChange(
    val row: Int, val col: Int, val amount: Int, val reason: String, val at: Long, val balance: Int
)
internal data class DefenseExplosion(
    val row: Int, val x: Float, var remainingMs: Long = 500L,
    val durationMs: Long = 500L, val radiusCells: Float = .8f,
    val kind: DefenseEffectKind = DefenseEffectKind.BLAST, val endRow: Int = row,
    val endX: Float = x
)
internal enum class DefenseEffectKind { BLAST, FREEZE, FLAME_ROW, WIND, MAGNET, CHARM, WAKE, SQUASH, KELP, TRANSFORM, SHIELD, ROOF_IMPACT, NUT_IMPACT, NUT_BLAST, MOWER }
internal val DefenseExplosion.progress: Float
    get() = (1f - remainingMs / durationMs.toFloat()).coerceIn(0f, 1f)
internal val DefenseExplosion.mowerX: Float
    get() = x + (9.30f - x) * progress

internal data class DefenseZombieShot(
    val row: Int, val col: Int, val targetRow: Int, val targetCol: Int,
    var remainingMs: Long = 650L, val durationMs: Long = 650L, val damage: Int = 160,
    val launchX: Float = col + .5f, val source: ZombieKind = ZombieKind.CATAPULT
)
internal data class DefenseQuestion(
    val problem: MathProblem, val starId: Long, val row: Int, val col: Int,
    val dropProgress: Float, val value: Int = STAR_REWARD,
    val largeSun: Boolean = false, val challengeHint: String? = null,
    val card: SupplyCard? = null, var draft: String = ""
)

internal class DefenseEngine(
    private val random: Random = BattleRandom(),
    val battlefield: DefenseBattlefield = DefenseBattlefield.LAWN_POOL,
    val campaignLevel: DefenseCampaignLevel? = null,
    val gardenLevel: GardenLevel? = null
) {
    var garden = gardenLevel?.let { GardenRun(it, random) }
        private set
    private fun makeSupply() = (gardenLevel?.rule ?: campaignLevel?.rule)?.let { SpecialBattle(it, random, gardenLevel) }
    var special = makeSupply()
        private set
    val plants = mutableListOf<DefensePlantUnit>()
    val zombies = mutableListOf<DefenseZombieUnit>()
    val shots = mutableListOf<DefenseShot>()
    val stars = mutableListOf<FallingStar>()
    val starFlights = mutableListOf<StarFlight>()
    val gardenBalance: Int? get() = garden?.let {
        when {
            it.reverse -> it.puzzle!!.budget
            it.reserve -> it.arcade!!.points
            else -> null
        }
    }
    // Planning freezes combat. Use a separate clock for receipts and refund flights.
    var sunEffectMs = 0L
        private set
    private val activeChanges = mutableListOf<SunChange>()
    val sunChanges: List<SunChange> get() = activeChanges
    var lastSunChange: SunChange? = null
        private set
    val explosions = mutableListOf<DefenseExplosion>()
    val zombieShots = mutableListOf<DefenseZombieShot>()
    val graftPeas = mutableListOf<GraftPea>()
    // Expiry uses battle time. Pausing, leaving the app and changing cards do not age a crater.
    val craters = mutableMapOf<Pair<Int, Int>, Long>()
    val gravestones = mutableSetOf<Pair<Int, Int>>()
    val iceTrails = mutableMapOf<Pair<Int, Int>, Long>()
    val mowerRows = initialMowerRows().toMutableSet()
    val readyAt = mutableMapOf<DefensePlant, Long>()
    var selected: DefensePlant? = null
    var cobTargeting: DefensePlantUnit? = null
    var shovelMode = false
    var question: DefenseQuestion? = null
    var sun = campaignLevel?.startingSun ?: 200
        private set
    var lives = 5
        private set
    var answeredCorrectly = 0
        private set
    var answeredIncorrectly = 0
        private set
    var lastAutoPickupAward = 0
        private set
    var collectedStars = 0
        private set
    var autoPickupCharges = 0
        private set
    var elapsedMs = 0L
        private set
    var plantHitSoundEvents = 0L
        private set
    var zombieBiteSoundEvents = 0L
        private set
    var finished = false
        private set
    var won = false
        private set
    private var spawnMs = 0L
    private var threatWave = -1
    private var threatUsed = 0
    private var spawnGroups = 0
    private var normalSpawnedGroups = 0
    private var nextFlagWaveIndex = 0
    private val pendingFlagWave = mutableListOf<ZombieKind?>()
    private var nextFlagUnitAtMs = 0L
    private var currentDifficulty = DefenseDifficulty.RELAXED
    val attackWaveCount get() = spawnGroups
    private var sunMs = 0L
    private var regularSunsSinceLarge = 0
    private var nextLargeSunChallengeUsesRange = true
    private var nextId = 1L
    var imitaterTarget: DefensePlant? = null
        private set
    private var fogClearedUntilMs = 0L
    val fogStartColumn: Int? get() = when {
        !battlefield.fog || campaignLevel?.id == 35 -> null
        special?.rule == DefenseRule.STORM -> if (elapsedMs % 10_000 < 3_000) null else 4
        campaignLevel?.id == 31 -> 6
        campaignLevel?.id in 32..34 || campaignLevel?.id == 36 -> 5
        campaignLevel?.id in 37..39 -> 4
        else -> 6
    }
    private var bossSpawned = false
    private val triggeredCampaignEvents = mutableSetOf<Int>()
    private val mowerSpawnBlockedUntilMs = mutableMapOf<Int, Long>()

    // Timers use battle time only. Time spent outside the app never advances a wave.
    fun save(out: BattleWriter) = with(out) {
        writeLong((random as? BattleRandom)?.state ?: 0L)
        writeLong(elapsedMs)
        writeLong(nextId)
        writeInt(sun)
        writeInt(lives)
        writeInt(answeredCorrectly)
        writeInt(answeredIncorrectly)
        writeInt(lastAutoPickupAward)
        writeInt(collectedStars)
        writeInt(autoPickupCharges)
        writeLong(sunMs)
        writeInt(regularSunsSinceLarge)
        writeBoolean(nextLargeSunChallengeUsesRange)
        writeLong(fogClearedUntilMs)
        writeLong(spawnMs)
        writeInt(threatWave)
        writeInt(threatUsed)
        writeInt(spawnGroups)
        writeInt(normalSpawnedGroups)
        writeInt(nextFlagWaveIndex)
        items(pendingFlagWave) { enumOrNull(it) }
        writeLong(nextFlagUnitAtMs)
        enum(currentDifficulty)
        writeBoolean(bossSpawned)
        items(triggeredCampaignEvents) { writeInt(it) }
        items(mowerRows) { writeInt(it) }
        items(mowerSpawnBlockedUntilMs.entries) { writeInt(it.key); writeLong(it.value) }
        items(craters.entries) { writeInt(it.key.first); writeInt(it.key.second); writeLong(it.value) }
        items(gravestones) { writeInt(it.first); writeInt(it.second) }
        items(iceTrails.entries) { writeInt(it.key.first); writeInt(it.key.second); writeLong(it.value) }
        items(readyAt.entries) { enum(it.key); writeLong(it.value) }
        items(plants) { plant(it) }
        items(zombies) { zombie(it) }
        items(shots) { shot(it) }
        items(stars) { star(it) }
        items(zombieShots) { zombieShot(it) }
        items(graftPeas) { graftPea(it) }
        items(explosions) {
            writeInt(it.row); writeFloat(it.x); writeLong(it.remainingMs); writeLong(it.durationMs)
            writeFloat(it.radiusCells); enum(it.kind); writeInt(it.endRow); writeFloat(it.endX)
        }
        enumOrNull(selected)
        enumOrNull(imitaterTarget)
        writeBoolean(shovelMode)
        writeInt(plants.indexOfFirst { it === cobTargeting })
        garden?.save(this)
        special?.save(this)
        optional(question) { q ->
            val index = q.card?.let { checkNotNull(special).cards.indexOf(it).also { i -> require(i >= 0) } }
            writeInt(index ?: -1)
            if (index == null) problem(q.problem)
            writeLong(q.starId); writeInt(q.row); writeInt(q.col); writeFloat(q.dropProgress)
            writeInt(q.value); writeBoolean(q.largeSun); optional(q.challengeHint) { writeUTF(it) }
        }
    }

    // Restore a newly constructed engine directly. start() would issue the opening supplies twice.
    fun restore(input: BattleReader, format: Int) = with(input) {
        (random as BattleRandom).state = readLong()
        elapsedMs = readLong()
        nextId = readLong()
        sun = readInt()
        lives = readInt()
        answeredCorrectly = readInt()
        answeredIncorrectly = readInt()
        lastAutoPickupAward = readInt()
        collectedStars = readInt()
        autoPickupCharges = readInt()
        sunMs = readLong()
        regularSunsSinceLarge = readInt()
        nextLargeSunChallengeUsesRange = readBoolean()
        fogClearedUntilMs = readLong()
        spawnMs = readLong()
        threatWave = readInt()
        threatUsed = readInt()
        spawnGroups = readInt()
        normalSpawnedGroups = readInt()
        nextFlagWaveIndex = readInt()
        pendingFlagWave.addAll(items { enumOrNull<ZombieKind>() })
        nextFlagUnitAtMs = readLong()
        currentDifficulty = enum()
        bossSpawned = readBoolean()
        triggeredCampaignEvents.addAll(items { readInt() })
        mowerRows.clear()
        mowerRows.addAll(items { readInt() })
        mowerSpawnBlockedUntilMs.putAll(items { readInt() to readLong() })
        if (format >= 3) {
            craters.putAll(items {
                val cell = readInt() to readInt()
                val expires = readLong()
                require(cell.first in 0 until battlefield.rowCount && cell.second in 0..8)
                require(expires - elapsedMs in 1L..DOOM_CRATER_MS)
                cell to expires
            })
        } else {
            // v1/v2 saved the whole blast disc without a centre or timestamp. Release only those
            // obsolete placement locks rather than guessing a new permanent obstruction.
            items { readInt() to readInt() }
        }
        gravestones.addAll(items { readInt() to readInt() })
        iceTrails.putAll(items { (readInt() to readInt()) to readLong() })
        readyAt.putAll(items { enum<DefensePlant>() to readLong() })
        plants.addAll(items { plant() })
        zombies.addAll(items { zombie() })
        shots.addAll(items { shot() })
        stars.addAll(items { star() })
        zombieShots.addAll(items { zombieShot() })
        graftPeas.addAll(items { graftPea() })
        explosions.addAll(items {
            DefenseExplosion(readInt(), readFloat(), readLong(), readLong(), readFloat(), enum(), readInt(), readFloat())
        })
        selected = enumOrNull<DefensePlant>()
        imitaterTarget = enumOrNull<DefensePlant>()
        shovelMode = readBoolean()
        cobTargeting = readInt().takeUnless { it == -1 }?.let { plants[it] }
        garden?.restore(this)
        special?.restore(this)
        question = optional {
            val card = readInt().takeUnless { it == -1 }?.let { checkNotNull(special).cards[it] }
            val pending = if (card == null) problem() else checkNotNull(card.problem)
            DefenseQuestion(pending, readLong(), readInt(), readInt(), readFloat(), readInt(),
                readBoolean(), optional { readUTF() }, card)
        }
        val rows = 0 until battlefield.rowCount
        require(elapsedMs >= 0 && lives in 1..5 && nextId > 0 && mowerRows.all { it in rows })
        require(plants.all { it.row in rows && it.col in 0..8 })
        require(zombies.all { it.row in rows && it.x.isFinite() })
    }

    private fun initialMowerRows(): Set<Int> = activeSpawnRows().toSet()

    fun campaignWarning(): String? {
        val level = campaignLevel ?: return null
        if (special?.mech != null) return null
        val warning = level.spawnEvents.withIndex().firstOrNull { (index, event) ->
            index !in triggeredCampaignEvents && elapsedMs in
                ((event.notBeforeSec - event.telegraphSec).coerceAtLeast(0) * 1_000L)..(event.notBeforeSec * 1_000L)
        }?.value ?: return null
        return "即将出现：${warning.zombie.title}"
    }

    private fun flagScheduleSec(): List<Int> = campaignLevel?.flagWaveTimesSec ?: when (currentDifficulty) {
        DefenseDifficulty.RELAXED -> listOf(112)
        DefenseDifficulty.HARD -> listOf(102, 136)
        DefenseDifficulty.NIGHTMARE -> listOf(98, 133)
    }

    fun flagWarning(): String? {
        if (garden != null) return garden?.warning(this)
        val next = flagScheduleSec().firstOrNull { it * 1_000L > elapsedMs } ?: return null
        return if (elapsedMs >= next * 1_000L - 8_000L) "一大波僵尸即将来袭！" else null
    }
    private fun createShot(
        plant: DefensePlantUnit, target: DefenseZombieUnit?, row: Int = target?.row ?: plant.row,
        damage: Int = plant.type.damage, direction: Float = 1f,
        vectorShot: Boolean = false, laneDirection: Float = 0f, offsetCells: Float = 0f, burstIndex: Int = 0
    ): DefenseShot {
        val kind = plant.type.kind
        val landingX = target?.x ?: 7.9f
        val butter = plant.type == DefensePlant.KERNEL && random.nextFloat() < .25f
        val lobbed = kind in setOf(PlantKind.LOB, PlantKind.LOB_SLOW, PlantKind.COB) &&
            (battlefield.roof || kotlin.math.abs(landingX - (plant.col + .5f)) > .6f)
        val homing = kind == PlantKind.CATTAIL
        val launchX = plant.col + when {
            homing -> .5f + offsetCells
            vectorShot -> .5f
            else -> .5f + .05f * direction
        }
        val splash = when (plant.type) {
            DefensePlant.MELON, DefensePlant.WINTERMELON -> .5f
            DefensePlant.COB -> 1f
            else -> 0f
        }
        return DefenseShot(
            row = row, x = launchX, damage = if (butter) damage * 2 else damage,
            slows = kind == PlantKind.SLOW_SHOT || plant.type == DefensePlant.WINTERMELON,
            splash = splash, pierces = kind == PlantKind.PIERCE,
            speed = if (homing) .008f else if (lobbed) .0025f else .004f,
            direction = direction, targetKind = kind,
            splashRows = if (plant.type == DefensePlant.MELON || plant.type == DefensePlant.WINTERMELON ||
                plant.type == DefensePlant.COB) 1 else 0,
            launchX = launchX, landingX = landingX,
            flightDurationMs = if (lobbed) (kotlin.math.abs(landingX - launchX) / .0025f).toLong().coerceAtLeast(350L) else 0L,
            sourceType = plant.type, sourceCol = plant.col, sourceRow = plant.row,
            burstIndex = burstIndex, delayMs = burstIndex * 130L,
            homing = homing, targetId = if (homing) checkNotNull(target).id else -1L,
            highSpike = kind == PlantKind.CACTUS && target?.airborne == true,
            lane = if (homing || vectorShot) plant.row.toFloat() else row.toFloat(),
            targetX = landingX, targetLane = (target?.row ?: 2).toFloat(),
            aimsAtMech = target == null, impactRow = if (target == null) 2 else row,
            vectorShot = vectorShot, laneDirection = laneDirection,
            stuns = butter, butter = butter,
            roofBlockAtX = if (battlefield.roof && !lobbed && !homing &&
                kind !in setOf(PlantKind.PIERCE, PlantKind.GLOOM) && plant.col < 4 && direction > 0f
            ) plant.col + 1f else null,
            arcHeightCells = when (plant.type) {
                DefensePlant.COB -> 1.25f
                DefensePlant.MELON, DefensePlant.WINTERMELON -> 1f
                else -> if (lobbed) .75f else 0f
            }
        )
    }

    private fun DefenseZombieUnit.isInTile(row: Int, col: Int) =
        this.row == row && x >= col && x < col + 1f

    fun isFogged(row: Int, col: Int): Boolean {
        val startColumn = fogStartColumn ?: return false
        if (fogClearedUntilMs > elapsedMs || col < startColumn) return false
        return plants.none { it.type == DefensePlant.PLANTERN &&
            kotlin.math.abs(it.row - row) <= 2 && kotlin.math.abs(it.col - col) <= 3 }
    }

    private fun blockWithUmbrella(targetRow: Int, targetCol: Int): Boolean {
        val umbrella = plants.firstOrNull {
            it.type == DefensePlant.UMBRELLA && kotlin.math.abs(it.row - targetRow) <= 1 &&
                kotlin.math.abs(it.col - targetCol) <= 1
        } ?: return false
        umbrella.attackMs = 480L
        return true
    }

    private fun resolveZombieShot(shot: DefenseZombieShot) {
        val target = plants.asSequence().filter { it.row == shot.targetRow && it.occupiesColumn(shot.targetCol) }
            .maxByOrNull { it.stackLayer }
        if (target == null) return
        if (blockWithUmbrella(shot.targetRow, shot.targetCol)) {
            explosions += DefenseExplosion(shot.targetRow, shot.targetCol + .5f, 500L, 500L, .8f,
                DefenseEffectKind.SHIELD)
        } else {
            target.health -= shot.damage
            target.attackMs = 220L
            if (target.health <= 0) plants.remove(target)
        }
    }

    fun start() {
        if (plants.isEmpty() && zombies.isEmpty()) {
            sun = campaignLevel?.startingSun ?: 200
            lives = 5
            finished = false
            won = false
            elapsedMs = 0L
            plantHitSoundEvents = 0L
            zombieBiteSoundEvents = 0L
            regularSunsSinceLarge = 0
            nextLargeSunChallengeUsesRange = true
            spawnMs = 0L; threatWave = -1; threatUsed = 0; spawnGroups = 0
            normalSpawnedGroups = 0; nextFlagWaveIndex = 0; nextFlagUnitAtMs = 0L
            pendingFlagWave.clear(); currentDifficulty = DefenseDifficulty.RELAXED
            bossSpawned = false
            mowerRows.clear(); mowerRows.addAll(initialMowerRows())
            mowerSpawnBlockedUntilMs.clear()
            if (battlefield.night && !battlefield.roof && special?.rule != DefenseRule.VASE) gravestones.addAll(battlefield.graveCells)
            special?.start(this)
            if (battlefield.roof) {
                val columns = when (campaignLevel?.id) {
                    41 -> 5
                    42 -> 4
                    else -> 3
                }
                for (row in activeSpawnRows()) for (col in 0 until columns) {
                    plants += DefensePlantUnit(DefensePlant.FLOWERPOT, row, col)
                }
            }
            garden?.start(this)
        }
    }

    fun reset() {
        clearSunChanges()
        plants.clear(); zombies.clear(); shots.clear(); zombieShots.clear(); graftPeas.clear(); stars.clear(); explosions.clear(); craters.clear(); gravestones.clear(); iceTrails.clear(); readyAt.clear()
        mowerRows.clear(); mowerRows.addAll(initialMowerRows()); mowerSpawnBlockedUntilMs.clear()
        selected = null; cobTargeting = null; shovelMode = false
        selected = null; shovelMode = false; question = null; sun = campaignLevel?.startingSun ?: 200; lives = 5
        answeredCorrectly = 0; answeredIncorrectly = 0; lastAutoPickupAward = 0
        collectedStars = 0; autoPickupCharges = 0
        elapsedMs = 0; finished = false; won = false
        plantHitSoundEvents = 0L; zombieBiteSoundEvents = 0L
        spawnMs = 0; threatWave = -1; threatUsed = 0; spawnGroups = 0
        normalSpawnedGroups = 0; nextFlagWaveIndex = 0; nextFlagUnitAtMs = 0L
        pendingFlagWave.clear(); currentDifficulty = DefenseDifficulty.RELAXED
        sunMs = 0; nextId = 1; imitaterTarget = null
        regularSunsSinceLarge = 0; nextLargeSunChallengeUsesRange = true
        fogClearedUntilMs = 0; bossSpawned = false
        triggeredCampaignEvents.clear()
        garden = gardenLevel?.let { GardenRun(it, random) }
        special = makeSupply()
        if (battlefield.night && !battlefield.roof && special?.rule != DefenseRule.VASE) gravestones.addAll(battlefield.graveCells)
    }

    internal fun grantSun(value: Int) { sun += value }
    internal fun gardenSun() {
        createStar(FallingStar(nextId++, random.nextInt(battlefield.rowCount), random.nextInt(9)))
    }

    internal fun ensureManualSun() {
        if (question != null || garden?.awaitingSunAnswer(this) != true || stars.any { it.availableForAnswer() }) return
        // The last available pickup may have been consumed just before the last enemy left.
        // This regular sun still needs a correct answer. It never consumes an auto pickup.
        // A large sun may not support a harder question at the maximum practice range.
        // Leave a regular one visible, away from fog and other pickups.
        val row = random.nextInt(battlefield.rowCount)
        val columns = fogStartColumn?.coerceIn(1, 9) ?: 9
        val first = random.nextInt(columns)
        val col = (0 until columns).map { (first + it) % columns }
            .firstOrNull { c -> stars.none { it.row == row && it.col == c } } ?: first
        stars += FallingStar(nextId++, row, col)
    }

    private fun FallingStar.availableForAnswer() = !coin && !largeSun && !isFogged(row, col)

    internal fun sunShortage(card: SupplyCard): String? {
        val available = gardenBalance ?: return null
        if (available >= card.price) return null
        val name = card.attacker?.title?.removeSuffix("僵尸") ?: card.plant.title
        return "${name}要 ${card.price}，还差 ${card.price - available} 阳光"
    }

    internal fun noteSunChange(row: Int, col: Int, amount: Int, reason: String) {
        val change = SunChange(row, col, amount, reason, sunEffectMs, checkNotNull(gardenBalance))
        lastSunChange = change
        activeChanges += change
        if (amount > 0 && row >= 0) starFlights += StarFlight(row, col, 1f, largeSun = true)
    }

    internal fun clearSunChanges() {
        starFlights.clear()
        activeChanges.clear()
        lastSunChange = null
        sunEffectMs = 0L
    }

    internal fun endGarden(success: Boolean) {
        finished = true
        won = success && lives > 0
        question = null
    }

    internal fun clearPuzzleBoard() {
        clearSunChanges()
        stars.clear()
        plants.clear()
        zombies.clear()
        shots.clear()
        explosions.clear()
        zombieShots.clear()
        graftPeas.clear()
        craters.clear()
        special = makeSupply()
    }

    fun step(deltaMs: Long, difficulty: DefenseDifficulty) {
        if (finished || (question != null && !difficulty.keepsRunningWhileAnswering)) return
        val run = garden
        if (run?.resting == true) return
        val dt = (if (run?.task == GardenTask.RUSH) deltaMs * 3 / 2 else deltaMs).coerceIn(0, 100)
        sunEffectMs += dt
        activeChanges.removeAll { sunEffectMs - it.at >= SUN_CHANGE_MS }
        starFlights.forEach { it.elapsedMs += dt }
        starFlights.removeAll { it.elapsedMs >= it.delayMs + STAR_FLIGHT_MS }
        if (run?.planning == true) return
        currentDifficulty = difficulty
        elapsedMs += dt
        if (imitaterTarget != null && selected != DefensePlant.IMITATER &&
            (readyAt[DefensePlant.IMITATER] ?: 0L) <= elapsedMs) imitaterTarget = null
        stars.forEach {
            it.ageMs += dt
            it.progress = (it.progress + dt / 2_000f).coerceAtMost(1f)
        }
        stars.removeAll { it.ageMs >= 20_000 }
        explosions.forEach { it.remainingMs -= dt }
        explosions.removeAll { it.remainingMs <= 0 && it.kind != DefenseEffectKind.MOWER }
        if (graftPeas.isNotEmpty()) graftPeas.removeAll { it.step(this, dt) }
        zombieShots.forEach { it.remainingMs -= dt }
        zombieShots.filter { it.remainingMs <= 0 }.toList().forEach(::resolveZombieShot)
        zombieShots.removeAll { it.remainingMs <= 0 }
        if (fogClearedUntilMs < elapsedMs) fogClearedUntilMs = 0L
        iceTrails.entries.removeAll { it.value <= elapsedMs }
        if (craters.isNotEmpty()) craters.entries.removeAll { it.value <= elapsedMs }
        val challenge = special
        challenge?.step(this, dt)
        if (run != null) run.beforeCombat(this)
        else if (challenge == null || challenge.usesWaves) stepWaves(dt, difficulty)
        stepCombat(dt)
        if (run != null) {
            run.puzzle?.replenish(this)
            run.afterCombat(this)
            if (finished) question = null
        } else if (challenge != null && !finished && challenge.won(this)) {
            finished = true
            won = lives > 0
        }
        if (finished && challenge != null) question = null
    }

    internal fun specialEnemy(type: ZombieKind, row: Int, x: Float): DefenseZombieUnit =
        DefenseZombieUnit(nextId++, type, row, x).also { zombies += it }

    internal fun nutImpact(target: DefenseZombieUnit, kind: NutKind) {
        explosions += when (kind) {
            NutKind.GIANT -> {
                damage(target, target.totalHealth)
                DefenseExplosion(target.row, target.x, 420L, 420L, .94f, DefenseEffectKind.NUT_IMPACT)
            }
            NutKind.EXPLOSIVE -> {
                plantHitSoundEvents++
                DefenseExplosion(target.row, target.x, 580L, 580L, 1.5f, DefenseEffectKind.NUT_BLAST)
            }
            NutKind.NORMAL -> {
                // A hit removes one cone or half a bucket. Never carry armor damage into the body.
                val amount = if (target.armor > 0) minOf(target.armor, ZombieKind.HEAVY.armor / 2)
                    else target.health
                damage(target, amount)
                DefenseExplosion(target.row, target.x, 420L, 420L, .72f, DefenseEffectKind.NUT_IMPACT)
            }
        }
    }

    private fun spawnIntervalMs(): Long =
        (currentDifficulty.baseSpawnMs + (campaignLevel?.normalSpawnDelayMs ?: 4_000L) -
            elapsedMs / 45_000L * 400L).coerceAtLeast(currentDifficulty.minSpawnMs)

    private fun stepWaves(dt: Long, difficulty: DefenseDifficulty) {
        spawnMs += dt
        if (special == null) sunMs += dt
        val skyStarInterval = campaignLevel?.skyStarIntervalMs ?: 9_000L
        if (sunMs >= skyStarInterval) {
            sunMs %= skyStarInterval
            activeSpawnRows().randomOrNull(random)?.let { row ->
                createStar(FallingStar(nextId++, row, random.nextInt(9)))
            }
        }
        val hasFinalBoss = campaignLevel == null &&
            battlefield == DefenseBattlefield.ROOFTOP
        if (hasFinalBoss && elapsedMs >= 130_000 && !bossSpawned) {
            activeSpawnRows().randomOrNull(random)?.let { row ->
                bossSpawned = true
                zombies += DefenseZombieUnit(nextId++, ZombieKind.BOSS, row, 9.1f)
            }
        }
        // Threat budgeting is independent from the per-level flag schedule.
        val wave = (elapsedMs / 45_000).toInt()
        if (wave != threatWave) {
            threatWave = wave
            threatUsed = 0
            zombies.forEach { it.spawnBudgetCost = 0 }
        }
        val flags = flagScheduleSec()
        if (nextFlagWaveIndex < flags.size &&
            elapsedMs >= flags[nextFlagWaveIndex] * 1_000L && elapsedMs < 150_000L) {
            val baseSize = campaignLevel?.flagWaveSize ?: when (difficulty) {
                DefenseDifficulty.RELAXED -> 4
                DefenseDifficulty.HARD -> 4
                DefenseDifficulty.NIGHTMARE -> 5
            }
            val size = (baseSize + if (difficulty == DefenseDifficulty.NIGHTMARE) 1 else 0)
                .coerceIn(2, 7)
            pendingFlagWave.clear()
            pendingFlagWave.add(ZombieKind.SIGNAL)
            val canBringDasher = size >= 3 &&
                (campaignLevel == null || ZombieKind.DASHER in campaignLevel.allowedZombies)
            if (canBringDasher) pendingFlagWave.add(ZombieKind.DASHER)
            repeat(size - pendingFlagWave.size) { pendingFlagWave.add(null) }
            nextFlagWaveIndex++
            nextFlagUnitAtMs = elapsedMs
            spawnGroups++ // The entire crowd counts as one wave.
            spawnMs = 0L
        }
        // Stagger the arrivals instead of filling several lanes at once.
        if (pendingFlagWave.isNotEmpty() && elapsedMs >= nextFlagUnitAtMs) {
            val forced = pendingFlagWave.first()
            val escortBudget = when {
                forced != null || campaignLevel == null || !battlefield.roof -> 30
                pendingFlagWave.size == 2 -> 4
                else -> 1
            }
            val used = spawnZombie(escortBudget, forced, duringFlag = true)
            if (used > 0) {
                zombies.last().spawnBudgetCost = 0
                pendingFlagWave.removeAt(0)
                nextFlagUnitAtMs = elapsedMs + 1_800L
            } else nextFlagUnitAtMs = elapsedMs + 500L
        }
        val spawnEvery = spawnIntervalMs()
        val pendingEvent = if (campaignLevel != null && (!battlefield.roof ||
                normalSpawnedGroups > 0 && pendingFlagWave.isEmpty()))
            campaignLevel.spawnEvents.withIndex().firstOrNull { (index, event) ->
                index !in triggeredCampaignEvents && elapsedMs >= event.notBeforeSec * 1_000L
            }
        else null
        val approachingFlag = flags.any {
            val startsAt = it * 1_000L
            elapsedMs in (startsAt - 9_000L) until startsAt
        }
        val canSpawnNormal = normalSpawnedGroups < (campaignLevel?.normalSpawnLimit ?: 6) &&
            pendingFlagWave.isEmpty() && !approachingFlag && spawnMs >= spawnEvery
        if (elapsedMs >= difficulty.firstSpawnMs &&
            (canSpawnNormal || pendingEvent != null) && elapsedMs < 150_000L) {
            val waveBudget = (difficulty.waveThreatBudget + wave +
                (campaignLevel?.budgetOffset ?: 0)).coerceAtLeast(1)
            val availableThreat = if (pendingEvent != null)
                maxOf(waveBudget - threatUsed,
                    pendingEvent.value.zombie.threatPoints() * pendingEvent.value.count)
            else waveBudget - threatUsed
            val groupSize = when {
                pendingEvent != null -> pendingEvent.value.count
                normalSpawnedGroups == 0 -> 1
                elapsedMs < 90_000L -> 2
                else -> 3
            }.coerceAtMost(campaignLevel?.maxNormalGroupSize ?: 3)
            val forced = when {
                pendingEvent != null -> List(pendingEvent.value.count) { pendingEvent.value.zombie }
                campaignLevel != null && battlefield.roof && normalSpawnedGroups == 0 -> listOf(ZombieKind.DRIFTER)
                else -> emptyList()
            }
            val spawnedThreat = spawnGroup(availableThreat, groupSize, forced)
            if (spawnedThreat > 0) {
                spawnMs = 0L
                spawnGroups++
                if (pendingEvent == null) normalSpawnedGroups++
                else triggeredCampaignEvents += pendingEvent.index
            } else {
                spawnMs = (spawnEvery - 1_000L).coerceAtLeast(0L)
            }
            threatUsed += spawnedThreat
        }
    }

    private fun stepCombat(dt: Long) {
        plants.toList().forEach { plant ->
            plant.elapsedMs += dt
            plant.attackMs = (plant.attackMs - dt).coerceAtLeast(0L)
            plant.hurtMs = (plant.hurtMs - dt).coerceAtLeast(0L)
            if (plant.transformingMs > 0) {
                plant.transformingMs = (plant.transformingMs - dt).coerceAtLeast(0L)
                if (plant.transformingMs == 0L) {
                    plant.type = plant.disguiseType ?: plant.type
                    plant.health = plant.type.health
                    plant.elapsedMs = 0L
                    plant.ageMs = 0L
                    plant.awake = battlefield.night || plant.type !in MUSHROOMS
                }
                return@forEach
            }
            if (!plant.awake || garden?.reverse == true && plant.type == DefensePlant.SUN) return@forEach
            plant.ageMs += dt
            when (plant.type.kind) {
                PlantKind.GENERATOR, PlantKind.TWIN_GENERATOR -> if (plant.elapsedMs >= plant.type.intervalMs) {
                    plant.elapsedMs %= plant.type.intervalMs
                    plant.attackMs = 350L
                    repeat(if (plant.type.kind == PlantKind.TWIN_GENERATOR) 2 else 1) {
                        val value = when {
                            plant.type == DefensePlant.MARIGOLD -> MARIGOLD_COIN_REWARD
                            !plant.mature -> SMALL_SUN_REWARD
                            else -> STAR_REWARD
                        }
                        createStar(FallingStar(nextId++, plant.row, plant.col, value = value,
                            coin = plant.type == DefensePlant.MARIGOLD))
                    }
                }
                PlantKind.GLOOM -> {
                    fun eligible(z: DefenseZombieUnit) = z.totalHealth > 0 && !z.friendly &&
                        plant.inNineCells(z) && z.behaviorCanBeHitBy(PlantKind.GLOOM)
                    if (plant.fumesLeft == 0 && plant.elapsedMs >= plant.type.intervalMs && zombies.any(::eligible)) {
                        plant.fumesLeft = 4
                        plant.nextFumeMs = 0L
                        plant.elapsedMs = 0L
                    } else if (plant.fumesLeft > 0) plant.nextFumeMs -= dt
                    while (plant.fumesLeft > 0 && plant.nextFumeMs <= 0L) {
                        plant.fumesLeft--
                        plant.nextFumeMs += FUME_STEP_MS
                        plant.attackMs = FUME_STEP_MS
                        for (z in zombies) if (eligible(z)) damage(z, plant.type.damage, PlantKind.GLOOM)
                    }
                }
                PlantKind.SHOT, PlantKind.SLOW_SHOT, PlantKind.DOUBLE_SHOT, PlantKind.PIERCE,
                PlantKind.TRIPLE_SHOT, PlantKind.SPLIT_SHOT, PlantKind.STAR_SHOT, PlantKind.CACTUS,
                PlantKind.CATTAIL, PlantKind.GATLING, PlantKind.LOB, PlantKind.LOB_SLOW -> {
                    plant.frightened = plant.type == DefensePlant.SCAREDY && zombies.any {
                        it.isEnemy && it.onSurface && plant.inNineCells(it)
                    }
                    if (plant.frightened) return@forEach
                    val targetZombie = if (plant.type.kind == PlantKind.CACTUS) {
                        plant.cactusTarget(zombies, dt)
                    } else if (plant.type.kind == PlantKind.CATTAIL) {
                        zombies.cattailTarget(plant.col + .5f, plant.row.toFloat())
                    } else if (plant.type.kind == PlantKind.SPLIT_SHOT) {
                        zombies.filter { it.row == plant.row && it.totalHealth > 0 &&
                            it.behaviorCanBeHitBy(PlantKind.SPLIT_SHOT) }
                            .minByOrNull { if (it.x >= plant.col + .5f) it.x - (plant.col + .5f) else plant.col + .5f - it.x }
                    } else zombies.firstOrNull { zombie ->
                        if (zombie.totalHealth <= 0) return@firstOrNull false
                        val laneTarget = when (plant.type.kind) {
                            PlantKind.TRIPLE_SHOT -> zombie.row in plant.row - 1..plant.row + 1
                            PlantKind.STAR_SHOT, PlantKind.CATTAIL -> true
                            else -> zombie.row == plant.row
                        }
                        val heldByWall = plant.type != DefensePlant.FUME && zombie.x <= plant.col &&
                            plants.any { barrier -> barrier.row == zombie.row && barrier.type.kind == PlantKind.WALL &&
                                zombie.x in (barrier.col - .2f)..(barrier.col + 1.05f) }
                        val directionTarget = plant.type.kind in setOf(PlantKind.SPLIT_SHOT, PlantKind.STAR_SHOT) ||
                            zombie.x > plant.col || heldByWall
                        val maxRange = when (plant.type) {
                            DefensePlant.PUFF, DefensePlant.SEASHROOM -> 3.5f
                            DefensePlant.FUME -> FUME_END_FROM_COLUMN
                            else -> Float.MAX_VALUE
                        }
                        laneTarget && directionTarget && zombie.x <= plant.col + maxRange &&
                            zombie.behaviorCanBeHitBy(plant.type.kind)
                    }
                    val interval = plant.type.intervalMs
                    if (targetZombie == null && special?.mech?.vulnerable == true &&
                        (plant.type.kind == PlantKind.LOB || plant.type.kind == PlantKind.LOB_SLOW) &&
                        plant.elapsedMs >= interval) {
                        plant.elapsedMs %= interval
                        plant.attackMs = 260L
                        plant.facingLeft = false
                        shots += createShot(plant, null)
                    } else if (targetZombie != null && interval > 0 && plant.elapsedMs >= interval) {
                        plant.elapsedMs %= interval
                        plant.attackMs = 260L
                        plant.facingLeft = plant.type.kind !in setOf(PlantKind.CATTAIL,
                            PlantKind.STAR_SHOT, PlantKind.SPLIT_SHOT) && targetZombie.x < plant.col
                        if (plant.facingLeft) {
                            shots += createShot(plant, targetZombie, direction = -1f)
                        } else when (plant.type.kind) {
                            PlantKind.TRIPLE_SHOT -> (plant.row - 1..plant.row + 1).filter { it in 0 until battlefield.rowCount }
                                .forEach { lane -> shots += createShot(plant, targetZombie, row = lane) }
                            PlantKind.STAR_SHOT -> listOf(-1f to 0f, 1f to -.5f, 1f to .5f, 0f to -1f, 0f to 1f)
                                .forEach { (xDir, laneDir) -> shots += createShot(plant, targetZombie,
                                    vectorShot = true, direction = xDir, laneDirection = laneDir) }
                            PlantKind.CATTAIL -> repeat(2) { shots += createShot(plant, targetZombie,
                                offsetCells = (it.toFloat() - .5f) * .12f, burstIndex = it) }
                            PlantKind.SPLIT_SHOT -> {
                                zombies.filter { it.row == plant.row && it.x >= plant.col + .5f &&
                                    it.behaviorCanBeHitBy(PlantKind.SPLIT_SHOT) }
                                    .minByOrNull { it.x }?.let { shots += createShot(plant, it) }
                                zombies.filter { it.row == plant.row && it.x < plant.col + .5f &&
                                    it.behaviorCanBeHitBy(PlantKind.SPLIT_SHOT) }
                                    .maxByOrNull { it.x }?.let { back -> repeat(2) {
                                        shots += createShot(plant, back, direction = -1f, burstIndex = it)
                                    } }
                            }
                            else -> {
                                val shotCount = when (plant.type.kind) {
                                    PlantKind.DOUBLE_SHOT -> 2
                                    PlantKind.GATLING -> 4
                                    else -> 1
                                }
                                repeat(shotCount) { shotIndex ->
                                    shots += createShot(plant, targetZombie,
                                        damage = plant.type.damage / shotCount,
                                        burstIndex = shotIndex)
                                }
                            }
                        }
                    }
                }
                PlantKind.COB -> Unit
                PlantKind.BLAST -> {
                    if (plant.type == DefensePlant.CHERRY && plant.elapsedMs >= CHERRY_FUSE_MS) {
                        val firstBlastCol = maxOf(0, plant.col - 1).toFloat()
                        val afterLastBlastCol = (plant.col + 2).toFloat()
                        explosions += DefenseExplosion(plant.row, plant.col + .5f,
                            remainingMs = 700L, durationMs = 700L, radiusCells = 1.5f)
                        zombies.filter { it.row in (plant.row - 1)..(plant.row + 1) &&
                            it.x >= firstBlastCol && it.x < afterLastBlastCol }
                            .forEach { damage(it, plant.type.damage) }
                        plants.remove(plant)
                    } else if (plant.type == DefensePlant.DOOM && plant.elapsedMs >= CHERRY_FUSE_MS) {
                        val centerX = plant.col + .5f
                        val targets = zombies.filter {
                            val dx = it.x - centerX
                            val dy = (it.row - plant.row).toFloat()
                            dx * dx + dy * dy <= DOOM_RADIUS * DOOM_RADIUS
                        }
                        explosions += DefenseExplosion(plant.row, centerX, radiusCells = DOOM_RADIUS)
                        targets.forEach { damage(it, plant.type.damage) }
                        craters[plant.row to plant.col] = elapsedMs + DOOM_CRATER_MS
                        plants.removeAll { it.row == plant.row && it.col == plant.col }
                    }
                }
                PlantKind.MINE -> {
                    if (plant.elapsedMs >= MINE_ARMING_MS) plant.armed = true
                    // Enemy collision begins slightly before its center enters the tile.
                    // Use the same collision footprint as chewing so an armed mine
                    // detonates before the zombie can stop and eat it.
                    val targets = if (plant.armed) zombies.filter { zombie ->
                        zombie.row == plant.row && zombie.isEnemy && (zombie.onSurface || zombie.underground) &&
                            !zombie.canJump && zombie.jumpingMs == 0L &&
                            zombie.x in (plant.col - .2f)..(plant.col + 1.05f)
                    } else emptyList()
                    if (targets.isNotEmpty()) {
                        plant.attackMs = 350L
                        explosions += DefenseExplosion(plant.row, plant.col + .5f,
                            radiusCells = .55f, kind = DefenseEffectKind.BLAST)
                        targets.forEach { damage(it, plant.type.damage, PlantKind.MINE) }
                        plants.remove(plant)
                    }
                }
                PlantKind.KELP -> zombies.firstOrNull {
                    it.isInTile(plant.row, plant.col) && it.behaviorCanBeHitBy(PlantKind.KELP)
                }
                    ?.let {
                        plantHitSoundEvents++
                        it.swallowedMs = 450L; it.swallowedByCol = plant.col
                        plant.attackMs = 450L
                        explosions += DefenseExplosion(plant.row, plant.col + .5f, 450L, 450L, .65f,
                            DefenseEffectKind.KELP)
                        plants.remove(plant)
                    }
                PlantKind.FREEZE -> if (plant.elapsedMs >= 300) {
                    zombies.filter { it.isEnemy }.forEach {
                        if (!it.airborne) it.stunnedMs = 4_000
                        it.slowedMs = 5_000
                    }
                    explosions += DefenseExplosion(2, 4.5f, 700L, 700L, 5f, DefenseEffectKind.FREEZE, 2, 4.5f)
                    plants.remove(plant)
                }
                PlantKind.ROW_BLAST -> if (plant.elapsedMs >= CHERRY_FUSE_MS) {
                    zombies.filter { it.row == plant.row }.forEach { damage(it, plant.type.damage) }
                    iceTrails.keys.removeAll { it.first == plant.row }
                    explosions += DefenseExplosion(plant.row, 0f, 700L, 700L, .55f, DefenseEffectKind.FLAME_ROW, plant.row, 9f)
                    plants.remove(plant)
                }
                PlantKind.SPIKE -> if (plant.elapsedMs >= 1_000) {
                    plant.elapsedMs %= 1_000
                    zombies.filter { it.isInTile(plant.row, plant.col) && it.isEnemy && it.onSurface &&
                        it.jumpingMs == 0L }
                        .forEach { damage(it, plant.type.damage, PlantKind.SPIKE); plant.attackMs = 180L }
                }
                PlantKind.EAT -> {
                    if (plant.type == DefensePlant.SQUASH) {
                        if (!plant.activated) zombies.firstOrNull { it.row == plant.row &&
                            it.behaviorCanBeHitBy(PlantKind.EAT) && it.x in plant.col.toFloat()..(plant.col + 2f) }
                            ?.let { target ->
                                plant.activated = true
                                plant.targetZombieId = target.id
                                plant.attackMs = 420L
                                plant.elapsedMs = 0L
                                explosions += DefenseExplosion(target.row, target.x, 420L, 420L, .75f,
                                    DefenseEffectKind.SQUASH)
                            }
                        else if (plant.activated && plant.attackMs == 0L) {
                            zombies.firstOrNull { it.id == plant.targetZombieId && it.totalHealth > 0 }
                                ?.let { target -> zombies.filter { victim -> victim.behaviorCanBeHitBy(PlantKind.EAT) &&
                                    victim.isInTile(target.row, target.x.toInt()) }
                                    .forEach { damage(it, plant.type.damage) } }
                            plants.remove(plant)
                        }
                    } else if (plant.elapsedMs >= plant.type.intervalMs) {
                        zombies.firstOrNull { it.row == plant.row && it.isEnemy && it.onSurface &&
                            it.x >= plant.col + 1f && it.x < plant.col + 2f }
                            ?.let {
                                plantHitSoundEvents++
                                if (it.type == ZombieKind.GIANT || it.type == ZombieKind.BOSS) {
                                    damage(it, 40, PlantKind.EAT)
                                    plant.elapsedMs = plant.type.intervalMs - CHOMPER_BITE_MS
                                } else {
                                    it.swallowedMs = CHOMPER_BITE_MS
                                    it.swallowedByCol = plant.col
                                    plant.elapsedMs = 0
                                }
                                plant.attackMs = CHOMPER_BITE_MS
                            }
                    }
                }
                PlantKind.MAGNET -> if (plant.type != DefensePlant.GOLDMAGNET) {
                    plant.magnetCooldownMs = (plant.magnetCooldownMs - dt).coerceAtLeast(0L)
                    if (plant.magnetCooldownMs > 0L) return@forEach
                    val metalTarget = zombies.asSequence()
                        .filter { it.isEnemy && it.hasMetalGear() && plant.inMagnetRange(it.row, it.x) }
                        .minByOrNull { val dx = it.x - (plant.col + .5f)
                            dx * dx + (it.row - plant.row) * (it.row - plant.row) }
                    if (metalTarget != null) {
                        metalTarget.let { target ->
                            plant.attackMs = 650L
                            explosions += DefenseExplosion(plant.row, plant.col + .5f, 650L, 650L, .35f,
                                DefenseEffectKind.MAGNET, target.row, target.x)
                            target.equipmentRemoved = true
                            target.gearLostMs = 650L
                            plant.magnetCooldownMs = MAGNET_RECHARGE_MS
                            if (target.underground) target.surface(turnRight = false)
                            else target.armor = 0
                            if (target.type.behavior == ZombieBehavior.POGO) target.jumped = true
                        }
                    } else plants.asSequence().filter { it.laddered && plant.inMagnetRange(it.row, it.col + .5f) }
                        .minByOrNull { kotlin.math.abs(it.col - plant.col) + kotlin.math.abs(it.row - plant.row) }
                        ?.let { target ->
                            target.laddered = false
                            plant.magnetCooldownMs = MAGNET_RECHARGE_MS
                            plant.attackMs = 650L
                            explosions += DefenseExplosion(plant.row, plant.col + .5f, 650L, 650L, .35f,
                                DefenseEffectKind.MAGNET, target.row, target.col + .5f)
                        }
                }
                PlantKind.SUPPORT -> when (plant.type) {
                    DefensePlant.BLOVER -> {
                        val cleared = zombies.filter { it.airborne && it.isEnemy }
                        cleared.forEach { damage(it, it.totalHealth) }
                        if (cleared.isNotEmpty()) spawnMs =
                            (spawnIntervalMs() - (campaignLevel?.postKillSpawnDelayMs ?: 2_000L)).coerceAtLeast(0L)
                        fogClearedUntilMs = elapsedMs + 24_000L
                        plant.attackMs = 650L
                        explosions += DefenseExplosion(2, 4.5f, 650L, 650L, 5f, DefenseEffectKind.WIND, 0, 4.5f)
                        plants.remove(plant)
                    }
                    DefensePlant.GRAVE -> if (plant.elapsedMs >= 1_250L) {
                        gravestones.remove(plant.row to plant.col)
                        plant.attackMs = 250L
                        plants.remove(plant)
                    }
                    else -> Unit
                }
                else -> Unit
            }
        }
        shots.forEach { shot ->
            if (shot.delayMs > 0) {
                shot.delayMs = (shot.delayMs - dt).coerceAtLeast(0)
                return@forEach
            }
            val previousX = shot.x
            val previousLane = shot.lane
            var roofImpact = false
            var homingTarget: DefenseZombieUnit? = null
            if (shot.homing) {
                homingTarget = zombies.firstOrNull { it.id == shot.targetId && it.behaviorCanBeHitBy(PlantKind.CATTAIL) }
                    ?: zombies.cattailTarget(shot.x, shot.lane)
                if (homingTarget == null) shot.spent = true else {
                    shot.targetId = homingTarget.id
                    shot.targetX = homingTarget.x
                    shot.targetLane = homingTarget.row + if (homingTarget.airborne) BALLOON_LANE_Y - .5f else 0f
                    val dx = shot.targetX - shot.x
                    val dy = shot.targetLane - shot.lane
                    val distance = kotlin.math.sqrt(dx * dx + dy * dy)
                    val travel = dt * shot.speed
                    if (distance <= travel) {
                        shot.x = shot.targetX
                        shot.lane = shot.targetLane
                    } else if (distance > 0f) {
                        shot.x += dx / distance * travel
                        shot.lane += dy / distance * travel
                    }
                }
            } else if (shot.flightDurationMs > 0) {
                shot.flightElapsedMs = (shot.flightElapsedMs + dt).coerceAtMost(shot.flightDurationMs)
                val progress = shot.flightElapsedMs.toFloat() / shot.flightDurationMs
                shot.x = shot.launchX + (shot.landingX - shot.launchX) * progress
                shot.lane = shot.row.toFloat() + (shot.impactRow - shot.row) * progress
                shot.arcOffsetCells = 4f * shot.arcHeightCells * progress * (1f - progress)
            } else if (shot.vectorShot) {
                val length = kotlin.math.sqrt(shot.direction * shot.direction + shot.laneDirection * shot.laneDirection)
                shot.x += dt * shot.speed * shot.direction / length
                shot.lane += dt * shot.speed * shot.laneDirection / length
            } else shot.x += dt * shot.speed * shot.direction
            shot.roofBlockAtX?.let { blockAt ->
                if (previousX < blockAt && shot.x >= blockAt) {
                    shot.x = blockAt
                    roofImpact = true
                }
            }
            if (!shot.burning && shot.sourceType in setOf(DefensePlant.PEA, DefensePlant.SNOW,
                    DefensePlant.DOUBLE, DefensePlant.THREEPEATER, DefensePlant.SPLITPEA, DefensePlant.GATLING)) {
                // Each step travels less than a tile. Count the exit edge only once.
                val crossed = plants.any {
                    val x = it.col + .5f
                    it.type.kind == PlantKind.TORCH && it.row == shot.row &&
                        (x - previousX) * shot.direction > 0f && (shot.x - x) * shot.direction >= 0f
                }
                if (crossed) {
                    if (shot.slows) shot.slows = false
                    else {
                        shot.burning = true
                        shot.damage *= 2
                        shot.splash = .7f
                    }
                }
            }
            if (shot.aimsAtMech) {
                if (shot.flightElapsedMs >= shot.flightDurationMs) {
                    if (special?.mech?.hit(shot.damage) == true) plantHitSoundEvents++
                    shot.spent = true
                }
                return@forEach
            }
            if (shot.impactAtEnd && shot.flightDurationMs > 0 && shot.flightElapsedMs >= shot.flightDurationMs) {
                explosions += DefenseExplosion(shot.impactRow, shot.impactX, radiusCells = 1.5f)
                zombies.filter { it.row in shot.impactRow - 1..shot.impactRow + 1 &&
                    kotlin.math.abs(it.x - shot.impactX) <= 1f }
                    .forEach { damage(it, DefensePlant.COB.damage) }
                shot.spent = true
            }
            if (!shot.spent && !shot.impactAtEnd && shot.pierces) {
                // A single step can cross several stacked enemies. Keep the range anchored
                // to the source column even if the plant has gone or the shot was reloaded.
                val limit = if (shot.sourceType == DefensePlant.FUME)
                    shot.sourceCol + FUME_END_FROM_COLUMN else Float.POSITIVE_INFINITY
                val from = minOf(previousX, shot.x) - .35f
                val to = minOf(limit, maxOf(previousX, shot.x) + .35f)
                for (enemy in zombies) {
                    if (enemy.row == shot.row && enemy.x in from..to && enemy.id !in shot.hitIds &&
                        enemy.behaviorCanBeHitBy(shot.targetKind)) applyShotHit(shot, enemy)
                }
                if (shot.x >= limit || roofImpact) shot.spent = true
                return@forEach
            }
            val hit = if (shot.spent || shot.impactAtEnd) null else if (shot.homing) homingTarget?.takeIf {
                kotlin.math.sqrt((it.x - shot.x) * (it.x - shot.x) +
                    (shot.targetLane - shot.lane) * (shot.targetLane - shot.lane)) <= .35f
            } else if (shot.vectorShot) zombies.firstOrNull { zombie ->
                if (zombie.totalHealth <= 0 || zombie.id in shot.hitIds ||
                    !zombie.behaviorCanBeHitBy(shot.targetKind)) return@firstOrNull false
                val dx = shot.x - previousX
                val dy = shot.lane - previousLane
                val lengthSquared = dx * dx + dy * dy
                val t = if (lengthSquared == 0f) 0f else (((zombie.x - previousX) * dx +
                    (zombie.row - previousLane) * dy) / lengthSquared).coerceIn(0f, 1f)
                val hitX = previousX + t * dx
                val hitLane = previousLane + t * dy
                val distanceX = zombie.x - hitX
                val distanceLane = zombie.row - hitLane
                distanceX * distanceX + distanceLane * distanceLane <= .35f * .35f
            } else zombies.firstOrNull { it.row == shot.row &&
                it.totalHealth > 0 && it.id !in shot.hitIds &&
                it.x in (minOf(previousX, shot.x) - .35f)..(maxOf(previousX, shot.x) + .35f) &&
                it.behaviorCanBeHitBy(shot.targetKind) &&
                (shot.targetKind != PlantKind.CACTUS || it.airborne == shot.highSpike) }
            if (hit != null) applyShotHit(shot, hit)
            if (roofImpact) {
                explosions += DefenseExplosion(shot.row, shot.x, 220L, 220L, .22f,
                    DefenseEffectKind.ROOF_IMPACT)
                shot.spent = true
            }
            if (shot.flightDurationMs > 0 && shot.flightElapsedMs >= shot.flightDurationMs && !shot.pierces) shot.spent = true
        }
        shots.removeAll { it.spent || it.x > 10f || it.x < -.5f ||
            (it.vectorShot && it.lane !in -.5f..(battlefield.rowCount - .5f)) }
        for (zombie in zombies.toList()) stepZombie(zombie, dt)
        resolveMowerCollisions()
        explosions.removeAll { it.remainingMs <= 0 }
        val killed = zombies.filter { it.totalHealth <= 0 && it.mowerCrushedMs <= 0 }
        if (killed.isNotEmpty()) {
            killed.forEach(::releaseSpawnBudget)
            zombies.removeAll { it.totalHealth <= 0 && it.mowerCrushedMs <= 0 }
            // Never rush the next wave just because the player cleared one enemy.
        }
        if (garden == null && special == null && elapsedMs >= 150_000 && zombies.isEmpty()) { finished = true; won = lives > 0 }
    }

    private fun applyShotHit(shot: DefenseShot, hit: DefenseZombieUnit) {
        shot.hitIds += hit.id
        damage(hit, shot.damage, shot.targetKind)
        if (shot.burning) hit.slowedMs = 0L
        if (shot.slows) hit.slowedMs = 3_000
        if (shot.stuns) hit.stunnedMs = 5_000
        if (shot.splash > 0) zombies.filter { kotlin.math.abs(it.row - hit.row) <= shot.splashRows &&
            kotlin.math.abs(it.x - hit.x) <= shot.splash }
            .filter { it.id != hit.id && it.behaviorCanBeHitBy(shot.targetKind) }.forEach {
                damage(it, shot.damage / 2, shot.targetKind)
                if (shot.burning) it.slowedMs = 0L
                if (shot.slows) it.slowedMs = 3_000
            }
        if (!shot.pierces) shot.spent = true
    }

    private fun callDancers(leader: DefenseZombieUnit) {
        for (slot in 0..3) {
            val row = leader.row + when (slot) { 0 -> -1; 1 -> 1; else -> 0 }
            val x = leader.x + when (slot) { 2 -> -1f; 3 -> 1f; else -> 0f }
            if (row !in activeSpawnRows() || row in battlefield.waterRows || x < .5f || x > 9.5f) continue
            if (zombies.any { it.dancerId == leader.id && it.danceSlot == slot && it.isEnemy }) continue
            zombies += DefenseZombieUnit(nextId++, ZombieKind.BACKUP, row, x,
                dancerId = leader.id, danceSlot = slot)
            leader.actionMs = 900L
        }
    }

    private fun throwImp(giant: DefenseZombieUnit, dt: Long): Boolean {
        if (giant.summoned || giant.x < 5f || giant.totalHealth > giant.spawnHealth / 2) return false
        if (giant.throwMs == 0L) giant.throwMs = GIANT_WINDUP_MS
        else {
            giant.throwMs = (giant.throwMs - dt).coerceAtLeast(0L)
            if (giant.throwMs == 0L) {
                giant.summoned = true
                giant.actionMs = 560L
                val landing = (giant.x - 5f).coerceIn(1.5f, 3.5f) + if (battlefield.roof) 1f else 0f
                zombies += DefenseZombieUnit(nextId++, ZombieKind.IMP, giant.row, landing,
                    jumpingMs = IMP_FLIGHT_MS, jumped = true).apply {
                    jumpStartX = giant.x + GIANT_RELEASE_OFFSET
                }
            }
        }
        return true
    }

    private fun stepZombie(zombie: DefenseZombieUnit, dt: Long) {
        if (zombie.mowerCrushedMs > 0) {
            zombie.mowerCrushedMs = (zombie.mowerCrushedMs - dt).coerceAtLeast(0L)
            return
        }
        if (zombie.totalHealth <= 0) return
        if (zombie.swallowedMs > 0) {
            zombie.swallowedMs = (zombie.swallowedMs - dt).coerceAtLeast(0L)
            if (zombie.swallowedMs == 0L) { zombie.health = 0; zombie.armor = 0; garden?.defeated() }
            return
        }
        // All hits for this frame have resolved. A destroyed or swallowed team never dismounts.
        if (zombie.type == ZombieKind.BOBSLED && (zombie.armor <= 0 || !onIce(zombie))) {
            dismount(zombie)
            return
        }
        zombie.actionMs = (zombie.actionMs - dt).coerceAtLeast(0L)
        // A leap reserves its landing tile at takeoff. Never walk or bite there mid-arc.
        val wasJumping = zombie.jumpingMs > 0L
        zombie.jumpingMs = (zombie.jumpingMs - dt).coerceAtLeast(0L)
        if (zombie.fallingMs > 0L) {
            zombie.fallingMs = (zombie.fallingMs - dt).coerceAtLeast(0L)
            if (zombie.fallingMs == 0L && zombie.row in battlefield.waterRows) {
                damage(zombie, zombie.totalHealth)
                explosions += DefenseExplosion(zombie.row, zombie.x, 420L, 420L, .6f, DefenseEffectKind.KELP)
            }
            return
        }
        zombie.gearLostMs = (zombie.gearLostMs - dt).coerceAtLeast(0L)
        val frozen = zombie.stunnedMs > 0
        zombie.stunnedMs = (zombie.stunnedMs - dt).coerceAtLeast(0L)
        zombie.slowedMs = (zombie.slowedMs - dt).coerceAtLeast(0L)
        if (frozen || wasJumping) return
        zombie.animationMs += if (zombie.slowedMs > 0) dt / 2 else dt
        zombie.biting = false
        zombie.specialMs += if (zombie.type == ZombieKind.CATAPULT && zombie.slowedMs > 0) dt / 2 else dt
        if (zombie.type == ZombieKind.DIGGER && zombie.advanceTunnel(dt, garden?.reverse == true)) return
        if (zombie.friendly) {
            val target = zombies.firstOrNull { it.isEnemy && it.onSurface && it.row == zombie.row &&
                it.x in zombie.x..(zombie.x + .6f) }
            if (target != null) {
                zombie.biting = true
                zombie.biteElapsedMs += dt
                if (zombie.biteElapsedMs >= 200L) {
                    zombie.biteElapsedMs %= 200L
                    damage(target, 20)
                }
            } else zombie.x += zombie.baseMoveSpeed * dt / 1_000f
            if (zombie.x > 10f) { zombie.health = 0; zombie.armor = 0 }
            return
        }

        when (zombie.type.behavior) {
            ZombieBehavior.SUMMON -> if (zombie.specialMs >= 8_000L) {
                zombie.specialMs %= 8_000L
                callDancers(zombie)
            }
            ZombieBehavior.GIANT -> if (throwImp(zombie, dt)) return
            ZombieBehavior.BOSS -> {
                if (!zombie.summoned && zombie.health <= zombie.type.health / 2) {
                    zombie.summoned = true
                    zombie.actionMs = 1_000L
                    repeat(2) { offset -> zombies += DefenseZombieUnit(nextId++, ZombieKind.IMP,
                        (zombie.row + offset).coerceIn(0, battlefield.rowCount - 1), zombie.x + .7f + offset * .2f,
                        jumpingMs = 800L, jumped = true) }
                }
                if (zombie.specialMs >= 2_600L) {
                    zombie.specialMs = 0L
                    plants.filter { it.type != DefensePlant.FLOWERPOT }.randomOrNull(random)?.let { target ->
                        zombie.targetRow = target.row
                        zombie.targetCol = target.col
                        zombie.actionMs = 550L
                        zombieShots += DefenseZombieShot(zombie.row, zombie.x.toInt().coerceIn(0, 8),
                            target.row, target.col, damage = 240, launchX = zombie.x, source = zombie.type)
                    }
                }
            }
            ZombieBehavior.CATAPULT -> if (zombie.ballsLeft > 0 &&
                (zombie.specialMs >= CATAPULT_FIRST_MS || zombie.ballsLeft < CATAPULT_AMMO)) {
                val target = plants.asSequence().filter { it.row == zombie.row && it.col < zombie.x }
                    .minByOrNull { it.col }
                val touching = plants.any { it.row == zombie.row && zombie.x in (it.col - .2f)..(it.col + 1.05f) }
                if (target != null && !touching) {
                    if (zombie.specialMs >= zombie.nextThrowMs) {
                        zombie.ballsLeft--
                        zombie.specialMs = 0L
                        zombie.actionMs = 500L
                        zombie.targetRow = target.row
                        zombie.targetCol = target.col
                        zombieShots += DefenseZombieShot(zombie.row, zombie.x.toInt().coerceIn(0, 8),
                            target.row, target.col, damage = 50, launchX = zombie.x, source = zombie.type)
                    }
                    return
                }
            }
            ZombieBehavior.YETI -> if (zombie.specialMs >= 10_000L) zombie.retreating = true
            else -> Unit
        }

        if (zombie.type == ZombieKind.DANCER && zombie.specialMs % 8_000L >= 7_000L)
            zombie.actionMs = maxOf(zombie.actionMs, 180L)
        if (zombie.type == ZombieKind.JACK && !zombie.equipmentRemoved && openBox(zombie, dt)) return
        if (zombie.type.behavior == ZombieBehavior.RAGE && zombie.armor <= 0) zombie.angry = true

        if (zombie.type.behavior == ZombieBehavior.BUNGEE) {
            if (zombie.retreating) {
                zombie.x += zombie.type.speed * dt / 1_000f
                if (zombie.x > 9.8f) zombie.health = 0
                return
            }
            if (zombie.attackTriggered) {
                if (zombie.actionMs == 0L) zombie.retreating = true
                return
            }
            if (zombie.targetCol < 0 && zombie.x < 7.5f) {
                val candidate = plants.filter { it.stackLayer > 0 }
                    .minWithOrNull(compareBy<DefensePlantUnit> { kotlin.math.abs(it.col + .5f - zombie.x) }
                        .thenBy { kotlin.math.abs(it.row - zombie.row) })
                if (candidate == null) { zombie.retreating = true; return }
                zombie.targetRow = candidate.row
                zombie.targetCol = candidate.col
            }
            val target = plants.asSequence().filter {
                it.row == zombie.targetRow && it.col == zombie.targetCol && it.stackLayer > 0
            }.maxWithOrNull(FRONT_PLANT_ORDER)
            if (target != null) {
                if (blockWithUmbrella(target.row, target.col)) {
                    explosions += DefenseExplosion(target.row, target.col + .5f, 500L, 500L, .9f,
                        DefenseEffectKind.SHIELD)
                    zombie.retreating = true
                    return
                }
                zombie.x -= zombie.type.speed * dt / 1_000f
                if (zombie.x <= target.col + .65f) {
                    zombie.attackTriggered = true
                    zombie.actionMs = 1_000L
                    zombie.capturedPlantType = target.type
                    plants.remove(target)
                }
                return
            }
            zombie.targetCol = -1
        }

        if (zombie.type.behavior == ZombieBehavior.BUNGEE && zombie.attackTriggered && zombie.actionMs > 0) return
        if (zombie.retreating) {
            zombie.x += zombie.type.speed * dt / 1_000f
            if (zombie.x > 9.8f) zombie.health = 0
            return
        }

        val flying = zombie.airborne ||
            zombie.type.behavior == ZombieBehavior.BUNGEE
        val frontPlant = if (flying) null else plants.asSequence()
            .filter { it.row == zombie.row &&
                it.type != DefensePlant.TANGLE &&
                (it.type.kind != PlantKind.SPIKE || zombie.vehicle ||
                    zombie.type.behavior == ZombieBehavior.GIANT || zombie.type.behavior == ZombieBehavior.BOSS) &&
                zombie.x in (it.col - .2f)..(it.col + if (it.type == DefensePlant.COB) 2.05f else 1.05f) }
            .maxWithOrNull(if (zombie.returning) REAR_PLANT_ORDER else FRONT_PLANT_ORDER)

        zombie.graft?.advance(zombie, this, dt, biting = frontPlant != null)
        if (zombie.totalHealth <= 0) return
        if (zombie.type.behavior == ZombieBehavior.DIVE && frontPlant != null) zombie.diveUnderwater = false
        if (zombie.type.behavior == ZombieBehavior.LADDER && frontPlant != null &&
            (frontPlant.type.kind == PlantKind.WALL || frontPlant.type == DefensePlant.PUMPKIN) &&
            !zombie.equipmentRemoved && !frontPlant.laddered) {
            frontPlant.laddered = true
            zombie.equipmentRemoved = true
            zombie.armor = 0
            zombie.actionMs = 700L
            zombie.x = frontPlant.col - .6f
            return
        }
        if (frontPlant?.laddered == true) {
            zombie.x = frontPlant.col - .6f
            return
        }
        if (zombie.type.behavior == ZombieBehavior.DIVE && frontPlant == null &&
            zombie.x > 0f && zombie.specialMs % 1_000L < dt) zombie.diveUnderwater = true

        val canJump = zombie.canJump
        val blockedJump = canJump && frontPlant != null && plants.any {
            it.row == zombie.row && it.col == frontPlant.col && it.type == DefensePlant.TALLNUT
        }
        if (blockedJump) {
            zombie.jumped = true
            zombie.equipmentRemoved = true
        }
        val waitingToJump = canJump && frontPlant != null && !blockedJump
        if (frontPlant != null && !waitingToJump) {
            zombie.biting = true
            // Split coarse damage into five smaller chew ticks while keeping roughly the same DPS.
            val biteIntervalMs = (zombie.type.biteMs / 5L).coerceAtLeast(1L)
            zombie.biteElapsedMs += dt
            if (zombie.biteElapsedMs >= biteIntervalMs) {
                zombie.biteElapsedMs %= biteIntervalMs
                zombie.actionMs = 260L
                if (frontPlant.type == DefensePlant.HYPNO && frontPlant.awake && !zombie.vehicle &&
                    zombie.type.behavior != ZombieBehavior.GIANT && zombie.type.behavior != ZombieBehavior.BOSS) {
                    zombie.friendly = true
                    zombie.biting = false
                    explosions += DefenseExplosion(frontPlant.row, frontPlant.col + .5f, 500L, 500L, .8f,
                        DefenseEffectKind.CHARM)
                    plants.remove(frontPlant)
                    return
                }
                if (zombie.vehicle && frontPlant.type == DefensePlant.SPIKEWEED) {
                    frontPlant.health = 0
                    zombie.health = 0
                    garden?.defeated()
                } else if (zombie.vehicle && frontPlant.type == DefensePlant.SPIKEROCK) {
                    zombie.health = 0
                    garden?.defeated()
                } else {
                    if (!zombie.vehicle) zombieBiteSoundEvents++
                    frontPlant.health -= when {
                        zombie.vehicle || zombie.type.behavior == ZombieBehavior.GIANT ||
                            zombie.type.behavior == ZombieBehavior.BOSS -> frontPlant.health
                        else -> 20
                    }
                }
                if (frontPlant.health <= 0 && plants.remove(frontPlant) && garden?.reverse == true)
                    garden?.puzzle?.eaten(this, frontPlant)
                if (frontPlant.type.kind == PlantKind.GARLIC) {
                    val water = zombie.row in battlefield.waterRows
                    val rows = listOf(zombie.row - 1, zombie.row + 1).filter {
                        it in 0 until battlefield.rowCount && (it in battlefield.waterRows) == water &&
                            (campaignLevel == null || it in campaignLevel.activeRows) && zombieCanUseLane(zombie.type, it)
                    }
                    if (rows.isNotEmpty()) {
                        val oldRow = zombie.row
                        zombie.row = rows.random(random)
                        explosions += DefenseExplosion(oldRow, frontPlant.col + .5f, 350L, 350L,
                            .45f, DefenseEffectKind.TRANSFORM, zombie.row, frontPlant.col + .5f)
                    }
                }
            }
        } else if (waitingToJump) {
            zombie.jumpStartX = zombie.x
            zombie.x = frontPlant.col - .6f
            zombie.jumpingMs = when (zombie.type) {
                ZombieKind.VAULT -> POLE_JUMP_MS
                ZombieKind.POGO -> 700L
                else -> 560L
            }
            zombie.jumpDurationMs = zombie.jumpingMs
            zombie.actionMs = zombie.jumpingMs
            if (zombie.type.behavior != ZombieBehavior.POGO) zombie.jumped = true
            if (zombie.type == ZombieKind.DOLPHIN) zombie.equipmentRemoved = true
        } else {
            val slow = if (zombie.slowedMs > 0) .5f else 1f
            val rage = if (zombie.angry) 2f else 1f
            val movement = zombie.baseMoveSpeed * dt / 1_000f * slow * rage *
                (if (special?.rule == DefenseRule.MINI) 1.45f else 1f)
            when {
                zombie.returning -> {
                    zombie.x += movement
                    if (zombie.x >= 9.6f) { zombie.health = 0; zombie.armor = 0 }
                }
                else -> zombie.x -= movement
            }
            if (zombie.type.behavior == ZombieBehavior.CRUSH) {
                val tile = zombie.x.toInt().coerceIn(0, 8)
                iceTrails[zombie.row to tile] = elapsedMs + 30_000L
            }
        }
        if (zombie.type == ZombieKind.BOBSLED && !onIce(zombie)) {
            dismount(zombie)
            return
        }
        if (zombie.x <= .32f && !zombie.returning && zombie.isMowerTarget() && mowerRows.remove(zombie.row)) {
            mowerSpawnBlockedUntilMs[zombie.row] = elapsedMs + 10_000L
            explosions += DefenseExplosion(zombie.row, MOWER_START_X, 1_400L, 1_400L, 0f, DefenseEffectKind.MOWER)
            zombie.crushByMower(MOWER_START_X)
        } else if (zombie.x < -.5f) {
            if (garden?.reverse == true) {
                garden?.puzzle?.captured?.add(zombie.row)
                zombies.remove(zombie)
                return
            }
            lives--
            zombies.remove(zombie)
            releaseSpawnBudget(zombie)
            if (lives <= 0) finished = true
        }
    }

    // Check the front runner, so a plant immediately beyond the ice cannot hold the sled on it.
    // The timer belongs to the carrier. A stolen box cannot finish its countdown.
    private fun openBox(carrier: DefenseZombieUnit, dt: Long): Boolean {
        if (carrier.boxOpensMs < 0L) {
            carrier.boxOpensMs = if (random.nextInt(100) < 5) random.nextLong(4_400L, 7_541L)
                else random.nextLong(13_220L, 22_681L)
        }
        if (carrier.specialMs < carrier.boxOpensMs) return false
        if (carrier.boxFuseMs == 0L) carrier.boxFuseMs = BOX_FUSE_MS
        carrier.boxFuseMs = (carrier.boxFuseMs - dt).coerceAtLeast(0L)
        if (carrier.boxFuseMs > 0L) return true
        val col = carrier.x.toInt().coerceIn(0, 8)
        val row = carrier.row
        plants.removeAll { plant ->
            val hit = plant.row in row - 1..row + 1 && plant.type != DefensePlant.FLOWERPOT &&
                (col - 1..col + 1).any { plant.occupiesColumn(it) }
            if (hit) plant.health = 0
            hit
        }
        explosions += DefenseExplosion(row, col + .5f, 500L, 500L, 1.5f)
        garden?.puzzle?.chain(this, row, col)
        carrier.health = 0
        return true
    }

    private fun onIce(sled: DefenseZombieUnit) =
        (sled.row to (sled.x - .2f).toInt().coerceIn(0, 8)) in iceTrails

    private fun dismount(sled: DefenseZombieUnit) {
        // stepZombie iterates a snapshot. Replace the team in place to preserve targeting order.
        val index = zombies.indexOf(sled)
        zombies.removeAt(index)
        val capacity = sled.spawnHealth - sled.spawnArmor
        var excess = (capacity - sled.health).coerceAtLeast(0)
        var walking = 0
        repeat(4) { seat ->
            // Keep fractional mini/survival scaling and apply overflow to the front seats first.
            val full = capacity / 4 + if (seat < capacity % 4) 1 else 0
            val hit = minOf(excess, full)
            excess -= hit
            if (hit == full) {
                special?.recordVaseDefeat()
                garden?.defeated()
                return@repeat
            }
            // Keep the lead target's ID so a piercing shot cannot hit that seat twice.
            val member = DefenseZombieUnit(
                if (walking == 0) sled.id else nextId++, ZombieKind.DRIFTER, sled.row,
                sled.x + .55f * walking, health = full - hit, sledSeat = seat,
                slowedMs = sled.slowedMs, stunnedMs = sled.stunnedMs, friendly = sled.friendly
            )
            member.spawnHealth = full
            member.animationMs = sled.animationMs + seat * 145L
            member.spawnBudgetCost = sled.spawnBudgetCost / (4 - seat)
            sled.spawnBudgetCost -= member.spawnBudgetCost
            zombies.add(index + walking, member)
            walking++
        }
    }

    private fun resolveMowerCollisions() {
        for (mower in explosions) {
            if (mower.kind != DefenseEffectKind.MOWER) continue
            val mowerX = mower.mowerX
            for (zombie in zombies) {
                if (zombie.row == mower.row && zombie.totalHealth > 0 &&
                    zombie.isMowerTarget() && kotlin.math.abs(zombie.x - mowerX) <= .55f) {
                    zombie.crushByMower(mowerX)
                }
            }
        }
    }

    private fun DefenseZombieUnit.crushByMower(x: Float) {
        health = 0
        armor = 0
        mowerCrushedMs = 280L
        this.x = x
    }

    fun cost(type: DefensePlant): Int? = if (type == DefensePlant.IMITATER) imitaterTarget?.cost else type.cost
    fun rechargeMs(type: DefensePlant): Long =
        if (type == DefensePlant.IMITATER) imitaterTarget?.rechargeMs ?: 0L else type.rechargeMs

    fun select(type: DefensePlant): String {
        if (finished) return "本局已结束"
        if (special != null) return "请从左侧选择卡片"
        if (type == DefensePlant.LILYPAD && !battlefield.hasPool) return "当前战场没有水域"
        if (selected == type) {
            selected = null
            if (type == DefensePlant.IMITATER) imitaterTarget = null
            return "已取消选择：${type.title}"
        }
        if (question != null) return "请先完成当前题目"
        if (type == DefensePlant.IMITATER) {
            if ((readyAt[type] ?: 0L) > elapsedMs) return "模仿者还在冷却"
            shovelMode = false
            cobTargeting = null
            selected = type
            imitaterTarget = null
            return "已选择模仿者：再点一张植物卡选择复制对象"
        }
        val cost = cost(type) ?: return "模仿者需要先选择复制对象"
        if (sun < cost) return "阳光不足：${type.title}需要 $cost 点"
        if ((readyAt[type] ?: 0L) > elapsedMs) return "${type.title}还在冷却"
        shovelMode = false
        cobTargeting = null
        selected = type
        return "已选${type.title} · $cost 阳光，${type.plantingHint()}"
    }

    fun chooseImitaterTarget(type: DefensePlant): String {
        if (selected != DefensePlant.IMITATER) return "请先选择模仿者卡片"
        if (type == DefensePlant.IMITATER) return "模仿者不能复制自己"
        if (type.upgradeBase != null) return "模仿者不能复制升级植物"
        if (question != null) return "请先完成当前题目"
        if (sun < type.cost) return "阳光不足：复制${type.title}需要 ${type.cost} 点"
        if ((readyAt[DefensePlant.IMITATER] ?: 0L) > elapsedMs) return "模仿者还在冷却"
        imitaterTarget = type
        return "复制${type.title} · ${type.cost} 阳光，${type.plantingHint()}"
    }

    fun toggleShovel() {
        if (special?.actionOnly == true || garden?.canShovel == false || question != null || finished) return
        special?.picked = null
        shovelMode = !shovelMode
        if (selected == DefensePlant.IMITATER) imitaterTarget = null
        selected = null
        cobTargeting = null
    }

    fun tapSupply(card: SupplyCard, settings: GameSettings): String {
        val battle = special ?: return "请先选择植物"
        if (garden?.reserve == true && garden?.planning != true) return "等待下一次整备"
        if (finished || question != null || card !in battle.cards) return "这张卡暂不可用"
        if (battle.picked === card) {
            selected = null
            battle.picked = null
            return "已取消选择"
        }
        sunShortage(card)?.let { return it }
        shovelMode = false
        selected = null
        battle.picked = null
        if (card.unlocked) {
            selectSupply(battle, card)
            gardenBalance?.let {
                val verb = if (card.attacker == null) "种下" else "派出"
                return "${verb}后还剩 ${it - card.price} 阳光"
            }
            return when (battle.rule) {
                DefenseRule.TAP -> "已选星锤，点敌人敲击"
                DefenseRule.BOWLING -> "已选${battle.rule.label(card.plant)}，点一行发射"
                else -> "已选${card.label(battle.rule)}"
            }
        }
        val problem = card.problem ?: MathEngine.generate(settings, random)
            ?: return "当前范围无法出题，请调整练习设置"
        card.problem = problem
        question = DefenseQuestion(problem, -1, 0, 0, 0f, value = 0, card = card)
        if (battle.fixedDeck) return "答对选中${card.label(battle.rule)}"
        return "答对解锁${card.label(battle.rule)}"
    }

    private fun selectSupply(battle: SpecialBattle, card: SupplyCard) {
        battle.picked = card
        selected = card.plant
    }

    internal fun spendCard(card: SupplyCard) {
        if (--card.uses > 0) return
        special?.discard(card, elapsedMs)
        selected = null
    }

    private fun playSpecial(battle: SpecialBattle, row: Int, col: Int): String? {
        val card = battle.picked
        garden?.arcade?.tap(this, row, col, card)?.let { return it }
        if (battle.rule == DefenseRule.VASE) {
            battle.vases.firstOrNull { it.row == row && it.col == col }?.let {
                if (card != null) return "先取消选卡，再砸罐子"
                return battle.reveal(this, it)
            }
        }
        if (card == null || !card.unlocked || card !in battle.cards || card.plant != selected)
            return if (battle.cards.any { it.unlocked }) "先点一张已解锁的卡" else "点左侧卡片答题解锁"
        if (garden?.reverse == true) return garden!!.puzzle!!.deploy(this, card, row, col)
        when (battle.rule) {
            DefenseRule.BOWLING -> {
                battle.nuts += RollingNut(row, card.plant.bowlingKind)
                spendCard(card)
                return "已发射${battle.rule.label(card.plant)}"
            }
            DefenseRule.TAP -> {
                val target = zombies.firstOrNull { it.row == row && it.totalHealth > 0 &&
                    kotlin.math.abs(it.x - (col + .5f)) <= .8f } ?: return "点准敌人再敲，次数不扣"
                battle.strike(this, target)
                plantHitSoundEvents++
                spendCard(card)
                return "已敲中，星锤剩余 ${card.uses} 次"
            }
            else -> Unit
        }
        val mech = battle.mech ?: return null
        if (card.plant == DefensePlant.ICE || card.plant == DefensePlant.JALAPENO) {
            if (mech.health > 0) {
                if (!mech.active) return "等机甲低头蓄力再使用"
                if (mech.kind.counter != card.plant) return "用${mech.kind.counter.title}化解${mech.kind.label}"
                if (card.plant == DefensePlant.JALAPENO && row != mech.row) return "请点冰球所在的第 ${mech.row + 1} 行"
            }
            if (card.plant == DefensePlant.ICE) {
                zombies.forEach { it.stunnedMs = 4_000; it.slowedMs = 5_000 }
            } else {
                zombies.filter { it.row == row }.forEach { damage(it, card.plant.damage) }
                explosions += DefenseExplosion(row, 0f, 700L, 700L, .55f, DefenseEffectKind.FLAME_ROW, row, 9f)
            }
            spendCard(card)
            if (mech.health == 0) return "已使用${card.plant.title}，清理剩余敌人"
            mech.counter(this)
            return "已化解${mech.kind.label}，集火时间延长 3 秒"
        }
        if (col >= 7) return "机甲占据右侧两列"
        return null
    }

    /** A planting hint must never spend a card or trigger a non-plant action. */
    internal fun showsPlantingHint(row: Int, col: Int): Boolean {
        val packet = selected ?: return false
        if (garden?.sideBoard == true || finished || question != null || shovelMode) return false
        if (campaignLevel != null && row !in campaignLevel.activeRows) return false
        val type = if (packet == DefensePlant.IMITATER) imitaterTarget ?: return false else packet
        special?.let { battle ->
            if (battle.rule == DefenseRule.BOWLING || battle.rule == DefenseRule.TAP) return false
            if (battle.vases.any { it.row == row && it.col == col }) return false
            if (battle.mech != null && (col >= 7 || type == DefensePlant.ICE || type == DefensePlant.JALAPENO))
                return false
        }
        return plantingProblem(type, row, col) == null
    }

    private fun kernelPartner(row: Int, col: Int): DefensePlantUnit? {
        val inPot = plants.any { it.row == row && it.col == col && it.type == DefensePlant.FLOWERPOT }
        return plants.firstOrNull { candidate ->
            candidate.row == row && candidate.type == DefensePlant.KERNEL &&
                kotlin.math.abs(candidate.col - col) == 1 &&
                plants.none { it.row == row && it.col == candidate.col && it.stackLayer == 2 } &&
                inPot == plants.any {
                    it.row == row && it.col == candidate.col && it.type == DefensePlant.FLOWERPOT
                }
        }
    }

    private fun plantingProblem(type: DefensePlant, row: Int, col: Int): String? {
        val cell = row to col
        craters[cell]?.let { return "弹坑还需 ${(it - elapsedMs + 999) / 1_000} 秒恢复" }
        if (cell in iceTrails) return "冰道融化后才能种植"
        val isWater = row in battlefield.waterRows
        val aquaticPlant = type in WATER_PLANTS
        if (aquaticPlant && !isWater) return "${type.title}只能放在水域"
        var base: DefensePlantUnit? = null
        var body: DefensePlantUnit? = null
        var pumpkin = false
        for (plant in plants) {
            if (plant.row != row || !plant.occupiesColumn(col)) continue
            if (plant.type == DefensePlant.COB) return "玉米加农炮占用两格"
            when (plant.stackLayer) {
                0 -> base = plant
                1 -> body = plant
                2 -> pumpkin = true
            }
        }
        if (type == DefensePlant.FLOWERPOT && isWater) return "花盆只能放在陆地或屋顶"
        if (type.kind == PlantKind.SPIKE && (isWater || battlefield.roof || base != null))
            return "${type.title}只能种在没有底座的陆地上"
        if (type == DefensePlant.MINE && isWater) return "土豆地雷不能种在水路"
        if (aquaticPlant && type != DefensePlant.CATTAIL && (base != null || body != null))
            return "${type.title}需要空水格"
        if (type == DefensePlant.COFFEE)
            return if (body != null && body.type in MUSHROOMS && !body.awake) null else "咖啡豆需要种在沉睡的蘑菇上"
        if (type == DefensePlant.GRAVE && cell !in gravestones) return "墓碑吞噬者只能种在墓碑上"
        if (type != DefensePlant.GRAVE && cell in gravestones) return "先用墓碑吞噬者清理这里的墓碑"
        if (isWater && !aquaticPlant && base?.type != DefensePlant.LILYPAD &&
            !(type == DefensePlant.PUMPKIN && body?.type == DefensePlant.CATTAIL))
            return "水域需要先种荷叶"
        if (battlefield.roof && type != DefensePlant.FLOWERPOT && base?.type != DefensePlant.FLOWERPOT)
            return "屋顶需要先种花盆，再种其他植物"
        if (type == DefensePlant.COB) {
            if (body?.type == DefensePlant.KERNEL && pumpkin) return "套着南瓜头的玉米投手不能合成巨炮"
            if (body?.type != DefensePlant.KERNEL || kernelPartner(row, col) == null)
                return "玉米加农炮需要由同一行相邻的两株玉米投手合成"
            return null
        }
        val upgradeBase = type.upgradeBase
        val upgradeFrom = if (upgradeBase == DefensePlant.LILYPAD) base else body
        if (upgradeBase != null && (upgradeFrom?.type != upgradeBase ||
                type == DefensePlant.CATTAIL && body != null))
            return "${type.title}需要在${upgradeBase.title}上升级"
        when (type.stackLayer) {
            0 -> if (base != null || body != null || pumpkin) return "这个格子已经种了植物"
            1 -> if (upgradeBase == null && body != null) return "这个格子已经种了植物"
            2 -> if (pumpkin) return "这个格子已经套了南瓜头"
        }
        return null
    }

    fun tapCell(row: Int, col: Int): String {
        if (row !in 0 until battlefield.rowCount || col !in 0..8) return "请点击轨道格子"
        if (campaignLevel != null && row !in campaignLevel.activeRows) return "本关尚未开放这条路线"
        if (finished) return "本局已结束"
        if (question != null) return "请先完成当前题目"
        if (shovelMode) {
            val target = plants.asSequence().filter { it.row == row && it.occupiesColumn(col) }
                .maxByOrNull { it.stackLayer }
            shovelMode = false
            if (target == null) return "这里没有可铲除的植物"
            plants.remove(target)
            if (garden?.reserve == true) {
                garden!!.arcade!!.points += target.type.cost
                noteSunChange(target.row, target.col, target.type.cost, "铲除${target.type.title}")
            }
            return "已铲除：${target.type.title}"
        }
        special?.let { battle -> playSpecial(battle, row, col)?.let { return it } }
        cobTargeting?.let { cob ->
            if (cob !in plants) { cobTargeting = null; return "巨炮已移除" }
            if (cob.elapsedMs < cob.type.intervalMs) {
                return "巨炮装填中：${((cob.type.intervalMs - cob.elapsedMs + 999) / 1_000)}秒后可发射"
            }
            val launchX = cob.centerColumn
            val impactX = col + .5f
            shots += DefenseShot(row = cob.row, x = launchX, damage = 0, slows = false,
                targetKind = PlantKind.COB, speed = .0025f, launchX = launchX, landingX = impactX,
                sourceType = DefensePlant.COB,
                flightDurationMs = (kotlin.math.abs(impactX - launchX) / .0025f).toLong().coerceAtLeast(350L),
                arcHeightCells = 1.25f, impactAtEnd = true, impactRow = row, impactX = impactX)
            cob.elapsedMs = 0L
            cobTargeting = null
            return "巨炮已发射，落点范围 3×3"
        }
        val packet = selected
        val tappedCob = plants.firstOrNull { it.row == row && it.type == DefensePlant.COB && it.occupiesColumn(col) }
        if (tappedCob != null && packet == null) {
            if (tappedCob.elapsedMs < tappedCob.type.intervalMs) {
                return "巨炮装填中：${((tappedCob.type.intervalMs - tappedCob.elapsedMs + 999) / 1_000)}秒后可发射"
            }
            selected = null
            cobTargeting = tappedCob
            return "巨炮已就绪：再点一次轨道格选择落点"
        }
        if (packet == null) return "先选择左侧植物，再点种植位置"
        val type = if (packet == DefensePlant.IMITATER)
            imitaterTarget ?: return "先点一张植物卡选择模仿者的复制对象"
        else packet
        plantingProblem(type, row, col)?.let { return it }
        if (type == DefensePlant.COFFEE) {
            val target = plants.first { it.row == row && it.col == col && it.type in MUSHROOMS && !it.awake }
            val cost = if (packet == DefensePlant.IMITATER) type.cost else packet.cost
            if (sun < cost) return "阳光不足：需要 $cost 点"
            if ((readyAt[packet] ?: 0L) > elapsedMs) return "${packet.title}还在冷却"
            sun -= cost
            readyAt[packet] = elapsedMs + type.rechargeMs
            target.awake = true
            target.elapsedMs = 0L
            target.attackMs = 650L
            explosions += DefenseExplosion(row, col + .5f, 650L, 650L, .7f, DefenseEffectKind.WAKE)
            if (packet == DefensePlant.IMITATER)
                explosions += DefenseExplosion(row, col + .5f, 800L, 800L, .9f, DefenseEffectKind.TRANSFORM)
            selected = null
            return "已唤醒：${target.type.title}"
        }
        if (packet == DefensePlant.COB) {
            val kernel = plants.first { it.row == row && it.col == col && it.type == DefensePlant.KERNEL }
            val partner = checkNotNull(kernelPartner(row, col))
            if (sun < type.cost) return "阳光不足：需要 ${type.cost} 点"
            if ((readyAt[type] ?: 0L) > elapsedMs) return "${type.title}还在冷却"
            val anchorCol = minOf(kernel.col, partner.col)
            plants.remove(kernel); plants.remove(partner)
            sun -= type.cost
            plants += DefensePlantUnit(type, row, anchorCol)
            readyAt[type] = elapsedMs + type.rechargeMs
            selected = null
            return "两株玉米投手已合成为玉米加农炮；初次装填需 35 秒"
        }
        val upgradeFrom = type.upgradeBase?.let { required ->
            plants.first { it.row == row && it.col == col && it.type == required }
        }
        val card = special?.picked
        if (card == null) {
            val cost = if (packet == DefensePlant.IMITATER) type.cost else packet.cost
            if (sun < cost) return "阳光不足：需要 $cost 点"
            if ((readyAt[packet] ?: 0L) > elapsedMs) return "${packet.title}还在冷却"
            sun -= cost
        }
        val unit = DefensePlantUnit(if (packet == DefensePlant.IMITATER) DefensePlant.IMITATER else type, row, col)
        if (packet == DefensePlant.IMITATER) {
            unit.disguiseType = type
            unit.transformingMs = 800L
            unit.attackMs = 800L
        } else if (type == DefensePlant.GRAVE) {
            unit.attackMs = 1_250L
        }
        if (battlefield.night && type in MUSHROOMS) unit.awake = true
        if (type == DefensePlant.GLOOM && upgradeFrom?.awake == true) unit.awake = true
        if (upgradeFrom != null) plants.remove(upgradeFrom)
        plants += unit
        if (card != null) {
            garden?.arcade?.planted(this, unit, card)
            spendCard(card)
        }
        else readyAt[packet] = elapsedMs + if (packet == DefensePlant.IMITATER) type.rechargeMs else packet.rechargeMs
        // Retain the copied price and cooldown for the card until it recharges.
        selected = null
        return "已种下：${type.title}"
    }

    fun tapStar(starId: Long, settings: GameSettings): MathProblem? {
        if (question != null || finished) return null
        val star = stars.firstOrNull { it.id == starId } ?: return null
        val base = settings.normalized()
        var challengeHint: String? = null
        var usedRangeStep: Boolean? = null
        var problem: MathProblem? = null
        if (star.largeSun) {
            val rangeLimit = when {
                base.maxNumber < 10 -> minOf(10, base.maxNumber + 5)
                else -> (base.maxNumber.toLong() + maxOf(10, (base.maxNumber + 1) / 2))
                    .coerceAtMost(1_000_000L).toInt()
            }
            val rangeStep = if (rangeLimit > base.maxNumber) {
                val rangeSettings = base.copy(maxNumber = rangeLimit).normalized()
                val rangeLabel = if (rangeSettings.minNumber == 0) "范围扩到 $rangeLimit 以内"
                    else "范围扩到 ${rangeSettings.minNumber}～$rangeLimit"
                Triple(rangeSettings, rangeLabel, true)
            } else null
            val complexityStep = if (base.terms < 5)
                Triple(base.copy(terms = base.terms + 1), "多算一步（${base.terms + 1}个数）", false)
            else null
            val canAlternate = rangeStep != null && complexityStep != null
            val candidates = if (nextLargeSunChallengeUsesRange)
                listOfNotNull(rangeStep, complexityStep) else listOfNotNull(complexityStep, rangeStep)
            val baseRange = base.minNumber..base.maxNumber
            for ((candidate, hint, usesRange) in candidates) {
                var attempts = if (usesRange) 12 else 1
                while (attempts-- > 0) {
                    val generated = MathEngine.generate(candidate, random) ?: break
                    val usesExpandedRange = generated.start !in baseRange || generated.answer !in baseRange ||
                        generated.steps.any { it.operand !in baseRange }
                    if (!usesRange || usesExpandedRange) {
                        problem = generated
                        challengeHint = hint
                        usedRangeStep = usesRange
                        break
                    }
                }
                if (problem != null) break
            }
            if (problem == null) return null
            if (canAlternate && usedRangeStep != null)
                nextLargeSunChallengeUsesRange = !usedRangeStep
        } else {
            problem = MathEngine.generate(base, random) ?: return null
        }
        question = DefenseQuestion(problem, starId, star.row, star.col, star.progress,
            star.value, star.largeSun, challengeHint)
        return problem
    }

    fun answer(value: Double, difficulty: DefenseDifficulty): Boolean {
        lastAutoPickupAward = 0
        val pending = question ?: return false
        pending.card?.let { card ->
            val battle = special ?: return false
            if (finished || card !in battle.cards) return false
            if (!value.isFinite() || kotlin.math.abs(value - pending.problem.answer) > 1e-9) {
                answeredIncorrectly++
                pending.draft = ""
                card.mistakes++
                if (difficulty == DefenseDifficulty.NIGHTMARE) {
                    battle.discard(card, elapsedMs)
                    question = null
                }
                return false
            }
            question = null
            answeredCorrectly++
            card.unlocked = true
            // A correct answer readies this slot. Only a valid board tap spends it.
            if (battle.fixedDeck) selectSupply(battle, card)
            return true
        }
        val star = stars.firstOrNull { it.id == pending.starId }
        stars.removeAll { it.id == pending.starId }
        question = null
        if (finished) return false
        if (kotlin.math.abs(value - pending.problem.answer.toDouble()) > 1e-9) {
            answeredIncorrectly++
            if (difficulty == DefenseDifficulty.NIGHTMARE) sun = (sun - 25).coerceAtLeast(0)
            return false
        }
        sun += pending.value
        starFlights += StarFlight(star?.row ?: pending.row, star?.col ?: pending.col,
            star?.progress ?: pending.dropProgress, largeSun = pending.largeSun)
        answeredCorrectly++
        if (answeredCorrectly % 3 == 0) {
            lastAutoPickupAward = 2
            autoPickupCharges += lastAutoPickupAward
            collectAutoPickups()
        }
        collectedStars++
        return true
    }

    fun abandonQuestion() {
        question?.let { pending -> stars.removeAll { it.id == pending.starId } }
        question = null
    }

    fun sunQuestion(id: Long) = stars.firstOrNull { it.id == id }

    private fun createStar(star: FallingStar) {
        val produced = when {
            star.coin -> star
            star.largeSun -> star.also { regularSunsSinceLarge = 0 }
            regularSunsSinceLarge >= 4 || random.nextInt(5) == 0 -> {
                regularSunsSinceLarge = 0
                star.copy(value = LARGE_SUN_REWARD, largeSun = true)
            }
            else -> star.also { regularSunsSinceLarge++ }
        }
        if (produced.coin && plants.any { it.type == DefensePlant.GOLDMAGNET && it.awake }) {
            sun += produced.value
            collectedStars++
            starFlights += StarFlight(produced.row, produced.col, produced.progress)
            return
        }
        val reserveForAnswer = garden?.awaitingSunAnswer(this) == true && produced.availableForAnswer() &&
            stars.none { it.availableForAnswer() }
        if (autoPickupCharges > 0 && !produced.largeSun && !reserveForAnswer) {
            autoPickupCharges--
            sun += produced.value
            collectedStars++
            starFlights += StarFlight(produced.row, produced.col, produced.progress)
        } else stars += produced
    }

    private fun collectAutoPickups() {
        var delayMs = 0L
        val manual = if (garden?.awaitingSunAnswer(this) == true) stars.firstOrNull { it.availableForAnswer() } else null
        while (autoPickupCharges > 0) {
            val index = stars.indexOfFirst { !it.largeSun && it !== manual }
            if (index < 0) break
            val star = stars.removeAt(index)
            starFlights += StarFlight(star.row, star.col, star.progress, delayMs = delayMs)
            delayMs += 90L
            autoPickupCharges--
            sun += star.value
            collectedStars++
        }
    }

    private fun activeSpawnRows() = campaignLevel?.activeRows
        ?.filter { it in 0 until battlefield.rowCount }
        ?: (0 until battlefield.rowCount).toList()

    private fun zombieSpawnRows(type: ZombieKind): List<Int> {
        val activeRows = activeSpawnRows()
        return activeRows.filter { row ->
            (mowerSpawnBlockedUntilMs[row] ?: 0L) <= elapsedMs && zombieCanUseLane(type, row) &&
                (type != ZombieKind.BOBSLED || iceTrails.keys.any { it.first == row })
        }
    }

    private fun zombieCanUseLane(type: ZombieKind, row: Int): Boolean {
        return if (row in battlefield.waterRows) type in POOL_ZOMBIES || type in FLOAT_VARIANT_ZOMBIES ||
            type == ZombieKind.BALLOON
        else type !in POOL_ZOMBIES
    }

    private fun spawnZombie(availableThreat: Int, forced: ZombieKind? = null, duringFlag: Boolean = false): Int {
        if (forced == ZombieKind.DASHER && !duringFlag) return 0
        val wave = (elapsedMs / 45_000).toInt()
        val pool = campaignLevel?.roofZombiePool ?: when (battlefield) {
            DefenseBattlefield.LAWN_POOL -> when {
                wave == 0 -> listOf(ZombieKind.DRIFTER, ZombieKind.DUCK)
                wave == 1 -> listOf(ZombieKind.DRIFTER, ZombieKind.SIGNAL, ZombieKind.SHELL,
                    ZombieKind.NEWSPAPER, ZombieKind.DUCK)
                else -> listOf(ZombieKind.DRIFTER, ZombieKind.SIGNAL, ZombieKind.SHELL,
                    ZombieKind.NEWSPAPER, ZombieKind.HEAVY, ZombieKind.VAULT, ZombieKind.FOOTBALL,
                    ZombieKind.ZAMBONI, ZombieKind.BOBSLED, ZombieKind.DOLPHIN, ZombieKind.DUCK, ZombieKind.SNORKEL)
            }
            DefenseBattlefield.NIGHT_GARDEN -> when {
                wave == 0 -> listOf(ZombieKind.DRIFTER, ZombieKind.SHELL)
                wave == 1 -> listOf(ZombieKind.DRIFTER, ZombieKind.SIGNAL, ZombieKind.SHELL,
                    ZombieKind.NEWSPAPER, ZombieKind.SCREEN, ZombieKind.DANCER)
                else -> listOf(ZombieKind.DRIFTER, ZombieKind.SHELL, ZombieKind.NEWSPAPER,
                    ZombieKind.SCREEN, ZombieKind.DANCER, ZombieKind.JACK, ZombieKind.BALLOON,
                    ZombieKind.DIGGER, ZombieKind.POGO, ZombieKind.YETI)
            }
            DefenseBattlefield.ROOFTOP -> when {
                wave == 0 -> listOf(ZombieKind.DRIFTER, ZombieKind.SHELL)
                wave == 1 -> listOf(ZombieKind.DRIFTER, ZombieKind.SIGNAL, ZombieKind.HEAVY,
                    ZombieKind.NEWSPAPER, ZombieKind.FOOTBALL)
                else -> listOf(ZombieKind.DRIFTER, ZombieKind.HEAVY, ZombieKind.VAULT,
                    ZombieKind.FOOTBALL, ZombieKind.BUNGEE, ZombieKind.LADDER,
                    ZombieKind.CATAPULT, ZombieKind.GIANT)
            }
            DefenseBattlefield.DAY_LAWN -> when {
                wave == 0 -> listOf(ZombieKind.DRIFTER)
                else -> listOf(ZombieKind.DRIFTER, ZombieKind.SIGNAL, ZombieKind.SHELL,
                    ZombieKind.VAULT, ZombieKind.HEAVY, ZombieKind.NEWSPAPER)
            }
            DefenseBattlefield.NIGHT_LAWN -> when {
                wave == 0 -> listOf(ZombieKind.DRIFTER, ZombieKind.SHELL)
                else -> listOf(ZombieKind.DRIFTER, ZombieKind.SIGNAL, ZombieKind.SHELL,
                    ZombieKind.NEWSPAPER, ZombieKind.SCREEN, ZombieKind.FOOTBALL, ZombieKind.DANCER)
            }
            DefenseBattlefield.DAY_POOL -> when {
                wave == 0 -> listOf(ZombieKind.DRIFTER, ZombieKind.DUCK)
                else -> listOf(ZombieKind.DRIFTER, ZombieKind.SIGNAL, ZombieKind.SHELL,
                    ZombieKind.DUCK, ZombieKind.SNORKEL, ZombieKind.ZAMBONI,
                    ZombieKind.BOBSLED, ZombieKind.DOLPHIN)
            }
            DefenseBattlefield.FOG_POOL -> when {
                wave == 0 -> listOf(ZombieKind.DRIFTER, ZombieKind.DUCK)
                else -> listOf(ZombieKind.DRIFTER, ZombieKind.SHELL, ZombieKind.NEWSPAPER,
                    ZombieKind.DUCK, ZombieKind.SNORKEL, ZombieKind.DOLPHIN, ZombieKind.JACK,
                    ZombieKind.BALLOON, ZombieKind.DIGGER, ZombieKind.POGO)
            }
            DefenseBattlefield.NIGHT_ROOF -> when {
                wave == 0 -> listOf(ZombieKind.DRIFTER, ZombieKind.SHELL)
                else -> listOf(ZombieKind.DRIFTER, ZombieKind.HEAVY, ZombieKind.VAULT,
                    ZombieKind.BUNGEE, ZombieKind.LADDER, ZombieKind.CATAPULT, ZombieKind.GIANT)
            }
        }
        val allowed = campaignLevel?.allowedZombies ?: ZombieKind.entries.toSet()
        val pendingIntroductions = campaignLevel?.spawnEvents.orEmpty().filterIndexed { index, _ ->
            index !in triggeredCampaignEvents
        }.map { it.zombie }.toSet()
        val candidates = if (forced != null) listOf(forced) else
            pool.filter {
                it in allowed && it !in pendingIntroductions &&
                    // Late armor can keep a lone kernel-pult busy long after the raid ends.
                    !(special?.rule == DefenseRule.RAID && elapsedMs >= 90_000 && it == ZombieKind.HEAVY) &&
                    it != ZombieKind.SIGNAL && it != ZombieKind.DASHER
            }
        val eligible = candidates.filter { it.threatPoints() <= availableThreat &&
            (it != ZombieKind.BOBSLED || iceTrails.isNotEmpty()) }
        if (eligible.isEmpty()) return 0
        val type = eligible.random(random)
        val row = zombieSpawnRows(type).randomOrNull(random) ?: return 0
        val threat = type.threatPoints()
        if (special?.rule == DefenseRule.MINI) {
            repeat(2) { offset ->
                zombies += DefenseZombieUnit(nextId++, type, row, 9.1f + offset * .6f,
                    health = type.health / 4, armor = type.armor / 4, spawnBudgetCost = if (offset == 1) threat else 0)
            }
        } else zombies += DefenseZombieUnit(nextId++, type, row, 9.1f, spawnBudgetCost = threat)
        return threat
    }

    private fun spawnGroup(availableThreat: Int, size: Int, forced: List<ZombieKind> = emptyList()): Int {
        var remainingThreat = availableThreat
        var usedThreat = 0
        val groupRows = mutableMapOf<Int, Int>()
        repeat(size) {
            val threat = spawnZombie(remainingThreat, forced.getOrNull(it))
            if (threat == 0) return usedThreat
            val zombie = zombies.last()
            if ((groupRows[zombie.row] ?: 0) > 0) {
                if (zombie.type in WATER_LANE_ZOMBIES) {
                    zombie.x += (groupRows[zombie.row] ?: 0) * .45f
                } else {
                    val otherRow = zombieSpawnRows(zombie.type).firstOrNull { it !in groupRows }
                    if (otherRow != null) zombie.row = otherRow
                    else zombie.x += (groupRows[zombie.row] ?: 0) * .45f
                }
            }
            groupRows[zombie.row] = (groupRows[zombie.row] ?: 0) + 1
            usedThreat += threat
            remainingThreat -= threat
        }
        return usedThreat
    }

    private fun releaseSpawnBudget(zombie: DefenseZombieUnit) {
        threatUsed = (threatUsed - zombie.spawnBudgetCost).coerceAtLeast(0)
        zombie.spawnBudgetCost = 0
    }

    private fun ZombieKind.threatPoints() = when (this) {
        ZombieKind.DRIFTER, ZombieKind.SIGNAL, ZombieKind.DUCK, ZombieKind.BACKUP, ZombieKind.IMP -> 1
        ZombieKind.SHELL, ZombieKind.VAULT, ZombieKind.NEWSPAPER, ZombieKind.DANCER,
        ZombieKind.SNORKEL, ZombieKind.DOLPHIN, ZombieKind.JACK, ZombieKind.BALLOON,
        ZombieKind.DIGGER, ZombieKind.POGO, ZombieKind.BUNGEE, ZombieKind.YETI, ZombieKind.LADDER -> 2
        ZombieKind.GIANT -> 4
        ZombieKind.BOSS -> 6
        else -> ((health + armor + 499) / 500).coerceAtLeast(1)
    }

    private fun damage(zombie: DefenseZombieUnit, amount: Int, source: PlantKind? = null) {
        if (zombie.swallowedMs > 0 || zombie.inFlight) return
        val alive = zombie.totalHealth > 0
        plantHitSoundEvents++
        val hadGear = zombie.armor > 0
        if (zombie.airborne && (source == PlantKind.CACTUS || source == PlantKind.CATTAIL)) {
            zombie.armor = 0
            zombie.fallingMs = BALLOON_FALL_MS
            return
        }
        if (zombie.type == ZombieKind.SCREEN && source in SHIELD_BYPASS_SHOTS) {
            zombie.health -= amount
            // An intact door cannot keep a defeated carrier alive.
            if (zombie.health <= 0) zombie.armor = 0
        } else if (zombie.type == ZombieKind.NEWSPAPER && source in SHIELD_BYPASS_SHOTS) {
            zombie.armor = (zombie.armor - amount).coerceAtLeast(0)
            zombie.health -= amount
        } else {
            val armorDamage = minOf(zombie.armor, amount)
            zombie.armor -= armorDamage
            zombie.health -= amount - armorDamage
        }
        if (alive && zombie.totalHealth <= 0) {
            special?.recordVaseDefeat()
            garden?.defeated()
        }
        if (hadGear && zombie.armor == 0 && zombie.type in DAMAGEABLE_GEAR) {
            zombie.equipmentRemoved = true
            zombie.gearLostMs = 650L
            if (zombie.type == ZombieKind.NEWSPAPER) {
                zombie.angry = true
                zombie.stunnedMs = maxOf(zombie.stunnedMs, 800L)
            }
        }
        if (hadGear && zombie.armor == 0 && zombie.type in TOOL_GEAR) {
            zombie.equipmentRemoved = true
            zombie.gearLostMs = 650L
            if (zombie.underground && zombie.totalHealth > 0) zombie.surface(turnRight = false)
        }
    }
}
