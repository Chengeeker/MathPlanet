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
    // Same opening and seed. Stop at a natural loss or at flag 50, beyond the
    // health cap. Losing a game is legal, hanging on an uncleared flag isn't.
    private enum class Strategy { HOLD, REPAIR, UPGRADE }
    @Test fun endlessPool() = play(11, 50, Strategy.REPAIR)
    @Test fun poolWithoutRepairsAfterTwelveFlags() = play(11, 50, Strategy.HOLD)
    @Test fun poolWithRefitsAfterTwelveFlags() = play(11, 50, Strategy.UPGRADE)

    // Exercise the same random stream used by the app. Continue the decoded game
    // every time, including with a live giant and during each two-flag refit.
    @Test fun longPoolRunsResumeInCombatAndAtEveryRefit() {
        for (seed in listOf(7L, 91L)) play(11, 100, Strategy.UPGRADE, resumeSeed = seed)
    }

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

    private fun play(
        levelNumber: Int, goal: Int, strategy: Strategy = Strategy.REPAIR, resumeSeed: Long? = null
    ) {
        val level = checkNotNull(GardenLevels.get("SURVIVAL_$levelNumber"))
        val random = resumeSeed?.let { BattleRandom(it) } ?: Random(7)
        var game = DefenseEngine(random, level.field, gardenLevel = level).apply { start() }
        var run = checkNotNull(game.garden)
        val water = level.field.waterRows
        val rows = (0 until level.field.rowCount).toList()
        val land = rows.filterNot { it in water }
        var deck = if (water.isEmpty()) listOf(SUN, PEA, SNOW, TALLNUT, MELON, DOUBLE) else level.deck
        assertTrue(deck.size <= 8)
        assertEquals(350, game.sun)
        assertTrue(game.plants.isEmpty())

        var reloads = 0
        fun reload() {
            val bytes = BattleCheckpoint(game, deck, pace, run.completed).encode()
            val copy = BattleCheckpoint.decode(game.slot, bytes)
            assertArrayEquals(bytes, copy.encode())
            game = copy.game
            run = checkNotNull(game.garden)
            deck = copy.deck
            reloads++
        }

        // Each decision buys at most one card, including the pad under a water plant.
        fun buy(plant: DefensePlant, row: Int, col: Int): Int {
            if ((row to col) in game.iceTrails) return 0
            val cell = game.plants.filter { it.row == row && it.col == col }
            if (plant == GATLING) {
                if (cell.none { it.type == DOUBLE }) return 0
            } else if (cell.any { it.type != LILYPAD }) return 0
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
            if (strategy == Strategy.HOLD && run.completed >= 12) return 0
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
            if (GATLING in deck) for (row in priority) {
                val cost = buy(GATLING, row, 4)
                if (cost > 0) return cost
            }
            return 0
        }

        var nextAnswer = 0L
        for (flag in 1..goal) {
            if (level.endless) assertEquals(flag > 1 && flag % 2 == 1, run.resting)
            if (strategy == Strategy.UPGRADE && flag == 13) {
                assertTrue(run.resting)
                deck = deck.map { if (it == JALAPENO) GATLING else it }
                assertEquals(8, deck.distinct().size)
            }
            if (run.resting) {
                if (resumeSeed != null) reload()
                run.resume(game)
            }
            val start = game.sun
            val time = game.elapsedMs
            val answers = game.answeredCorrectly
            var spent = 0
            var resumedInBattle = false
            for (decision in 1..480) {
                if (run.completed >= flag || game.finished || game.elapsedMs - time >= 240_000L) break
                if (resumeSeed != null && !resumedInBattle && game.zombies.any {
                        flag < 8 || it.type == ZombieKind.GIANT
                    }) {
                    reload()
                    resumedInBattle = true
                }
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
            val label = if (resumeSeed == null) level.key else "${level.key} seed=$resumeSeed reloads=$reloads"
            println("$label flag=$flag ms=${game.elapsedMs - time} sun=$start +$income -$spent =${game.sun} " +
                "answers=$solved plants=${game.plants.size} lives=${game.lives} mowers=${game.mowerRows.size} " +
                "strategy=$strategy upgrades=${game.plants.count { it.type == GATLING }}")
            if (level.endless && flag > 12 && game.finished) {
                assertFalse(game.won)
                assertEquals(0, game.lives)
                assertEquals(flag - 1, run.completed)
                return
            }
            assertEquals(run.hint(game), flag, run.completed)
            if (resumeSeed != null) assertTrue("No mid-wave restore at flag $flag", resumedInBattle)
            assertTrue(solved >= 3)
            if (flag == 1) assertEquals(rows.size, game.mowerRows.size)
            if (strategy == Strategy.UPGRADE && flag == 14) assertTrue(game.plants.any { it.type == GATLING })
        }
        assertEquals(!level.endless, game.won)
    }
}
