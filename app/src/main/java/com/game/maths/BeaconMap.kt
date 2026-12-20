package com.game.maths

import com.game.maths.BeaconRegion.*
import kotlin.math.abs
import kotlin.math.sign

internal const val BEACON_W = 7
internal const val BEACON_H = 4
internal const val BEACON_SIZE = BEACON_W * BEACON_H

internal enum class BeaconRegion(val title: String) {
    MEADOW("萤火草原"), SHORE("潮汐群岛"), CANYON("琥珀古堡"), AURORA("极光天街")
}

internal enum class BeaconKind(
    val title: String, val price: Int, val power: Int, val interval: Int,
    val reach: Float, val feature: String
) {
    ARROW("快箭", 4, 9, 9, 1.85f, "连发快，在弯道多打几次"),
    ICE("冰铃", 4, 6, 14, 1.86f, "减速 1.6 秒，搭配群攻塔"),
    BOMB("焰果", 6, 16, 22, 1.92f, "炸到周围一格内的整群敌人"),
    RAY("棱镜", 6, 18, 23, 2.60f, "远射穿甲，发射慢，搭配群攻塔"),
    FORK("雷云", 7, 10, 14, 2.04f, "电弧最多跳到三个相邻敌人"),
    WIND("风轮", 8, 16, 20, 2.12f, "击退目标，同一敌人 2.8 秒内只退一次")
}

internal enum class BeaconFoe(
    val symbol: Char, val title: String, val health: Int, val speed: Float,
    val tip: String, val armor: Int = 0
) {
    PUFF('p', "墨团", 36, .99f, "行动平稳，快箭塔适合对付它"),
    RUNNER('s', "飞耳", 27, 1.61f, "跑得快，冰铃能拖住它"),
    SHELL('h', "铁盔", 63, .79f, "快箭只打三分之一，棱镜穿甲，其他攻击挡 8 点，至少受 1 点伤害", 8),
    ECHO('e', "闪尾", 39, .98f, "闪光时冲刺，提前在终点补火力"),
    FROST('f', "雪精", 48, 1.22f, "不怕冰铃减速，用风轮击退"),
    TWIN('m', "双子", 50, .95f, "被打散会变成两个小墨点，用群攻清理"),
    MENDER('r', "药灵", 52, .87f, "每两秒给附近伙伴回血，点它优先集火"),
    CHIEF('b', "夜枭王", 275, .62f, "快箭只打三分之一，棱镜穿甲，其他攻击挡 2 点。半血加速，抵达即熄灯", 2),
    DROP('d', "小墨点", 14, 1.25f, "双子分出来的墨点，漏掉也扣一颗心")
}

internal enum class BeaconBlock(val code: Char, val title: String, val hp: Int, val loot: Int) {
    VINE('v', "星藤", 28, 1), ROCK('r', "岩石", 55, 2), CHEST('x', "宝匣", 82, 4)
}

internal data class BeaconPoint(val x: Float, val y: Float) {
    fun distance2(other: BeaconPoint): Float {
        val dx = x - other.x
        val dy = y - other.y
        return dx * dx + dy * dy
    }
}

internal val beaconPoints = List(BEACON_SIZE) { BeaconPoint(it % BEACON_W + .5f, it / BEACON_W + .5f) }

private fun cell(key: String): Int {
    val col = key[0] - 'A'
    val row = key[1] - '1'
    require(col in 0 until BEACON_W && row in 0 until BEACON_H)
    return row * BEACON_W + col
}

/** Authored corners expand to the exact same squares for motion, targeting, drawing and taps. */
internal class BeaconRoad(turns: String) {
    val cells = buildList<Int> {
        turns.split(" ").forEach { key ->
            val stop = cell(key)
            if (isEmpty()) add(stop) else {
                val dx = stop % BEACON_W - last() % BEACON_W
                val dy = stop / BEACON_W - last() / BEACON_W
                require((dx == 0) != (dy == 0))
                repeat(abs(dx) + abs(dy)) { add(last() + dx.sign + BEACON_W * dy.sign) }
            }
        }
    }
    val length = cells.lastIndex.toFloat()
    fun point(distance: Float): BeaconPoint {
        val d = distance.coerceIn(0f, length)
        val i = d.toInt()
        val a = beaconPoints[cells[i]]
        if (i == cells.lastIndex) return a
        val b = beaconPoints[cells[i + 1]]
        return BeaconPoint(a.x + (b.x - a.x) * (d - i), a.y + (b.y - a.y) * (d - i))
    }
}

