package com.game.maths

import com.game.maths.DefensePlant.*
import com.game.maths.GardenTask.*
import com.game.maths.ZombieKind.*
import kotlin.random.Random

internal enum class GardenTool(val title: String, val charges: Int = 1) {
    SPIN("摇杆"), TRADE("交换", 2), ROTATE("旋转", 2), FEED("饲料", 2), BUY("添鱼"), CUP("奖杯")
}

internal data class GardenArrival(val at: Long, val row: Int, val enemy: ZombieKind)

/** A flag only advances once its actual enemies have left play. The clock is shared
 * with combat, but the schedule restarts at each flag, independent of adventure. */
internal class GardenRun(val level: GardenLevel, private val random: Random) {
    val task = level.task
    val puzzle = if (level.mode == GardenMode.PUZZLE) GardenPuzzle(level, random) else null
    val arcade = if (level.mode == GardenMode.MINI && level.rule !in
        listOf(DefenseRule.BOWLING, DefenseRule.TAP, DefenseRule.FINALE)) GardenArcade(level, random) else null
    val survival = task == HOLD
    val reserve = task == RESERVE
    val reverse = task == BREACH
    val sideBoard = reverse || task == AQUARIUM || task == SWAP || task == TWIST
    val canShovel get() = !sideBoard && (!reserve || planning)
    var planning = reserve
        private set
    var resting = false
        private set
    var completed = 0
        private set
    var kills = 0
        private set
    private var previousKills = 0
    private var previousAnswers = 0
    private var nextSun = 9_000L
    private var followUp: GardenArrival? = null
    private val arrivals = ArrayDeque<GardenArrival>()
    val multiFlag get() = survival || reserve
    // The battlefield header remains visible behind the result dialog.
    val nextFlag get() = (completed + 1).coerceAtMost(level.flags)
    val answerGoal get() = when {
        survival -> 3
        reserve -> if (completed == 0) 5 else 0
        task == VASES -> puzzle!!.answerGoal
        task == STARS -> 9
        else -> 8
    }
    val killGoal get() = when {
        task == VASES -> puzzle!!.killGoal
        task == REELS -> 5
        task == STARS -> 4
        multiFlag -> 2
        else -> 5
    }
    val nextEnemy get() = followUp ?: arrivals.firstOrNull()
    fun killsLeft() = (killGoal - (kills - previousKills)).coerceAtLeast(0)
    fun answersLeft(game: DefenseEngine) = (answerGoal - (game.answeredCorrectly - previousAnswers)).coerceAtLeast(0)
    fun defeated() { kills++ }

    fun start(game: DefenseEngine) {
        if (survival) {
            game.grantSun(150)
        } else {
            if (task != HAMMER) game.gravestones.clear()
            if (level.field.hasPool && task != AQUARIUM) {
                for (row in level.field.waterRows) for (col in 0..1)
                    game.plants += DefensePlantUnit(LILYPAD, row, col)
            }
            if (level.field.roof && task == GardenTask.POGO) {
                for (row in 0..4) game.plants += DefensePlantUnit(FLOWERPOT, row, 3)
            }
        }
        puzzle?.start(game, completed)
        arcade?.start(game)
        if (!planning) schedule(game)
    }

