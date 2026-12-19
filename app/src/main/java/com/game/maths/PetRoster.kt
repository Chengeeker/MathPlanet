package com.game.maths

import com.game.maths.PetFigure.*
import com.game.maths.PetGift.*
import com.game.maths.PetType.*

/** In this ring each element has one strength and one weakness. */
internal enum class PetType(val title: String) {
    TIDE("水"), CINDER("火"), GROVE("木"), CLIFF("岩"), STORM("雷"), BREEZE("风");

    val strongAgainst get() = entries[(ordinal + 1) % entries.size]
    val weakAgainst get() = entries[(ordinal + entries.size - 1) % entries.size]

    fun against(other: PetType) = when (other) {
        strongAgainst -> 1
        weakAgainst -> -1
        else -> 0
    }
}

internal enum class PetGift(val title: String, val detail: String) {
    BURST("流星冲", "额外造成 4 点伤害"),
    MEND("花蜜吻", "出击后恢复 8 点体力"),
    AEGIS("镜面盾", "本回合少受 8 点伤害"),
    BREAK("碎晶锤", "无视护甲，破甲时额外伤害 7 点"),
    DAZE("瞌睡歌", "让对手这一回合不能行动"),
    RALLY("同心舞", "下一招额外伤害 8 点，换宠也有效")
}

internal enum class PetFigure {
    HARE, DEER, PUP, FINCH, MOTH, DRAGON, SEAL, CRAB, TURTLE, OWL, CAT, BEAR
}

internal data class PetSpecies(
    val id: Int, val type: PetType, val gift: PetGift, val shape: PetFigure,
    val baby: String, val grown: String, val elder: String
) {
    val habitat get() = id / 6
    val rare get() = id % 6 == 5
    fun name(form: Int) = when (form) {
        0 -> baby
        1 -> grown
        else -> elder
    }
}

/** Stable IDs are also the order in the field guide. Append new families after these. */
internal object PetRoster {
    val all: List<PetSpecies> = buildList {
        fun pet(type: PetType, gift: PetGift, shape: PetFigure, a: String, b: String, c: String) {
            add(PetSpecies(size, type, gift, shape, a, b, c))
        }
        pet(GROVE, MEND, DEER, "芽角鹿", "苔枝鹿", "春雨麋王")
        pet(CINDER, BURST, PUP, "灯尾狸", "晚霞狸", "炽阳绒狸")
        pet(TIDE, AEGIS, SEAL, "水豆獭", "湖心獭", "蓝湾守卫")
        pet(BREEZE, DAZE, FINCH, "蒲绒雀", "麦穗雀", "乘风信使")
        pet(CLIFF, BREAK, TURTLE, "果壳龟", "土丘龟", "青苔巨岛")
        pet(STORM, RALLY, MOTH, "萤灯蛾", "虹翼蛾", "闪烁夜灯")

        pet(TIDE, RALLY, CRAB, "贝扣蟹", "旋潮蟹", "浪尖骑士")
        pet(CLIFF, AEGIS, BEAR, "沙团熊", "珊瑚熊", "礁石卫士")
        pet(STORM, BURST, HARE, "电绒兔", "雷纹兔", "晴空闪兔")
        pet(BREEZE, MEND, OWL, "帆羽枭", "浮云枭", "海风船长")
        pet(GROVE, DAZE, CAT, "海芽猫", "海葵猫", "睡莲岛主")
        pet(TIDE, BREAK, DRAGON, "小涟龙", "潮汐龙", "深海长歌")

        pet(CINDER, MEND, FINCH, "炭球雀", "赤羽雀", "朝阳火鸟")
        pet(CLIFF, BURST, CRAB, "红砾蟹", "琥珀蟹", "重钳领主")
        pet(CINDER, BREAK, CAT, "火斑猫", "闪焰猫", "落日猎手")
        pet(STORM, AEGIS, BEAR, "磁铁熊", "雷铠熊", "电弧堡垒")
        pet(BREEZE, RALLY, HARE, "暖风兔", "回旋兔", "风轮舞者")
        pet(GROVE, DAZE, MOTH, "火苗蝶", "灯花蝶", "焰心仙子")

        pet(CLIFF, MEND, DEER, "玉角鹿", "翡翠鹿", "晶洞贤者")
        pet(BREEZE, BREAK, PUP, "云尾狐", "风刃狐", "暴风游侠")
        pet(TIDE, DAZE, OWL, "滴答枭", "蓝晶枭", "月泉歌手")
        pet(GROVE, BURST, TURTLE, "刺果龟", "藤甲龟", "古林铁壁")
        pet(STORM, RALLY, SEAL, "磁环獭", "电流獭", "霹雳浪花")
        pet(CLIFF, AEGIS, DRAGON, "碎石龙", "尖晶龙", "万岩之翼")

        pet(STORM, DAZE, OWL, "雷豆枭", "弧光枭", "雷云乐师")
        pet(TIDE, MEND, HARE, "雨点兔", "虹桥兔", "彩雨精灵")
        pet(CINDER, AEGIS, DEER, "星角鹿", "火炬鹿", "赤晶飞鹿")
        pet(GROVE, RALLY, BEAR, "绿绒熊", "树洞熊", "万木领唱")
        pet(BREEZE, BURST, MOTH, "云斑蛾", "彩绸蛾", "天光织梦")
        pet(STORM, BREAK, CAT, "雷爪猫", "闪电猫", "穿云侠客")

        pet(BREEZE, AEGIS, TURTLE, "飞叶龟", "浮空龟", "云海方舟")
        pet(CINDER, RALLY, CRAB, "星灯蟹", "焰轮蟹", "赤砂鼓手")
        pet(TIDE, BURST, PUP, "白浪狐", "霜尾狐", "踏浪灵狐")
        pet(STORM, MEND, FINCH, "铃光雀", "彩电雀", "长空晨星")
        pet(GROVE, BREAK, SEAL, "苇叶獭", "苍竹獭", "青叶船长")
        pet(BREEZE, DAZE, DRAGON, "软云龙", "星云龙", "银河巡游")
    }
    val starters = setOf(0, 1, 2)
    fun form(experience: Int) = when {
        experience >= 8 -> 2
        experience >= 3 -> 1
        else -> 0
    }
}

