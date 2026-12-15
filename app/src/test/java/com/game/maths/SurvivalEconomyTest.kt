package com.game.maths

import com.game.maths.DefensePlant.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

/** Play from an empty board with one legal deck. No free plants, sun or kills. */
class SurvivalEconomyTest {
    private val settings = GameSettings()

    @Test fun dayLawn() = assertEquals(5, play(1, 5))
    @Test fun hardLawn() = assertEquals(10, play(6, 10))
    // Same opening and seed. Stop at a natural loss or at flag 50, beyond the
    // health cap. Losing a game is legal, hanging on an uncleared flag isn't.
    private enum class Strategy { HOLD, REPAIR, UPGRADE, ADAPT }
    @Test fun endlessPool() = assertTrue(play(11, 50, Strategy.REPAIR) >= 12)
    @Test fun poolWithoutRepairsAfterTwelveFlags() = assertTrue(play(11, 50, Strategy.HOLD) >= 12)
    @Test fun poolWithRefitsAfterTwelveFlags() = assertTrue(play(11, 50, Strategy.UPGRADE) >= 33)
    @Test fun poolCountersTheForecastWithOneFlexibleSlot() = assertTrue(play(11, 60, Strategy.ADAPT) >= 33)

    @Test fun forecastsSurviveRefitsAndMissedAnswersAtOtherPaces() {
        for (pace in listOf(DefenseDifficulty.RELAXED, DefenseDifficulty.NIGHTMARE)) {
            // Pausing to answer changes the timing of purchases. Even when a lane
            // falls to the first giant, still run the other seed and check late refits.
            val scores = listOf(7L, 91L).map { seed -> play(11, 34, Strategy.ADAPT, seed, pace) }
            assertTrue("$pace completed $scores", scores.all { it >= 7 })
            assertTrue("$pace needs both digger and balloon refits: $scores", scores.any { it >= 20 })
        }
    }

    // Exercise the same random stream used by the app. Continue the decoded game
    // every time, including with a live giant and during each two-flag refit.
    @Test fun longPoolRunsResumeInCombatAndAtEveryRefit() {
        for (seed in listOf(7L, 91L)) assertTrue(play(11, 100, Strategy.UPGRADE, resumeSeed = seed) >= 33)
    }

