package com.game.maths

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GardenVisualTest {
    private fun mini(number: Int, seed: Int = 91): DefenseEngine {
        val level = checkNotNull(GardenLevels.get("MINI_$number"))
        return DefenseEngine(Random(seed), level.field, gardenLevel = level).apply { start() }
    }

    private fun DefenseEngine.pick(tool: GardenTool): SupplyCard {
        val card = special!!.cards.first { it.tool == tool }
        val settings = GameSettings()
        tapSupply(card, settings)
        assertTrue(answer(question!!.problem.answer.toDouble(), DefenseDifficulty.RELAXED))
        assertTrue(special!!.fixedDeck)
        assertSame(card, special!!.picked)
        return card
    }

    @Test fun puzzlePreviewMatchesStartersVaseRewardsAndRaidPricesIncludingLaterEndlessBoards() {
        for (n in 1..20) {
            val level = checkNotNull(GardenLevels.get("PUZZLE_$n"))
            val game = DefenseEngine(Random(31), level.field, gardenLevel = level)
            val puzzle = game.garden!!.puzzle!!
            repeat(if (level.endless) 7 else 1) { stage ->
                val preview = puzzle.previewCards(stage)
                assertTrue(preview.isNotEmpty())
                if (stage == 0) game.start() else {
                    game.clearPuzzleBoard()
                    puzzle.start(game, stage)
                }
                val battle = game.special!!
                if (n <= 10) {
                    val available = battle.cards.map { it.plant } + battle.vases.mapNotNull { it.card }
                    assertEquals(available.distinct(), preview.map { it.plant })
                } else {
                    assertTrue(preview.all { it.attacker != null && it.price > 0 })
                    assertEquals(battle.cards.map { it.attacker to it.price }, preview.map { it.attacker to it.price })
                }
            }
        }
    }

    @Test fun arcadePreviewsIncludeRealToolsCostsAndEnemyVariantsWithoutAdvancingSpawns() {
        for (n in 1..20) {
            val game = mini(n)
            val arcade = game.garden!!.arcade ?: continue
            val cards = arcade.previewCards()
            val tools = game.special!!.cards.filter { it.tool != null }.distinctBy { it.tool }
            assertTrue(cards.isNotEmpty())
            assertEquals(tools.map { it.tool to it.price },
                cards.filter { it.tool != null }.map { it.tool to it.price })
            if (n == 8) assertEquals(listOf(0, 75, 500), cards.map { it.price })
            if (n == 16) assertTrue(cards.all { it.price == it.plant.cost })
            val grafts = arcade.previewGrafts()
            if (n == 1 || n == 17) {
                val actual = List(4) {
                    DefenseZombieUnit(0L, ZombieKind.DRIFTER, 0, 0f).also { arcade.onArrival(it) }
                }
                assertEquals(actual.map { it.bud to it.armor }.distinct(), grafts.map { it.bud to it.armor })
                assertEquals(if (n == 1) 2 else 4, grafts.size)
            } else assertTrue(grafts.isEmpty())
        }
    }

    @Test fun displayedWinningSymbolAlwaysMatchesTheLockedCardAndPayout() {
        repeat(24) { seed ->
            val game = mini(3, seed)
            val machine = game.garden!!.arcade!!
            val cards = game.special!!.cards
            for (turn in 1..5) {
                game.pick(GardenTool.SPIN)
                val before = machine.points
                game.tapCell(0, 0)
                val symbols = machine.reels
                assertEquals(3, symbols.size)
                val winner = symbols.firstOrNull { symbol -> symbols.count { it == symbol } > 1 }
                    ?: symbols.first()
                assertEquals(winner, machine.reelPrize)
                assertEquals(winner, cards.last().plant)
                assertNull(cards.last().tool)
                assertFalse(cards.last().unlocked)
                if (turn == 1 || turn == 4) assertEquals(DefensePlant.DOUBLE, winner)
                val distinct = symbols.distinct().size
                if (turn == 3) assertTrue(distinct <= 2)
                assertEquals(listOf(150, 75, 25)[distinct - 1], machine.points - before)
                assertTrue(machine.reelsUntil > game.elapsedMs)
            }
            val displayed = machine.reels
            val points = machine.points
            val spin = game.pick(GardenTool.SPIN)
            game.tapCell(1, 1)
            assertSame(spin, game.special!!.picked)
            assertEquals(displayed, machine.reels)
            assertEquals(points, machine.points)
            repeat(25) { game.step(100L, DefenseDifficulty.RELAXED) }
            assertTrue(game.elapsedMs >= machine.reelsUntil)
        }
    }

    @Test fun fishFaceTheirTravelDirectionIncludingBothTurns() {
        val fish = GardenFish(row = 2, phase = 0, born = 0L)
        for (time in 0L..28_000L step 100L) {
            val movement = fish.x(time + 100L) - fish.x(time)
            assertTrue(fish.facing(time) * movement > 0f)
        }
    }

    @Test fun bubbleFitsItsRowAndTapsAtEitherEdgeCollectWithoutSpendingFeed() {
        for (sign in listOf(-1, 1)) {
            val game = mini(8)
            val tank = game.garden!!.arcade!!
            val fish = tank.fish.first()
            val feed = game.pick(GardenTool.FEED)
            game.tapCell(fish.row, fish.x(game.elapsedMs).toInt())
            assertEquals(1, feed.uses)
            repeat(39) { game.step(100L, DefenseDifficulty.RELAXED) }
            assertFalse(fish.bubble)
            game.step(100L, DefenseDifficulty.RELAXED)
            assertTrue(fish.bubble)
            val edge = sign * GardenFish.BUBBLE_RADIUS
            val row = (fish.bubbleLane + edge).toInt()
            assertEquals(fish.row, row)
            game.tapCell(row, (fish.x(game.elapsedMs) + edge).toInt())
            assertFalse(fish.bubble)
            assertEquals(50, tank.points)
            assertEquals(1, feed.uses)
            assertSame(feed, game.special!!.picked)
            game.tapSupply(feed, GameSettings())
            game.tapCell(row, fish.x(game.elapsedMs).toInt())
            assertEquals(50, tank.points)
        }
    }

    @Test fun fallingSeedCanBeCaughtInEitherVisibleRowButNotAnUnrelatedCell() {
        for (tapRow in 0..1) {
            val game = mini(4)
            val seeds = game.garden!!.arcade!!.seeds
            val drop = seeds.first()
            repeat(20) {
                if (drop.lane(game.elapsedMs) < .65f) game.step(100L, DefenseDifficulty.RELAXED)
            }
            assertTrue(drop.lane(game.elapsedMs) in .65f..1f)
            game.tapCell(2, drop.col)
            game.tapCell(tapRow, drop.col + 1)
            assertTrue(drop in seeds)
            game.tapCell(tapRow, drop.col)
            assertFalse(drop in seeds)
            assertEquals(drop.type, game.special!!.cards.single().plant)
            assertFalse(drop.covers(3_000L, drop.row - 1, drop.col))
        }
    }
}
