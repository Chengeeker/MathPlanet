package com.game.maths

/** A bond counts different teammates. Buying three bears is for promotion, not a new bond. */
internal enum class ChessClan(val label: String, val effect: String) {
    GROVE("林", "同族生命 +15"),
    SUN("焰", "同族攻击 +3"),
    TIDE("潮", "同族每拍回复 4 点"),
    SKY("风", "同族首击多打 12 点"),
    ROYAL("王", "首领独有")
}

internal enum class ChessBeast(
    val sigil: Char, val label: String, val clan: ChessClan,
    val cost: Int, val hp: Int, val attack: Int, val trick: String, val detail: String
) {
    BEAR('b', "苔苔熊", ChessClan.GROVE, 2, 60, 9, "厚甲", "每次挨打少受 4 点伤害，适合站前排。"),
    SQUIRREL('r', "松果鼠", ChessClan.GROVE, 2, 35, 12, "连发", "每两拍连射，额外打出一次半伤害。"),
    DEER('d', "芽角鹿", ChessClan.GROVE, 3, 37, 9, "治疗", "每拍给受伤最重的其他队友回复 9 点生命。"),
    BOAR('p', "炭炭猪", ChessClan.SUN, 2, 54, 10, "奋起", "生命降到一半或以下，伤害增加一半。"),
    FOX('f', "灯尾狐", ChessClan.SUN, 3, 39, 13, "火花", "溅射同一行的第二个目标，造成一半伤害。"),
    KITE('k', "火羽雀", ChessClan.SUN, 3, 38, 14, "突袭", "先找同一行的后排，有机会就直扑射手和治疗。"),
    CRAB('c', "贝壳蟹", ChessClan.TIDE, 2, 55, 10, "反震", "每次受击反弹 5 点伤害。反弹不会再触发反震。"),
    SEAL('s', "冰帽豹", ChessClan.TIDE, 2, 42, 11, "霜花", "让被击中的对手下一拍伤害减少三成。"),
    JELLY('j', "铃铛水母", ChessClan.TIDE, 3, 35, 12, "涌浪", "浪花溅到相邻行的一个对手，造成一半伤害。"),
    RAM('g', "云角羊", ChessClan.SKY, 2, 49, 11, "破甲", "无视减伤，还会对前排额外造成 4 点伤害。"),
    CAT('a', "星斑猫", ChessClan.SKY, 3, 38, 13, "追击", "总是找剩余生命最低的对手，优先收尾。"),
    BAT('t', "月翼蝠", ChessClan.SKY, 3, 39, 12, "汲取", "每次攻击回复 6 点生命，能坚持更久。"),
    GOLEM('o', "蜜糖岩王", ChessClan.ROYAL, 0, 145, 17, "重锤", "每三拍重击同一行的全部队员，分散站位。"),
    WHALE('w', "极光鲸后", ChessClan.ROYAL, 0, 174, 18, "潮汐", "每三拍打出全场半伤害，下一拍降低全队伤害。"),
    DRAGON('v', "风暴龙王", ChessClan.ROYAL, 0, 196, 20, "龙卷", "每三拍卷起后排全体。后排空了就改打前排。");

    val royal get() = clan == ChessClan.ROYAL
    fun healingBlocked(ground: ChessGround) = ground == ChessGround.ECLIPSE && (this == DEER || this == BAT)
}

internal data class ChessPiece(val beast: ChessBeast, val stars: Int = 1) {
    init { require(stars in 1..3 && (!beast.royal || stars == 1)) }
    val health get() = beast.hp * when (stars) { 2 -> 23; 3 -> 48; else -> 10 } / 10
    val power get() = beast.attack * when (stars) { 2 -> 18; 3 -> 31; else -> 10 } / 10
    val resale get() = (beast.cost - 1) * when (stars) { 2 -> 3; 3 -> 9; else -> 1 }
    val name get() = if (beast.royal) beast.label else "${stars}星${beast.label}"
}

internal enum class ChessCharm(val label: String, val effect: String) {
    BUCKLER("龟甲盾", "全队每次少受 2 点伤害"),
    SABRE("晨光刃", "全队攻击 +3"),
    APRON("果实甲", "全队生命 +16"),
    DEW("露珠壶", "全队每两拍回复 7 点"),
    LANCE("闪电矛", "全队首击多打 10 点"),
    ORB("猎星珠", "追打半血或更弱的目标时多打 8 点"),
    PURSE("幸运袋", "立即获得 5 金币，以后每轮第一次刷新免费")
}

internal enum class ChessGround(val label: String, val rule: String) {
    MEADOW("练兵坪", "通常先打同一行，先前排再后排"),
    VINES("藤蔓墙", "双方前排生命 +16"),
    EMBERS("火花台", "双方中间行攻击 +4"),
    BROOK("泉水湾", "双方上下两行每拍回复 3 点"),
    RIDGE("顺风崖", "双方后排首击多打 10 点"),
    ECLIPSE("无月夜", "双方都无法回复生命"),
    BELL("金钟阁", "双方每三拍攻击翻倍"),
    PRISM("流光塔", "每轮更换场地")
}