    private fun schedule(game: DefenseEngine) {
        if (puzzle != null || task == AQUARIUM || game.special?.customSupply == false) return
        val flagStart = game.elapsedMs
        val hard = survival && level.number > 5
        val rows = (0 until level.field.rowCount).shuffled(random)
        val land = rows.filterNot { it in level.field.waterRows }
        if (survival && completed < 3) {
            scheduleSurvivalOpening(flagStart, land, rows.filter { it in level.field.waterRows }, hard)
            return
        }
        val delay = if (multiFlag) 8_000L else 16_000L
        val count = when {
            multiFlag -> 4 + minOf(10, completed) + (if (hard) 2 else 0)
            task == COLUMN -> 23
            task == TINY -> 12
            else -> 10
        }
        val gap = when {
            multiFlag -> if (hard) 4_200L else 5_400L
            task == COLUMN -> 4_600L
            else -> 10_500L
        }
        for (i in 0 until count) {
            var row = rows[i % rows.size]
            val at = flagStart + delay + i * gap
            if (task == SLED && i % 3 != 2) row = land[(i / 3) % land.size]
            val water = row in level.field.waterRows
            val type = when {
                task == SLED && !water -> if (i % 3 == 0) ZAMBONI else BOBSLED
                task == GardenTask.POGO -> ZombieKind.POGO
                water -> when {
                    survival && completed >= 3 && i % 2 == 1 -> DOLPHIN
                    survival && completed >= 2 && i % 3 == 0 -> SNORKEL
                    else -> DUCK
                }
                multiFlag -> flagEnemy(i, count, hard)
                task == COLUMN && i >= 12 && i % 3 == 0 -> HEAVY
                task == COLUMN && i > 8 && i % 4 == 0 -> LADDER
                task == GRAFT_POOL && i % 3 == 2 -> SHELL
                task == TINY && i % 3 == 0 -> SHELL
                i > 3 && i % 3 == 1 -> SHELL
                i == count - 1 -> SIGNAL
                else -> DRIFTER
            }
            arrivals.addLast(GardenArrival(at, row, type))
            if (task == TINY || task == COLUMN && i % 3 == 2) {
                val other = rows[(i + 1) % rows.size]
                arrivals.addLast(GardenArrival(at + 900L, other, if (other in level.field.waterRows) DUCK else DRIFTER))
            }
        }
    }

    private fun scheduleSurvivalOpening(start: Long, land: List<Int>, water: List<Int>, hard: Boolean) {
        // Five sunflowers take at least 30s to plant. Allow time to collect sun and
        // recharge a shooter between the first lanes, even while answering a question.
        val first = start + if (completed == 0) 36_000L else 8_000L
        val walker = if (water.isEmpty()) DRIFTER else DUCK
        val (gap, enemies) = when (completed) {
            0 -> 12_000L to listOf(DRIFTER, DRIFTER, DRIFTER, walker)
            1 -> 9_000L to listOf(DRIFTER, walker, DRIFTER, walker, SHELL)
            else -> 6_000L to buildList {
                addAll(listOf(DRIFTER, walker, SHELL, DRIFTER, walker))
                add(if (level.field.night) NEWSPAPER else VAULT)
                if (hard) add(SIGNAL)
            }
        }
        var dry = 0
        var wet = 0
        for ((index, enemy) in enemies.withIndex()) {
            val row = if (enemy == DUCK) water[wet++] else land[dry++ % land.size]
            arrivals.addLast(GardenArrival(first + index * gap, row, enemy))
        }
    }

    private fun flagEnemy(i: Int, count: Int, hard: Boolean): ZombieKind {
        val tier = completed + if (hard) 1 else 0
        return when {
            i == 0 -> SIGNAL
            tier >= 6 && i == count - 1 -> GIANT
            tier >= 5 && i == 3 -> FOOTBALL
            tier >= 4 && i % 7 == 2 -> if (level.field.roof) CATAPULT else HEAVY
            tier >= 3 && i % 5 == 1 -> when {
                level.field.roof -> LADDER
                level.field.fog -> BALLOON
                level.field.night -> SCREEN
                level.field.hasPool -> if (reserve) SHELL else ZAMBONI
                else -> DANCER
            }
            tier >= 2 && i % 4 == 2 -> if (level.field.night) NEWSPAPER else VAULT
            tier >= 1 && i % 3 == 2 -> SHELL
            else -> DRIFTER
        }
    }

    fun launchRequirement(game: DefenseEngine): String? = when {
        !planning -> "已出击，守住阵地"
        game.question != null -> "先完成当前题目"
        answersLeft(game) > 0 -> "再答对 ${answersLeft(game)} 题才能出击"
        game.plants.none { it.type.damage > 0 } -> "先种至少一株攻击植物"
        else -> null
    }

    fun launch(game: DefenseEngine): Boolean {
        if (launchRequirement(game) != null) return false
        planning = false
        game.selected = null
        game.shovelMode = false
        game.special?.picked = null
        schedule(game)
        return true
    }

