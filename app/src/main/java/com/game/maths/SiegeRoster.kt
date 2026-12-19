package com.game.maths

/** All times are in 50 ms ticks. Road coordinates are independent of screen width.
 * The friendly and rival lighthouses stand at 0 and 1200 on both roads. */
internal enum class SiegeCard(
    val key: Char, val title: String, val tag: String, val unlock: Int,
    val energy: Int, val cooldown: Int,
    val hp: Int, val power: Int, val period: Int, val reach: Int, val pace: Int,
    val detail: String
) {
    HOUND('h', "轮滑犬", "突进", 1, 2, 34, 48, 10, 17, 82, 8,
        "速度快。每次滑行满 250 距离，下一击多打 13 点。适合突袭空路。"),
    GUARD('g', "炉甲卫", "重甲", 1, 3, 50, 116, 11, 21, 86, 4,
        "披着熔炉护甲，每次受击少掉 3 点生命。放在射手前面挡住进攻。"),
    BOW('b', "羽弩手", "远射", 1, 3, 49, 49, 15, 20, 248, 5,
        "射程远，能攻击空中目标。让队友走在前面，可以多射几箭。"),
    PACK('p', "铃铛队", "三人", 1, 3, 60, 23, 7, 18, 70, 6,
        "召唤 3 位小队员，善于围攻单体。遇到范围攻击时要分批派出。"),
    METEOR('m', "陨火", "群伤", 1, 4, 114, 0, 43, 0, 170, 0,
        "点有敌人的格子，击中附近所有对手，造成 43 点伤害。无法直接炸塔。"),
    MORTAR('f', "南瓜炮", "爆破", 3, 4, 64, 64, 23, 30, 214, 4,
        "直击一个目标，周围敌人受到六成伤害。能拦截空中目标和成群队员。"),
    RAM('r', "铁犀车", "攻城", 5, 5, 105, 142, 29, 26, 85, 5,
        "穿过对手，直奔敌塔。不会攻击路上的敌人，需要伙伴掩护。"),
    FROST('i', "雪灯灵", "减速", 7, 3, 48, 55, 11, 21, 198, 5,
        "命中对手后令其移动变慢 2 秒。能攻击空中目标，适合拖住攻城车。"),
    MEDIC('d', "鼓乐医", "回复", 8, 3, 58, 53, 9, 22, 172, 5,
        "每次出手给身边受伤最重的同路伙伴回复 10 点生命。也能攻击空中目标。"),
    GUST('w', "回旋风", "击退", 9, 3, 108, 0, 10, 0, 176, 0,
        "同路范围伤害 10 点，击退并定住敌人 1 秒。首领只后退一小段。"),
    WARD('s', "星光盾", "护盾", 11, 2, 110, 0, 0, 0, 188, 0,
        "点友军所在格，让范围内同路伙伴在 4 秒内减伤一半。不会保护塔。"),
    GLIDER('a', "云翼艇", "飞行", 13, 4, 80, 63, 16, 20, 178, 6,
        "飞在空中，只会被远程队员、塔和法术击中。可以攻击地面和空中。"),
    BLADE('l', "旋刃獾", "横扫", 15, 4, 66, 94, 16, 21, 104, 5,
        "近战时挥动双刃，攻击范围内的全部地面目标。"),
    ROLLER('x', "巨轮将军", "震地", 0, 0, 0, 225, 22, 24, 113, 4,
        "首领。震击所有靠近的地面队员。远射和飞行可以避开震地。"),
    BARGE('y', "鲸鼓船长", "潮歌", 0, 0, 0, 224, 19, 26, 195, 4,
        "首领。攻击时给同路附近的所有伙伴回复 12 点生命，能对空。"),
    FLAGSHIP('z', "雷云舰长", "雷暴", 0, 0, 0, 208, 26, 28, 223, 4,
        "飞行首领，雷暴也会击中目标周围的队员。多带远射，注意保持距离。");

    val boss get() = unlock == 0
    val spell get() = hp == 0
    val flying get() = this == GLIDER || this == FLAGSHIP
    val antiair get() = !spell && reach >= 160
    val amount get() = if (this == PACK) 3 else 1
    val summary get() = when {
        boss -> "首领 · $tag"
        spell -> "法术 · $tag"
        antiair -> "对空 · $tag"
        else -> "地面 · $tag"
    }
}

internal enum class SiegeField(val title: String, val tip: String) {
    LAWN("青石路", "两路共用一座塔，塔先打最近的对手。"),
    BREEZE("顺风路", "上路双方行进加快三成，下路速度正常。"),
    ARMOUR("晶石桥", "桥中央的晶石让双方受到的每次伤害减少 3 点。"),
    SLOW("浅水湾", "下路经过中央浅滩时，地面队员会减速。"),
    RUSH("鼓点街", "下路双方出手更快，上路节奏正常。"),
    BOUNTY("星雨岛", "答题机会补充更快，对手也会密集出兵。")
}

internal data class SiegeRoute(
    val name: String, val field: SiegeField, val tip: String, val integrity: Int,
    val seconds: Int, val interval: Int, val suggested: List<SiegeCard>,
    val opening: List<SiegeCard>, val region: String, val bonus: Boolean
) {
    val mapEntry = OrbitStage(name, "${field.title} · ${seconds}秒。$tip", region, bonus)
    val answerPeriod get() = if (field == SiegeField.BOUNTY) 100 else 145
}