internal class BeaconStage(
    val name: String, val region: BeaconRegion, routes: String, objects: String,
    script: String, val interval: Int, available: Int, val strength: Int,
    val hearts: Int = 5, val bonus: Boolean = false
) {
    val roads = routes.split('|').map(::BeaconRoad)
    val path = roads.flatMap { it.cells }.toSet()
    val end = roads.first().cells.last()
    val blocks = objects.split(' ').associate { key -> cell(key) to BeaconBlock.entries.single { it.code == key.last() } }
    val waves = script.split(' ').map { wave -> wave.map { code -> BeaconFoe.entries.single { it.symbol == code } } }
    val towers = BeaconKind.entries.take(available)
    // A cleared obstacle exposes terrain, not necessarily a foundation. Use a
    // new tower's range, never the longer range of an upgraded neighbour.
    val reachesRoad = List(BEACON_SIZE) { index ->
        if (index in path) emptyList() else towers.filter { kind ->
            path.any { beaconPoints[index].distance2(beaconPoints[it]) <= kind.reach * kind.reach }
        }
    }

    // The guide lists every discovery, even when replaying an early map.
    // The preview and the loss screen must recommend towers from this map.
    fun enemyTip(foe: BeaconFoe): String = when {
        foe == BeaconFoe.FROST && BeaconKind.WIND !in towers ->
            "不怕冰铃减速。在弯道放快箭，多打几次。"
        foe == BeaconFoe.SHELL && BeaconKind.RAY !in towers ->
            "快箭只打三分之一，其他攻击挡 8 点，至少受 1 点伤害。" +
                if (BeaconKind.BOMB in towers) "用焰果群攻。" else "用冰铃拖慢它。"
        foe == BeaconFoe.CHIEF && BeaconKind.RAY !in towers ->
            "快箭只打三分之一，其他攻击挡 2 点。半血加速，碰到灯笼就输，用冰铃拖慢它。"
        foe == BeaconFoe.TWIN && BeaconKind.BOMB !in towers ->
            "被打散会变成两个小墨点，在后段放快箭拦住它们。"
        else -> foe.tip
    }

    fun towerTip(kind: BeaconKind) = when {
        kind == BeaconKind.ICE && BeaconKind.BOMB !in towers -> "减速 1.6 秒，让快箭多打几次"
        kind == BeaconKind.RAY && BeaconKind.BOMB !in towers -> "远射穿甲，发射慢"
        else -> kind.feature
    }

    val boss = waves.last().contains(BeaconFoe.CHIEF)
    val goal = buildString {
        if (roads.size > 1) append("双路合流，")
        append("守住 ${waves.size} 波")
        if (hearts == 1) append("，一只也不能漏")
        if (boss) append("，拦住夜枭王")
    }
    val info = OrbitStage(name, goal, region.title, bonus)
}

