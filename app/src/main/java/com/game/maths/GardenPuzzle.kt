package com.game.maths

import com.game.maths.DefensePlant.*
import com.game.maths.ZombieKind.*
import kotlin.math.abs
import kotlin.random.Random

internal class GardenPuzzle(private val level: GardenLevel, private val random: Random) {
    private val reverse = level.task == GardenTask.BREACH
    private var pattern = 1
    val captured = mutableSetOf<Int>()
    var budget = 0
        private set
    private fun killsFor(layout: Int) = when (layout) { 1, 2 -> 4; 3, 4, 5 -> 6; else -> 7 }
    private fun answersFor(layout: Int) = if (layout < 3) 5 else 8
    val killGoal get() = killsFor(pattern)
    val answerGoal get() = answersFor(pattern)
    fun killGoal(completed: Int) = killsFor(patternFor(completed))
    fun answerGoal(completed: Int) = answersFor(patternFor(completed))

    // During intermission the current layout and its remaining sun still
    // belong to the finished board. Only start() applies the next allowance.
    fun save(out: BattleWriter) = with(out) {
        writeInt(pattern)
        writeInt(budget)
        items(captured) { writeInt(it) }
    }

    fun restore(input: BattleReader) = with(input) {
        pattern = readInt()
        budget = readInt()
        captured.clear()
        captured.addAll(items { readInt() })
        require(pattern in 1..9 && budget >= 0 && captured.all { it in 0..4 })
    }

    // Keep each late layout's defenders, cards and starting sun together. The first
    // seven boards are 3…9 as before, then cycle the three advanced layouts.
    fun patternFor(completed: Int) = when {
        !level.endless -> (level.number - 1) % 10 + 1
        completed < 4 -> completed + 3
        else -> 7 + (completed - 4) % 3
    }

    fun carry(completed: Int) = if (level.endless && completed > 0) budget.coerceAtMost(200) else 0
    fun allowance(completed: Int) = when (patternFor(completed)) {
        1 -> 300
        2, 3, 4, 5 -> 425
        6 -> 650
        else -> 550
    }
    fun nextBudget(completed: Int) = allowance(completed) + carry(completed)

    // During endless intermissions the board still belongs to the previous stage.
    // Preview the upcoming set without consuming any of the shuffle's random numbers.
    fun previewCards(stage: Int): List<SupplyCard> {
        val next = patternFor(stage)
        if (reverse) return raidCards(next, 0L)
        val plants = vaseStarters(next) + (0..4).flatMap { vaseRewards(next, it) }
        return plants.distinct().map { SupplyCard(it, 0L) }
    }

    fun start(game: DefenseEngine, stage: Int) {
        pattern = patternFor(stage)
        captured.clear()
        if (reverse) prepareRaid(game, stage) else prepareVases(game, stage)
    }

    private fun vaseAid(pattern: Int) = when (pattern) {
        2 -> SPLITPEA
        5 -> MAGNET
        6, 8, 9 -> CHERRY
        7 -> TALLNUT
        else -> DOUBLE
    }

    private fun vaseStarters(pattern: Int) = listOf(PLANTERN, vaseAid(pattern), DOUBLE)

    private fun vaseRewards(pattern: Int, row: Int) = buildList {
        add(if (pattern == 5) FUME else if (pattern == 2) SPLITPEA else DOUBLE)
        add(SQUASH)
        add(vaseAid(pattern))
        if (pattern >= 3) add(if (pattern == 7) SNOW else WALL)
        if (pattern >= 6) add(if (row == 2) CHERRY else DOUBLE)
    }

    private fun vaseEnemies(pattern: Int, stage: Int, row: Int) = buildList {
        add(when (pattern) {
            2 -> if (row % 2 == 0) DRIFTER else NEWSPAPER
            3 -> if (row == 2) DANCER else SHELL
            4 -> if (row % 2 == 0) JACK else DRIFTER
            5 -> if (row % 2 == 0) HEAVY else SCREEN
            6 -> if (row == 2) GIANT else SHELL
            7 -> ZombieKind.POGO
            8 -> JACK
            9 -> listOf(HEAVY, ZombieKind.POGO, GIANT, JACK, SCREEN)[row]
            else -> DRIFTER
        })
        if (pattern >= 3) add(if (pattern == 8 && row % 2 == 0) JACK else DRIFTER)
        if (level.endless && stage >= 4) add(if (row == stage % 5) GIANT else SHELL)
    }

    fun vaseCount(completed: Int): Int {
        val next = patternFor(completed)
        return (0..4).sumOf { vaseRewards(next, it).size + vaseEnemies(next, completed, it).size }
    }