    fun resume(game: DefenseEngine) {
        if (!resting || game.finished) return
        resting = false
        if (puzzle != null) {
            game.clearPuzzleBoard()
            game.special?.start(game)
            puzzle.start(game, completed)
        } else schedule(game)
    }

    fun beforeCombat(game: DefenseEngine) {
        val now = game.elapsedMs
        if (survival && now >= nextSun) {
            game.gardenSun()
            nextSun = now + 9_000L
        }
        arcade?.step(game)
        val next = nextEnemy ?: return
        if (now < next.at) return
        if (followUp == null) arrivals.removeFirst() else followUp = null
        val unit = game.specialEnemy(next.arrivingType(game), next.row, 8.85f)
        if (task == TINY) {
            unit.health = (unit.health + 3) / 4
            unit.armor /= 4
        }
        if (level.endless && survival && completed >= 10) {
            unit.health += (unit.health * (completed - 9).coerceAtMost(45)) / 6
        }
        arcade?.onArrival(unit)
        unit.spawnHealth = unit.totalHealth
    }

    fun awaitingSunAnswer(game: DefenseEngine) = survival && !resting && !game.finished &&
        nextEnemy == null && game.zombies.isEmpty() && killsLeft() == 0 && answersLeft(game) > 0

    fun afterCombat(game: DefenseEngine) {
        if (game.finished) return
        if (game.special?.customSupply == false) {
            if (game.special?.won(game) == true) game.endGarden(true)
            return
        }
        if (reverse) {
            if (puzzle!!.captured.size == 5) advance(game)
            else if (game.zombies.isEmpty() && puzzle.stranded(game)) game.endGarden(false)
            return
        }
        if (task == AQUARIUM) {
            if (arcade!!.trophy || arcade.fish.isEmpty()) game.endGarden(arcade.trophy)
            return
        }
        if (task == SWAP || task == TWIST) {
            if (arcade!!.match!!.done && game.zombies.isEmpty()) advance(game)
            return
        }
        if (game.special?.vases?.isNotEmpty() == true || game.zombies.isNotEmpty() || arrivals.isNotEmpty()) return
        if (killsLeft() > 0 && followUp == null) {
            // Cleaners and escapes don't pay for the objective. Give a visible, recoverable target.
            val row = game.plants.firstOrNull { it.type.damage > 0 && it.awake && it.col < 7 }?.row ?: random.nextInt(level.field.rowCount)
            followUp = GardenArrival(game.elapsedMs + 8_000L, row,
                if (row in level.field.waterRows) DUCK else DRIFTER)
        }
        if (game.question == null && awaitingSunAnswer(game)) game.ensureManualSun()
        if (killsLeft() > 0 || answersLeft(game) > 0 || followUp != null) return
        if (task == STARS && arcade!!.lit(game) < arcade.starCells.size) return
        if (task == REELS && arcade!!.points < GardenArcade.POINT_GOAL) return
        advance(game)
    }

    private fun advance(game: DefenseEngine) {
        if (game.question != null) return
        completed++
        if (completed >= level.flags) {
            game.endGarden(true)
            return
        }
        previousKills = kills
        previousAnswers = game.answeredCorrectly
        game.selected = null
        game.cobTargeting = null
        game.shovelMode = false
        if (reserve) {
            game.special?.picked = null
            game.clearSunChanges()
            arcade!!.points += 300
            game.noteSunChange(-1, -1, 300, "整备补给")
            planning = true
        } else if (survival && level.number > 5 && completed % 2 != 0) schedule(game)
        else resting = true
    }

    fun promptRow(game: DefenseEngine): Int? =
        if (task == STEALTH || game.question != null || game.finished) null else followUp?.row

    private fun GardenArrival.arrivingType(game: DefenseEngine) =
        if (enemy == BOBSLED && game.iceTrails.keys.none { it.first == row }) DRIFTER else enemy

    fun warning(game: DefenseEngine): String? {
        val next = nextEnemy ?: return null
        if (next.at - game.elapsedMs > 8_000L) return null
        val seconds = secondsUntil(next.at, game.elapsedMs)
        if (task == STEALTH) return "${seconds}秒后来敌"
        val name = arcade?.nextGraft?.graftName() ?: next.arrivingType(game).title
        return "第${next.row + 1}行${seconds}秒后·$name"
    }