internal fun siegeCards(key: String): List<SiegeCard> =
    key.map { char -> SiegeCard.entries.single { it.key == char } }

internal object SiegeRoutes {
    /** An in-progress v1 battle keeps its towers, script and wave interval on every resume.
     * The stage number, deck keys, answer economy and collection are shared across both rulesets. */
    fun forSave(stage: Int, version: Int): SiegeRoute {
        val current = all[stage - 1]
        if (version != 1) return current
        return when (stage) {
            1 -> current.copy(integrity = 260, opening = siegeCards("hhghbh"))
            2 -> current.copy(integrity = 330, opening = siegeCards("hphgbh"))
            3 -> current.copy(integrity = 375, opening = siegeCards("ppbgph"))
            4 -> current.copy(integrity = 415, opening = siegeCards("gbghbp"))
            5 -> current.copy(integrity = 460, opening = siegeCards("rbphgr"))
            6 -> current.copy(opening = siegeCards("xhpbgfr"))
            7 -> current.copy(integrity = 510, opening = siegeCards("hrbgip"))
            10 -> current.copy(opening = siegeCards("pfhgdb"))
            19 -> current.copy(interval = 90)
            20 -> current.copy(interval = 109)
            else -> current
        }
    }

    val all = buildList<SiegeRoute> {
        fun stage(name: String, field: SiegeField, tip: String, life: Int, seconds: Int,
                  gap: Int, deck: String, enemies: String) {
            val region = when (size) {
                in 0..5 -> "青石港"
                in 6..11 -> "潮汐桥"
                in 12..17 -> "高空城"
                else -> "特别挑战"
            }
            add(SiegeRoute(name, field, tip, life, seconds, gap, siegeCards(deck), siegeCards(enemies),
                region, size >= 18))
        }
        stage("灯塔第一课", SiegeField.LAWN, "先答题，再选队员点左边发兵。拆掉右塔，或倒计时结束时塔血领先。",
            395, 80, 172, "hgbpm", "hgbhhh")
        stage("空路突袭", SiegeField.BREEZE, "上路跑得快，防住第一波，再从空路冲锋。",
            420, 85, 164, "hgbpm", "hpgbhh")
        stage("三人小队", SiegeField.LAWN, "铃铛队成群来袭。试试新伙伴南瓜炮。",
            445, 90, 158, "hgbfm", "phbppg")
        stage("桥头堡", SiegeField.ARMOUR, "桥上受伤更轻，用护卫挡在羽弩手前面。",
            465, 90, 153, "hgbpf", "ggbhbp")
        stage("犀车演练", SiegeField.LAWN, "铁犀车只打塔，先用小队围攻它。",
            490, 95, 151, "pgbfr", "rgphbr")
        stage("巨轮滚滚", SiegeField.BREEZE, "巨轮将军能震地，站远一点再打。",
            500, 100, 150, "hgbfr", "xphhgbr")
        stage("冰灯迎客", SiegeField.SLOW, "浅滩会减慢下路地面队员，配合雪灯灵拖住快攻。",
            525, 100, 148, "hgibr", "gibgrh")
        stage("鲸鼓合奏", SiegeField.LAWN, "鼓乐医会治疗同路伙伴，先派炉甲卫吸引火力。",
            540, 100, 142, "pgbdr", "gdbpri")
        stage("逆风急救", SiegeField.SLOW, "回旋风能把贴塔的对手推开，给防守争取时间。",
            550, 100, 139, "pgirw", "rhgrbp")
        stage("下路鼓点", SiegeField.RUSH, "下路出手快，派远程队员守住鼓点街。",
            575, 100, 135, "hfbdr", "phfdgb")
        stage("护送铁犀", SiegeField.ARMOUR, "护盾只保护伙伴，等队员会合再施放。",
            595, 105, 132, "gfbrs", "bgrfpd")
        stage("潮歌来袭", SiegeField.SLOW, "鲸鼓船长会治疗附近同路伙伴，集中火力迎击。",
            620, 105, 130, "hgbfm", "yghrpdif")
        stage("云翼初航", SiegeField.BREEZE, "飞行队员不怕近战，别忘了带上远射。",
            630, 105, 132, "hgbar", "aghbpa")
        stage("天空卫队", SiegeField.LAWN, "对面有多艘飞行艇，轮流派出羽弩手和雪灯灵。",
            640, 105, 126, "gbiam", "aarbgip")
        stage("双刃旋风", SiegeField.RUSH, "旋刃獾擅长近战横扫，能挡住小队。",
            650, 110, 130, "glbfr", "plphfgr")
        stage("晶桥会战", SiegeField.ARMOUR, "布置前后排，也可换入星光盾保护过桥队员。",
            660, 110, 130, "lgbar", "grbfadi")
        stage("星雨争夺", SiegeField.BOUNTY, "机会每 5 秒补充一次，别让能量一直攒满。",
            680, 110, 94, "gfbri", "ahprbld")
        stage("雷云压境", SiegeField.BREEZE, "雷云舰长从空中来。远射要分开放，别挤在一起。",
            700, 115, 134, "gbifa", "zpbhlard")
        stage("双桥拉力赛", SiegeField.BOUNTY, "双路快攻，争夺两分钟。敌军会改变进攻方向。",
            755, 120, 100, "hlbar", "rhpalgbfa")
        stage("三将集结", SiegeField.BOUNTY, "三位首领轮番出击，保住我方灯塔。",
            810, 130, 116, "gbfia", "xphybzrlap")
    }
}
