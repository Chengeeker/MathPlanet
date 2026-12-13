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
    private var flagStart = 0L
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
        flagStart = game.elapsedMs
        if (puzzle != null || task == AQUARIUM || game.special?.customSupply == false) return
        val hard = survival && level.number > 5
        val rows = (0 until level.field.rowCount).shuffled(random)
        val land = rows.filterNot { it in level.field.waterRows }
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
        val delay = when {
            survival && completed == 0 -> 24_000L
            multiFlag -> 8_000L
            else -> 16_000L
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

    fun launch(game: DefenseEngine): Boolean {
        if (!planning || game.question != null || game.plants.none { it.type.damage > 0 } ||
            answersLeft(game) > 0) return false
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
        val type = if (next.enemy == BOBSLED && game.iceTrails.keys.none { it.first == next.row }) DRIFTER else next.enemy
        val unit = game.specialEnemy(type, next.row, 8.85f)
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
        if (killsLeft() > 0 || answersLeft(game) > 0 || followUp != null) return
        if (task == STARS && arcade!!.lit(game) < arcade.starCells.size) return
        if (task == REELS && arcade!!.points < 500) return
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
            arcade!!.points += 300
            planning = true
        } else if (survival && level.number > 5 && completed % 2 != 0) schedule(game)
        else resting = true
    }

    fun warning(game: DefenseEngine): String? {
        val next = nextEnemy ?: return null
        if (next.at - game.elapsedMs > 8_000L) return null
        val name = arcade?.nextGraft?.graftName() ?: next.enemy.title
        return "第 ${next.row + 1} 行 · $name ${(next.at - game.elapsedMs + 999) / 1000} 秒"
    }

    fun hint(game: DefenseEngine): String {
        if (game.won && multiFlag) return "已守住 $completed/${level.flags} 旗"
        val flag = if (level.endless) "第 $nextFlag 旗" else "第 $nextFlag/${level.flags} 旗"
        val need = "还需击倒 ${killsLeft()} · 答对 ${answersLeft(game)}"
        val extra = warning(game)
        if (survival) return "$flag · $need" + (extra?.let { " · $it" } ?: "")
        if (planning) return "$flag · 预算 ${arcade!!.points} · 还需答对 ${answersLeft(game)} 题，布置火力后出击"
        if (reserve) return "$flag · 守住阵地 · " + (extra ?: need)
        if (reverse) return "第 $nextFlag 盘 · 预算 ${puzzle!!.budget} · 夺星 ${puzzle.captured.size}/5 · 点右侧蓝区"
        if (task == VASES) return "第 $nextFlag 盘 · 剩 ${game.special!!.vases.size} 个罐子 · $need" +
            (extra?.let { " · $it" } ?: "")
        if (arcade == null) return game.special!!.hint(game, "")
        val status = arcade.status(game)
        if (sideBoard) return status
        if (game.special!!.cards.let { it.size >= 8 && it.all { c -> c.unlocked } } && answersLeft(game) > 0)
            return "$need · 先用一张卡，腾出位置接新卡"
        return listOfNotNull(status.takeIf { it.isNotEmpty() }, need, extra).joinToString(" · ")
    }
}