    private fun raidHint(game: DefenseEngine): String {
        val raid = puzzle!!
        val battle = game.special!!
        val selected = battle.picked
        val stranded = raid.stranded(game)
        val step = when {
            raid.captured.size == 5 -> "五行已夺星！"
            battle.cards.isEmpty() -> "没有可派的队员"
            stranded && game.zombies.isEmpty() ->
                "剩${raid.budget}阳光，最便宜的队员要${battle.cards.minOf { it.price }}"
            stranded -> if (game.plants.any { it.type == SUN })
                "等队员吃向日葵" else "还有队员在路上"
            selected != null -> game.sunShortage(selected) ?: "点蓝区，派出后还剩${raid.budget - selected.price}"
            battle.cards.any { it.unlocked && it.price <= raid.budget } -> "选僵尸，点右侧蓝格派出"
            else -> "点僵尸答题，答对后点蓝格派出"
        }
        return "夺星${raid.captured.size}/5 · $step"
    }

    private fun defenseHint(game: DefenseEngine): String {
        val missed = killsLeft()
        val answers = answersLeft(game)
        val battle = game.special
        followUp?.let {
            val row = if (task == STEALTH) "" else "第${it.row + 1}行"
            return "差${missed}次植物击倒 · $row${secondsUntil(it.at, game.elapsedMs)}秒后来敌"
        }
        val needStars = task == STARS && arcade!!.lit(game) < arcade.starCells.size
        val needPoints = task == REELS && arcade!!.points < GardenArcade.POINT_GOAL
        val next = nextEnemy
        if (next != null || game.zombies.isNotEmpty()) {
            val incoming = if (survival) "下一只" else "下一波"
            val danger = if (next == null) "还剩 ${game.zombies.size} 个敌人"
                else warning(game) ?: "$incoming${secondsUntil(next.at, game.elapsedMs)}秒后到"
            val progress = when {
                reserve -> "守住阵地"
                needStars || needPoints || task == RAIN && answers > 0 -> arcade!!.status(game)
                answers > 0 && battle != null && battle.cards.size >= 8 && battle.cards.all { it.unlocked } ->
                    "先用一张卡腾位置"
                answers == 0 && missed == 0 -> return danger
                answers == 0 -> "植物击倒${killGoal - missed}/$killGoal"
                missed == 0 -> "答对${answerGoal - answers}/$answerGoal"
                else -> "答${answerGoal - answers}/$answerGoal 击倒${killGoal - missed}/$killGoal"
            }
            return "$danger · $progress"
        }
        if (missed > 0) return "还差 ${missed} 次植物击倒"
        if (survival && answers > 0) return if (game.stars.none { !it.coin }) "等待阳光，还差 $answers 题"
            else "点阳光，再答对 ${answers} 题"
        if (needStars || needPoints) return arcade!!.status(game)
        if (answers > 0 && battle != null) {
            if (task == RAIN && battle.cards.none { !it.unlocked }) return "还差${answers}题 · ${arcade!!.status(game)}"
            return battle.answerHint(answers)
        }
        return "已清场！"
    }

    fun hint(game: DefenseEngine): String {
        if (game.won && multiFlag) return "已守住 $completed/${level.flags} 旗"
        if (resting) return if (survival) "已守住 $completed 旗" else "第 $completed 盘过关！"
        val prefix = when {
            level.endless -> "无尽·第$nextFlag${if (survival) "旗" else "盘"} · "
            multiFlag -> "第$nextFlag/${level.flags}旗 · "
            else -> ""
        }
        return prefix + when {
            game.question != null -> "先完成当前题目"
            planning -> launchRequirement(game) ?: "布阵就绪，点出击"
            reverse -> raidHint(game)
            task == VASES -> game.special!!.vaseHint(game)
            sideBoard -> arcade!!.status(game)
            game.special?.customSupply == false -> game.special!!.hint(game, "")
            else -> defenseHint(game)
        }
    }
}