internal enum class PetRoute(val goal: String) {
    FORK("走过任一岔路，过星门，挑战首领"),
    TWINS("拿齐剑印和盾印，过星门，挑战首领"),
    VEIL("过星门揭开首领迷雾，建议先拿两枚印记"),
    RARE("通过两条岔路、星门和隐巢，挑战首领")
}

internal data class PetTrail(
    val name: String,
    val biome: Int,
    val route: PetRoute,
    val residents: List<Int>,
    val bonus: Boolean = false
) {
    val region get() = regions[biome]
    val weather get() = rules[biome]

    companion object {
        val regions = listOf("绒叶林", "珊瑚湾", "熔光山", "水晶谷", "雷鸣塔", "云中王国")
        private val rules = listOf(
            "森林里没有特殊天气。",
            "潮汐 · 每逢第 3 回合，出招时我方恢复 3 点。",
            "热浪 · 每逢第 3 回合，双方多打 3 点。",
            "晶壳 · 对手第一回合有 5 点护甲，不叠加。",
            "电雨 · 每逢第 3 回合，出招返还 2 点能量。",
            "顺风 · 单数回合轻击、双数回合反击多打 3 点。"
        )
        private val routes = listOf(
            listOf("小鹿的邀请", "林间双桥", "雾中的歌声", "萤火花园"),
            listOf("风帆小港", "漂流木栈道", "珊瑚迷航", "潮汐之眼"),
            listOf("琥珀洞口", "熔岩双瀑", "烟火密道", "火山花海"),
            listOf("玉石阶梯", "回声双峰", "月光石室", "闪耀龙穴"),
            listOf("风铃草坡", "闪电铁轨", "雨后虹桥", "雷霆之巅"),
            listOf("云鲸码头", "星灯长廊", "极光之境", "银河王座")
        )
        // Each habitat has five common families and one hidden in the den.
        private val localOrder = listOf(
            listOf(3, 4, 0, 5, 1),
            listOf(1, 0, 2, 5, 4),
            listOf(4, 2, 1, 5, 3),
            listOf(0, 3, 4, 5, 2)
        )
        val story = routes.flatMapIndexed { biome, titles ->
            titles.mapIndexed { chapter, title ->
                PetTrail(title, biome, PetRoute.entries[chapter], localOrder[chapter].map { biome * 6 + it })
            }
        }
        const val RANDOM = 25
        fun at(stage: Int, seed: Long): PetTrail {
            require(stage in 1..RANDOM)
            if (stage < RANDOM) return story[stage - 1]
            val rng = BattleRandom(seed)
            val pool = PetRoster.all.filter { !it.rare }.shuffled(rng)
            val den = PetRoster.all.filter { it.rare }.random(rng)
            val route = PetRoute.entries.random(rng)
            return PetTrail("星光漫游", den.habitat, route,
                listOf(pool[0].id, pool[1].id, pool[2].id, den.id, pool[3].id), bonus = true)
        }
    }
}