internal object BeaconStages {
    // Legacy saves keep their original script, spawn interval and health,
    // including a wave which was between two spawns when the app closed.
    val originalOpening = listOf(
        BeaconStage("萤火小径", MEADOW, "A2 C2 C3 E3 E2 G2", "B1v F3x",
            "pppp ppspp ppsspp", 26, 2, 84),
        BeaconStage("三叶路口", MEADOW, "A1 B1 B3 E3 E2 G2 G4", "D2r B4x F1v",
            "ppssp pspspp spssspp", 24, 2, 92)
    )
    val all = listOf(
        BeaconStage("萤火小径", MEADOW, "A2 C2 C3 E3 E2 G2", "B1v F3x",
            "pppp ppssppp pspsspps", 22, 2, 92),
        BeaconStage("三叶路口", MEADOW, "A1 B1 B3 E3 E2 G2 G4", "D2r B4x F1v",
            "ppssp pspsspp pppsspps", 22, 2, 94),
        BeaconStage("露珠弯道", MEADOW, "A4 C4 C2 E2 E4 G4", "A3v D3x G2r",
            "ppppp pppssp sppsspp ppssspsp", 23, 3, 96),
        BeaconStage("风车坡道", MEADOW, "A2 B2 B4 D4 D1 F1 F3 G3", "C2x E3r G2v F4x",
            "ppssp pspssp hppshpp hpsshssp", 22, 3, 99),
        BeaconStage("叶冠巡游", MEADOW, "A1 D1 D3 F3 F2 G2 G4", "G1x B2r C3v E4x",
            "ppphpp shpsssp hphphepp pphbppss", 21, 4, 100),
        BeaconStage("潮汐湾", SHORE, "A3 C3 C1 E1 E4 G4 G2", "B2x F1v D3r C4x",
            "pppspsp hhhppss eppepesp phsphhesp", 21, 4, 105),
        BeaconStage("盐晶码头", SHORE, "A4 B4 B2 D2 D4 F4 F1 G1", "C1r A2v E2x G3r",
            "ffpsss fffhppp hpffphss effhseppp", 20, 5, 108),
        BeaconStage("回声礁", SHORE, "A1 A3 C3 C1 E1 E3 G3", "B2x G1v D2r C4x",
            "psshhsp hphphhes shfshfes ppehehhsss", 20, 5, 110),
        BeaconStage("双帆航线", SHORE, "A1 C1 C2 E2 E4 G4|A4 C4 C2 E2 E4 G4", "D1r B2x G2v F3r",
            "pspsps hhppssp fppesfff hephehsps ppffhsshhe", 20, 5, 105),
        BeaconStage("鲸歌海角", SHORE, "A2 B2 B4 D4 D2 F2 F4 G4|C1 D1 D2 F2 F4 G4", "E1r B1v E3x A4r",
            "ppphhhp shpssffp hffhhpssp sspephhsps hpsbssphh", 19, 6, 112),
        BeaconStage("古堡甬道", CANYON, "A4 D4 D2 B2 B1 F1 F3 G3", "A1v B3r E3x F4r",
            "ppmppsp mmppspp hhmhpffp smmspehpp pshphmmhsp", 19, 6, 130),
        BeaconStage("碎岩峡谷", CANYON, "G1 E1 E2 C2 C4 A4 A1", "C1x F2r B3v E3x G3r",
            "hmpsspp fmmhepsp sfsfhhmps hhmpmehps pehpphhmsf", 18, 6, 140),
        BeaconStage("阶梯天桥", CANYON, "A1 A3 C3 C2 E2 E4 G4|G1 E1 E2 E4 G4", "C1x B2r F2x G3v C4r",
            "pphmshpp ppehmessp hfhsmmpsh fmmhpesssh hpehmsshpp", 18, 6, 118),
        BeaconStage("灯笼石窟", CANYON, "G4 E4 E2 C2 C4 A4 A1|D1 C1 C2 C4 A4 A1", "B1r F1v B3x D3r G3x",
            "spsmshpp rppphfhhp pmrmphepss hhmrfshpsp smhpphrmmsh", 18, 6, 140),
        BeaconStage("风暴堡垒", CANYON, "A3 B3 B1 D1 D3 F3 F1 G1|G4 F4 F3 F1 G1", "A2v C2r E1x A4r D4x",
            "mmpshphp hhpfmsspe rpehhhepsp mssmfphhsh pfmmrehpess hhmbphrsps", 17, 6, 115),
        BeaconStage("月影天街", AURORA, "A4 B4 B2 D2 D4 G4 G1|F1 D1 D2 D4 G4 G1", "B1v E2r C3x F3r",
            "phshhmps hpmpffeep sssmfphhsp rppemhhfhs frphmhsmes ppmerhphhsp", 17, 6, 128),
        BeaconStage("雪夜接力", AURORA, "A1 A2 C2 C4 E4 E1 G1 G3|G4 F4 E4 E1 G1 G3", "C1r F2x A3v F3x A4r",
            "ffpfmmpp hfephhsfsp rphhphemsf eefmspphssr hpffsssmrs hffmephmphs", 16, 6, 132),
        BeaconStage("长桥星雨", AURORA, "D1 A1 A3 C3 C2 E2 E4 G4|G1 F1 F2 E2 E4 G4", "B2x D3r G3v C4x",
            "shphmrphp pemmpffphs mmhsrrhppf mpsfehepssh hhesrpmmmsp rehhhhsmmmmh", 16, 6, 133),
        BeaconStage("星云漩涡", AURORA, "D4 A4 A1 C1 C3 E3 E1 G1 G4", "D1r B3x F3v",
            "hmphepsph mpfehrmfss fmmspsrehsh hhphrhhhmmf rrhfmheepsps hmfbshhmsr", 16, 6, 192),
        BeaconStage("永昼之灯", AURORA, "A1 C1 C3 E3 E1 G1 G4|A4 C4 C3 E3 E1 G1 G4", "D1x B2r F2x A3v D4r",
            "smhhfehpp hhmpfrhssps rphmhmfssme pfrephfhmpsp mphhsrhehmpmf hmbhfrehmsbp", 15, 6, 143),
        BeaconStage("无伤巡航", SHORE, "A4 B4 B1 D1 D3 F3 F1 G1", "A2v E2x G2r G3v C4x",
            "sshhpp fphhhms ppemshfps prhheffmp phbhsfpp", 19, 6, 113, hearts = 1, bonus = true),
        BeaconStage("九夜守望", AURORA, "G1 F1 F3 D3 D1 B1 B3 A3|G4 E4 E3 D3 D1 B1 B3 A3", "A1r E1x A2v C3x G3r",
            "pshmhpss hhpsfspep mpsphmshes rppmfhehsp fshmfpmhhss hbhfmsmpesh phmhfhremrss rhhhehffmrhsp mhrbhhrbfemp", 17, 6, 146, bonus = true)
    )
}
