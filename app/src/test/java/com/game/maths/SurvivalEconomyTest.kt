package com.game.maths

import com.game.maths.DefensePlant.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

/** Play from an empty board with one legal deck. No free plants, sun or kills. */
class SurvivalEconomyTest {
    private val settings = GameSettings()
    private val pace = DefenseDifficulty.HARD // The field keeps moving during each four-second answer.

    @Test fun dayLawn() = play(1, 5)
    @Test fun hardLawn() = play(6, 10)
    @Test fun endlessPool() = play(11, 12)

    @Test fun laterFlagsAllowTimeForTheNextCounterAcrossRefits() {
        for (level in GardenLevels.all.filter { it.mode == GardenMode.SURVIVAL }) {
            val rows = (0 until level.field.rowCount).toList()
            var time = 0L
            var major: Long? = null
            for (flag in 1..minOf(50, level.flags)) {
                val wave = level.survivalArrivals(flag, time, rows, major)
                assertTrue(wave.size <= 12)
                assertTrue(wave.zipWithNext().all { (a, b) -> b.at - a.at >= PEA.rechargeMs })
                assertEquals(flag >= 8, wave.any { it.enemy == ZombieKind.GIANT })
                for (arrival in wave) {
                    val swimmer = arrival.enemy in listOf(ZombieKind.DUCK, ZombieKind.DOLPHIN, ZombieKind.SNORKEL)
                    assertEquals(swimmer, arrival.row in level.field.waterRows)
                    if (arrival.enemy.majorThreat) {
                        val recovery = if (flag < 7) JALAPENO.rechargeMs else 25_000L
                        major?.let { assertTrue(arrival.at - it >= recovery) }
                        major = arrival.at
                    }
                }
                time = wave.last().at
            }
        }
        assertEquals(100, endlessHealth(100, 10))
        assertEquals(103, endlessHealth(100, 11))
        assertEquals(200, endlessHealth(100, 1000))
    }

    private fun play(levelNumber: Int, goal: Int) {
        val level = checkNotNull(GardenLevels.get("SURVIVAL_$levelNumber"))
        val game = DefenseEngine(Random(7), level.field, gardenLevel = level).apply { start() }
        val run = checkNotNull(game.garden)
        val water = level.field.waterRows
        val rows = (0 until level.field.rowCount).toList()
        val land = rows.filterNot { it in water }
        val deck = if (water.isEmpty()) listOf(SUN, PEA, SNOW, TALLNUT, MELON, DOUBLE) else level.deck
        assertTrue(deck.size <= 8)
        assertEquals(350, game.sun)
        assertTrue(game.plants.isEmpty())

        // Each decision buys at most one card, including the pad under a water plant.
        fun buy(plant: DefensePlant, row: Int, col: Int): Int {
            if ((row to col) in game.iceTrails) return 0
            val cell = game.plants.filter { it.row == row && it.col == col }
            if (cell.any { it.type != LILYPAD }) return 0
            val card = if (row in water && cell.isEmpty()) LILYPAD else plant
            if (game.sun < card.cost || (game.readyAt[card] ?: 0L) > game.elapsedMs) return 0
            assertTrue(card in deck)
            val before = game.sun
            game.select(card)
            val result = game.tapCell(row, col)
            assertEquals(result, before - card.cost, game.sun)
            return card.cost
        }

        fun plantOne(): Int {
            // Start with one sunflower per dry lane. React only to visible enemies and warnings.
            for (row in land) if (buy(SUN, row, 0) > 0) return SUN.cost
            val warning = run.nextEnemy?.takeIf { run.warning(game) != null }
            val danger = (game.zombies.sortedBy { it.x }.map { it.row } + listOfNotNull(warning?.row)).distinct()
            for (row in danger) {
                val cost = buy(PEA, row, 1)
                if (cost > 0) return cost
            }
            if (run.completed == 0) return 0
            val priority = (danger + rows).distinct()
            for (row in priority) {
                val cost = buy(PEA, row, 1)
                if (cost > 0) return cost
            }
            // Fill the second column with affordable shooters before buying upgrades.
            if (water.isNotEmpty()) {
                if (warning?.enemy == ZombieKind.ZAMBONI) {
                    val cost = buy(SPIKEWEED, warning.row, 7)
                    if (cost > 0) return cost
                }
                for (row in priority) {
                    val cost = buy(PEA, row, 2)
                    if (cost > 0) return cost
                }
                if (run.completed >= 2) {
                    for (row in water) {
                        val cost = buy(TALLNUT, row, 5)
                        if (cost > 0) return cost
                    }
                    for (row in land) {
                        val cost = buy(SPIKEWEED, row, 7)
                        if (cost > 0) return cost
                    }
                }
            }
            val layers = if (water.isEmpty()) listOf(SNOW to 2, TALLNUT to 5, DOUBLE to 3, MELON to 4)
                else listOf(SNOW to 3, TALLNUT to 5, DOUBLE to 4)
            for ((type, col) in layers) {
                for (row in priority) {
                    val cost = buy(type, row, col)
                    if (cost > 0) return cost
                }
            }
            return 0
        }

        var nextAnswer = 0L
        for (flag in 1..goal) {
            if (run.resting) run.resume(game)
            val start = game.sun
            val time = game.elapsedMs
            val answers = game.answeredCorrectly
            var spent = 0
            for (decision in 1..480) {
                if (run.completed >= flag || game.finished || game.elapsedMs - time >= 240_000L) break
                val cost = plantOne()
                spent += cost
                val star = game.stars.firstOrNull()
                if (cost == 0 && star != null && game.elapsedMs >= nextAnswer) {
                    nextAnswer = game.elapsedMs + 10_000L
                    val problem = checkNotNull(game.tapStar(star.id, settings))
                    repeat(40) { game.step(100L, pace) }
                    if (!game.finished) assertTrue(game.answer(problem.answer.toDouble(), pace))
                }
                repeat(5) { game.step(100L, pace) }
            }
            val income = game.sun + spent - start
            val solved = game.answeredCorrectly - answers
            println("${level.key} flag=$flag ms=${game.elapsedMs - time} sun=$start +$income -$spent =${game.sun} " +
                "answers=$solved plants=${game.plants.size} lives=${game.lives} mowers=${game.mowerRows.size}")
            assertEquals(run.hint(game), flag, run.completed)
            assertTrue(solved >= 3)
            if (flag == 1) assertEquals(rows.size, game.mowerRows.size)
        }
        assertEquals(!level.endless, game.won)
    }
}