    @Test fun laterFlagsAllowTimeForTheNextCounterAcrossRefits() {
        for (level in GardenLevels.all.filter { it.mode == GardenMode.SURVIVAL }) {
            val rows = (0 until level.field.rowCount).toList()
            var time = 0L
            var major: Long? = null
            for (flag in 1..minOf(50, level.flags)) {
                val wave = level.survivalArrivals(flag, time, rows, major)
                assertTrue(wave.size <= if (level.endless) 15 else 12)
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
        assertEquals(106, endlessHealth(100, 12))
        assertEquals(157, endlessHealth(100, 29))
        assertEquals(160, endlessHealth(100, 30))
        assertEquals(4800, endlessHealth(ZombieKind.GIANT.health, Int.MAX_VALUE))
    }

    @Test fun refitsShowBothActualWavesWithoutMixingAirAndTunnelCounters() {
        val pool = checkNotNull(GardenLevels.get("SURVIVAL_11"))
        val rotations = mutableSetOf<List<List<ZombieKind>>>()
        val all = mutableSetOf<ZombieKind>()
        for (first in 3..201 step 2) {
            val preview = pool.survivalPreview(first)
            assertEquals(listOf(first, first + 1), preview.map { it.first })
            val pair = preview.map { it.second }
            if (first >= 13) rotations.add(pair)
            assertFalse(pair.flatten().containsAll(listOf(ZombieKind.BALLOON, ZombieKind.DIGGER)))
            for ((flag, enemies) in preview) {
                all.addAll(enemies)
                assertEquals(when {
                    flag == 3 || flag == 4 -> 7
                    flag == 5 -> 9
                    flag == 6 -> 10
                    flag == 7 -> 11
                    flag < 17 -> 12
                    flag < 25 -> 13
                    flag < 33 -> 14
                    else -> 15
                }, enemies.size)
                for (seed in 1..4) {
                    val lanes = (0..5).shuffled(Random(seed))
                    assertEquals(enemies, pool.survivalArrivals(flag, 500L, lanes, 450L).map { it.enemy })
                }
            }
        }
        assertTrue(rotations.size >= 8)
        assertTrue(all.containsAll(listOf(ZombieKind.LADDER, ZombieKind.CATAPULT, ZombieKind.DIGGER,
            ZombieKind.BALLOON, ZombieKind.DANCER, ZombieKind.POGO, ZombieKind.SCREEN)))
        val hard = checkNotNull(GardenLevels.get("SURVIVAL_6"))
        assertEquals(listOf(9, 10), hard.survivalPreview(9).map { it.first })
        assertEquals(listOf(10), hard.survivalPreview(10).map { it.first })
    }

    private fun play(
        levelNumber: Int, goal: Int, strategy: Strategy = Strategy.REPAIR, resumeSeed: Long? = null,
        pace: DefenseDifficulty = DefenseDifficulty.HARD
    ): Int {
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
            if (plant == PEA && PEA !in deck) return 0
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
            if (strategy == Strategy.ADAPT && run.completed >= 12) {
                // A blover clears the sky. A pepper can hit the tunnelling miner in its lane.
                val threat = game.zombies.firstOrNull { it.airborne || it.type == ZombieKind.DIGGER }
                if (threat != null) {
                    val counter = if (threat.airborne) BLOVER else JALAPENO
                    if (counter in deck) for (col in 8 downTo 0) {
                        val cost = buy(counter, threat.row, col)
                        if (cost > 0) return cost
                    }
                }
            }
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
        var preview = emptyMap<Int, List<ZombieKind>>()
        for (flag in 1..goal) {
            if (level.endless) assertEquals(flag > 1 && flag % 2 == 1, run.resting)
            if ((strategy == Strategy.UPGRADE || strategy == Strategy.ADAPT) && flag == 13) {
                assertTrue(run.resting)
                deck = deck.map { if (it == JALAPENO) GATLING else it }
                assertEquals(8, deck.distinct().size)
            }
            if (run.resting) {
                preview = level.survivalPreview(flag).toMap()
                if (strategy == Strategy.ADAPT && flag >= 13) {
                    val incoming = preview.values.flatten()
                    val counter = when {
                        ZombieKind.BALLOON in incoming -> BLOVER
                        ZombieKind.DIGGER in incoming -> JALAPENO
                        else -> PEA
                    }
                    deck = deck.map { if (it == PEA || it == BLOVER || it == JALAPENO) counter else it }
                    assertEquals(8, deck.distinct().size)
                }
                if (resumeSeed != null) reload()
                run.resume(game)
            }
            val start = game.sun
            val time = game.elapsedMs
            val answers = game.answeredCorrectly
            var spent = 0
            var resumedInBattle = false
            val announced = mutableListOf<GardenArrival>()
            var missOnce = pace != DefenseDifficulty.HARD && flag >= 13 && flag % 2 == 1
            for (decision in 1..480) {
                if (run.completed >= flag || game.finished || game.elapsedMs - time >= 240_000L) break
                run.nextEnemy?.let { if (it != announced.lastOrNull()) announced.add(it) }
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
                    if (!game.finished && missOnce) {
                        missOnce = false
                        val before = game.sun
                        assertFalse(game.answer(problem.answer.toDouble() + 1, pace))
                        val penalty = if (pace == DefenseDifficulty.NIGHTMARE) 25 else 0
                        assertEquals((before - penalty).coerceAtLeast(0), game.sun)
                    } else if (!game.finished) assertTrue(game.answer(problem.answer.toDouble(), pace))
                }
                repeat(5) { game.step(100L, pace) }
            }
            val income = game.sun + spent - start
            val solved = game.answeredCorrectly - answers
            val series = if (pace == DefenseDifficulty.HARD) level.key else "REFIT_$pace"
            val label = if (resumeSeed == null) series else "$series seed=$resumeSeed reloads=$reloads"
            println("$label flag=$flag ms=${game.elapsedMs - time} sun=$start +$income -$spent =${game.sun} " +
                "answers=$solved plants=${game.plants.size} lives=${game.lives} mowers=${game.mowerRows.size} " +
                "strategy=$strategy upgrades=${game.plants.count { it.type == GATLING }}")
            if (level.endless && game.finished) {
                assertFalse(game.won)
                assertEquals(0, game.lives)
                assertEquals(flag - 1, run.completed)
                return run.completed
            }
            assertEquals(run.hint(game), flag, run.completed)
            if (flag in preview) {
                val expected = preview.getValue(flag)
                // A make-up enemy for missed kills can follow the advertised lineup.
                assertEquals("Flag $flag", expected, announced.take(expected.size).map { it.enemy })
            }
            if (resumeSeed != null) assertTrue("No mid-wave restore at flag $flag", resumedInBattle)
            assertTrue(solved >= 3)
            if (flag == 1) assertEquals(rows.size, game.mowerRows.size)
            if (strategy == Strategy.UPGRADE && flag == 14) assertTrue(game.plants.any { it.type == GATLING })
        }
        assertEquals(!level.endless, game.won)
        return run.completed
    }
}