internal data class ChessRoute(
    val title: String, val field: ChessGround, val hint: String, val waves: List<List<ChessPiece?>>,
    val region: String, val bonus: Boolean
) {
    val mapEntry = OrbitStage(title, "${waves.size} 轮 · ${field.label}。$hint", region, bonus)
}

// Each pair is (back, front), from the top row down. Uppercase promotes a normal enemy.
// The same formation feeds the pre-fight preview, the simulation and the guide.
internal object ChessRoutes {
    private fun formation(symbols: String): List<ChessPiece?> {
        require(symbols.length == 6 && symbols.any { it != '.' })
        return symbols.map { rune ->
            if (rune == '.') null else ChessPiece(
                ChessBeast.entries.single { it.sigil == rune.lowercaseChar() },
                if (rune.isUpperCase()) 2 else 1
            )
        }
    }

    val all = buildList<ChessRoute> {
        fun route(name: String, field: ChessGround, tip: String, vararg waves: String) {
            val region = when (size) {
                in 0..5 -> "松果谷"
                in 6..11 -> "鲸歌湾"
                in 12..17 -> "逐风峰"
                else -> "特别挑战"
            }
            add(ChessRoute(name, field, tip, waves.map(::formation), region, size >= 18))
        }
        route("初入松果谷", ChessGround.MEADOW, "答对得金币，选动物在左边上阵，打赢对手。", "...r..", "...b.r")
        route("并肩的伙伴", ChessGround.MEADOW, "派两种林族动物上阵，给林族加生命。", "...p.r", ".rrp..", ".pdb.r")
        route("藤墙后的鹿", ChessGround.VINES, "挡住冲锋，派火羽雀直扑后排。", "..dr..", ".pdb..", ".rdb.P")
        route("火花擂台", ChessGround.EMBERS, "强化中路，让输出躲在护卫后面。", "...f.r", "r..pk.", ".pfb.K")
        route("三颗星的约定", ChessGround.VINES, "买第三只同类，点发亮的伙伴升星。", "...b.p", ".pfr..", ".pdb.F", "r.Bbdp")
        route("蜂蜜堡垒", ChessGround.MEADOW, "每第三拍有重锤，三行分开站。", ".r.p..", ".pdb..", "rf.P.r", "rp.o.B")
        route("潮池来客", ChessGround.BROOK, "冰帽豹压低伤害，集中输出突围。", ".r.s..", "s..c.r", ".pscBf", ".s.CjD")
        route("贝壳回声", ChessGround.VINES, "反震怕高伤害，试试升星再迎战。", ".c..r.", "sc.b..", ".c.rcK", "jc.CfP")
        route("浪尖水母", ChessGround.RIDGE, "保护后排，首击抢占先机。", "j..r..", "sc..rp", "j..csB", "jcsB.C")
        route("熄灯小径", ChessGround.ECLIPSE, "无法治疗，选护甲和输出。", ".c.p..", ".P.k..", "f.rb.C", "fk.BfK")
        route("空谷金钟", ChessGround.BELL, "撑到第三拍，合力重击。", "s..p..", "jc.k.r", "k..C.s", "fprC.S", ".BCF.R")
        route("极光鲸歌", ChessGround.BROOK, "第三拍鲸浪扫全场，带好治疗。", ".p.c..", ".frc.s", "d..P.j", ".cfcSs", "SC.w.J")
        route("追风小队", ChessGround.RIDGE, "云角羊破甲，星斑猫追打弱者。", ".g.t..", "ag..rc", ".p.Grj", "tgfA.P", ".gSBgR")
        route("满月蝠群", ChessGround.BROOK, "用追击集中攻击会回复的对手。", "t..r..", "t..gt.", "t..C.a", ".atCgT", "tAgG.T")
        route("冰焰交锋", ChessGround.EMBERS, "抢先削弱中路，保护后排输出。", ".p.s..", "fs.c..", ".kF.gb", "fcsG.P", ".kFpSC")
        route("静默的山峰", ChessGround.ECLIPSE, "火羽雀和星斑猫会绕开守卫。", "a..r..", "a..g.k", ".p.Kgg", "aPkG.c", ".GAP.K")
        route("暮钟审判", ChessGround.BELL, "首领再临，第三拍要格外小心。", ".b.g..", "f..ctr", "a..Bar", "dP.cAK", ".P.oGk", "RB.w.S")
        route("风暴王座", ChessGround.PRISM, "地形轮换。龙王每第三拍打全体后排。", ".g.p..", "r..csp", ".s.Gbk", "ap.gCT", ".Bt.GA", "SG.v.A")
        route("双王巡游", ChessGround.PRISM, "轮流挑战三位首领，最后迎战双王。", ".c.g..", "s..bpr", ".p.o.r", "T..w.B", "jG.v.A", ".o.KAw")
        route("动物冠军杯", ChessGround.PRISM, "八轮长赛，保留装备和星级，迎战三王。", ".p.c..", "ac..rp", ".g.F.d", ".tbgSa", "R..o.G", ".Gws.S", "Pk.v.A", ".oKwAv")
    }
}