    private fun prepareVases(game: DefenseEngine, stage: Int) {
        val battle = checkNotNull(game.special)
        for (row in 0..4) {
            val rewards = vaseRewards(pattern, row)
            val foes = vaseEnemies(pattern, stage, row)
            val slots = (9 - rewards.size - foes.size..8).shuffled(random).toMutableList()
            if (pattern == 2) slots[0] = 3
            for (foe in foes) battle.vases += StarVase(row, slots.removeAt(0), null, false, foe)
            for ((index, card) in rewards.withIndex()) {
                battle.vases += StarVase(row, slots[index], card, index == 0 || pattern == 1 && index == 1)
            }
        }
        vaseStarters(pattern).forEach { battle.cards += SupplyCard(it, game.elapsedMs) }
    }

    fun replenish(game: DefenseEngine) {
        if (reverse) return
        val battle = game.special!!
        if (battle.cards.none { it.plant.damage > 0 }) {
            battle.cards.add(0, SupplyCard(DOUBLE, game.elapsedMs))
        }
        if (battle.vases.isEmpty() && battle.cards.none { !it.unlocked } && game.garden!!.answersLeft(game) > 0)
            battle.cards.add(0, SupplyCard(SQUASH, game.elapsedMs))
    }

    fun chain(game: DefenseEngine, row: Int, col: Int) {
        if (pattern != 4 && pattern != 8 && pattern != 9) return
        val battle = game.special!!
        battle.vases.filter { abs(it.row - row) <= 1 && abs(it.col - col) <= 1 }
            .forEach { battle.reveal(game, it) }
    }

    private fun prepareRaid(game: DefenseEngine, stage: Int) {
        game.mowerRows.clear()
        budget = nextBudget(stage)
        val order = (0..4).shuffled(random)
        for ((index, row) in order.withIndex()) {
            fun place(plant: DefensePlant, col: Int) {
                game.plants += DefensePlantUnit(plant, row, col, armed = true, awake = true)
            }
            place(SUN, if (index < 2) 4 else 1)
            when {
                index < 2 -> place(PEA, 1)
                // A pole runner jumping the nut needs to reach the repeater after landing.
                index == 4 && pattern == 8 -> place(DOUBLE, 3)
                index == 4 && pattern == 9 -> place(DOUBLE, 2)
                else -> place(PEA, 2)
            }
            when (pattern) {
                1 -> if (index == 4) place(WALL, 4)
                2 -> place(if (index % 2 == 0) MINE else WALL, 5)
                3 -> { place(WALL, 3); place(SPIKEWEED, 5) }
                4 -> place(if (index == 4) TALLNUT else WALL, 5)
                5 -> if (index % 2 == 0) place(CACTUS, 3) else place(TALLNUT, 5)
                6 -> { place(TALLNUT, 5); place(SNOW, 3) }
                7 -> { place(PUFF, 3); if (index == 4) place(SNOW, 4) }
                8 -> place(listOf(PUFF, WALL, MINE, PUFF, WALL)[index], 5)
                else -> {
                    place(listOf(WALL, MINE, TALLNUT, MINE, WALL)[index], 5)
                    place(if (index % 2 == 0) CACTUS else SNOW, 3)
                }
            }
        }
        game.special!!.cards += raidCards(pattern, game.elapsedMs)
    }

    private fun raidCards(pattern: Int, time: Long): List<SupplyCard> {
        val allies = when (pattern) {
            1 -> listOf(SHELL, HEAVY)
            2 -> listOf(VAULT, SHELL)
            3 -> listOf(DIGGER, HEAVY)
            4 -> listOf(LADDER, VAULT, HEAVY)
            5 -> listOf(BALLOON, HEAVY)
            6 -> listOf(GIANT, FOOTBALL)
            7 -> listOf(DANCER, SHELL, HEAVY)
            8 -> listOf(VAULT, HEAVY)
            else -> listOf(VAULT, LADDER, BALLOON, GIANT, HEAVY)
        }
        return (listOf(DRIFTER) + allies).map { kind ->
            val price = when (kind) {
                DRIFTER -> 50
                SHELL -> 75
                VAULT, BALLOON -> 100
                LADDER, HEAVY, DIGGER -> 125
                GIANT -> 200
                else -> 150
            }
            SupplyCard(PEA, time, attacker = kind, price = price)
        }
    }

    fun deploy(game: DefenseEngine, card: SupplyCard, row: Int, col: Int): String {
        val kind = card.attacker ?: return "先选择出发队员"
        if (row in captured) return "这一行的星星已拿到"
        if (col < 6) return "点右侧三列蓝区出发"
        game.sunShortage(card)?.let { return it }
        budget -= card.price
        game.specialEnemy(kind, row, col + .5f)
        game.noteSunChange(row, col, -card.price, "派出${kind.title}")
        game.spendCard(card)
        return "已派出${kind.title}"
    }

    fun eaten(game: DefenseEngine, plant: DefensePlantUnit) {
        if (plant.type != SUN) return
        budget += 125
        game.noteSunChange(plant.row, plant.col, 125, "吃掉向日葵")
    }

    fun stranded(game: DefenseEngine) = game.special!!.cards.none { it.price <= budget }
}
