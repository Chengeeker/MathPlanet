package com.game.maths

internal enum class TribeUnit(val title: String, val skill: String) {
    SHIELD("盾卫", "排在最前时，战力再加 2"),
    ARCHER("弓手", "排在盾卫身后，战力再加 2"),
    RAM("锤匠", "攻岛时，战力再加 2"),
    RIDER("鹰骑", "守岛时，战力再加 2")
}

internal enum class TribeFoe(val title: String, val counter: TribeUnit) {
    CLAW("大钳蟹", TribeUnit.SHIELD),
    KITE("海鸥", TribeUnit.ARCHER),
    SHELL("硬壳龟", TribeUnit.RAM),
    INK("章鱼", TribeUnit.RIDER)
}

internal enum class TribeCoast(val title: String) {
    NORTH("北岸"), MID("中湾"), SOUTH("南港")
}

internal data class TribeEnemy(val foe: TribeFoe, val hp: Int)
internal data class TribeWave(val defending: Boolean, val targets: List<TribeEnemy?>, val chief: Boolean) {
    val name get() = (if (defending) "守岛" else "攻岛") + if (chief) " · 首领" else ""
    val busiest get() = targets.count { it != null }

    init {
        require(targets.size == TribeCoast.entries.size && busiest > 0)
        // Any mission can be entered with an empty settlement in the open developer build.
        require(targets.all { it == null || it.hp in 1..21 })
    }
}

internal data class TribeVoyage(
    val title: String,
    val area: Int,
    val waves: List<TribeWave>,
    val builder: Boolean = false
) {
    val region get() = regions[area]
    val goal get() = if (builder) "建好 1 座建筑（议事厅不算），派兵守住北岸" else
        waves.joinToString("、") { (if (it.defending) "守" else "攻") + "${it.busiest}路" } +
            if (waves.last().chief) "，迎战首领" else ""
    // Pool the budget across all stations, not one rounded allowance per coast.
    // With four ranks and full shore support, even the least favorable counter
    // supplies 10 + 8 power. Never require fewer flags than that safe route needs.
    val thrifty: Int = waves.flatMap { it.targets.filterNotNull() }.let { targets ->
        maxOf((targets.sumOf { it.hp } + 9) / 10, targets.sumOf { (it.hp + 17) / 18 })
    }

    companion object {
        const val SURPRISE = 21
        val regions = listOf("青帆海岸", "薄荷群岛", "金砂海峡", "北风群岛", "星落海域")

        private fun crab(hp: Int) = TribeEnemy(TribeFoe.CLAW, hp)
        private fun gull(hp: Int) = TribeEnemy(TribeFoe.KITE, hp)
        private fun turtle(hp: Int) = TribeEnemy(TribeFoe.SHELL, hp)
        private fun squid(hp: Int) = TribeEnemy(TribeFoe.INK, hp)
        private fun guard(north: TribeEnemy?, mid: TribeEnemy?, south: TribeEnemy?, chief: Boolean = false) =
            TribeWave(true, listOf(north, mid, south), chief)
        private fun raid(north: TribeEnemy?, mid: TribeEnemy?, south: TribeEnemy?, chief: Boolean = false) =
            TribeWave(false, listOf(north, mid, south), chief)

        val campaign = listOf(
            TribeVoyage("第一面旗", 0, listOf(guard(crab(8), null, null)), builder = true),
            TribeVoyage("穿过浅滩", 0, listOf(raid(null, gull(7), crab(8)))),
            TribeVoyage("礁石来客", 0, listOf(guard(turtle(9), null, squid(9)), raid(null, turtle(12), null))),
            TribeVoyage("铁钳湾", 0, listOf(guard(gull(9), crab(10), null),
                raid(null, crab(16), squid(8), chief = true))),

            TribeVoyage("种子码头", 1, listOf(raid(squid(10), turtle(13), null), guard(null, gull(11), crab(9)))),
            TribeVoyage("守望灯船", 1, listOf(guard(gull(8), gull(12), gull(8)), guard(squid(13), null, turtle(10)))),
            TribeVoyage("三条航线", 1, listOf(raid(crab(10), turtle(13), squid(9)), raid(gull(13), null, gull(12)))),
            TribeVoyage("乌云船长", 1, listOf(raid(null, turtle(12), squid(13)),
                guard(gull(18), crab(10), squid(12), chief = true))),

            TribeVoyage("沙洲冲浪", 2, listOf(guard(squid(11), null, crab(14)), raid(turtle(15), gull(14), turtle(12)))),
            TribeVoyage("风车码头", 2, listOf(raid(gull(13), null, gull(12)), guard(null, turtle(13), squid(14)),
                raid(crab(15), crab(12), null))),
            TribeVoyage("逆风前行", 2, listOf(guard(crab(11), squid(15), gull(14)),
                raid(squid(14), gull(16), crab(13)))),
            TribeVoyage("金甲巨岩", 2, listOf(guard(turtle(13), null, turtle(14)), raid(crab(15), gull(12), null),
                raid(null, turtle(20), squid(14), chief = true))),

            TribeVoyage("浮冰突袭", 3, listOf(guard(turtle(16), squid(14), turtle(16)), guard(gull(16), crab(16), gull(15)))),
            TribeVoyage("海豹航道", 3, listOf(raid(null, squid(17), gull(14)), guard(crab(15), squid(14), null),
                raid(turtle(17), null, crab(15)))),
            TribeVoyage("雪松防线", 3, listOf(guard(gull(16), null, squid(16)), guard(crab(17), gull(16), null),
                raid(squid(16), turtle(17), gull(17)))),
            TribeVoyage("墨海旋涡", 3, listOf(raid(squid(16), crab(16), turtle(17)), guard(gull(15), null, squid(18)),
                guard(crab(16), turtle(17), squid(21), chief = true))),

            TribeVoyage("流光航线", 4, listOf(raid(gull(18), squid(16), gull(18)), raid(crab(17), squid(18), turtle(19)))),
            TribeVoyage("陨星停泊地", 4, listOf(guard(crab(18), gull(18), turtle(17)), raid(turtle(19), null, turtle(18)),
                guard(squid(18), gull(17), crab(19)))),
            TribeVoyage("长夜归航", 4, listOf(raid(gull(19), turtle(18), squid(17)), guard(squid(19), crab(19), gull(18)),
                guard(crab(19), squid(19), turtle(20)))),
            TribeVoyage("群星之冠", 4, listOf(guard(turtle(19), squid(20), crab(19)), raid(gull(20), crab(20), turtle(19)),
                raid(crab(21), gull(21), squid(21), chief = true)))
        )

        fun at(stage: Int, seed: Long): TribeVoyage {
            require(stage in 1..SURPRISE)
            if (stage < SURPRISE) return campaign[stage - 1]
            val random = BattleRandom(seed)
            val area = random.nextInt(regions.size)
            val waves = List(3) { index ->
                val empty = if (index == 2) -1 else random.nextInt(3)
                val targets = List(3) { lane ->
                    if (lane == empty) null else TribeEnemy(TribeFoe.entries.random(random),
                        random.nextInt(7 + index * 2, 18 + index * 2))
                }
                TribeWave(index % 2 == area % 2, targets, index == 2)
            }
            return TribeVoyage("漂流瓶委托", area, waves)
        }
    }
}
