package com.game.maths

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GardenRunTest {
    private fun game(key: String, seed: Int = 91): DefenseEngine {
        val level = checkNotNull(GardenLevels.get(key))
        return DefenseEngine(Random(seed), level.field, gardenLevel = level).apply { start() }
    }

    private fun DefenseEngine.waitMs(ms: Int, difficulty: DefenseDifficulty = DefenseDifficulty.RELAXED) {
        repeat(ms / 100) { step(100L, difficulty) }
    }

    private fun DefenseEngine.pick(card: SupplyCard) {
        val settings = GameSettings()
        if (!card.unlocked) {
            tapSupply(card, settings)
            assertTrue(answer(question!!.problem.answer.toDouble(), DefenseDifficulty.RELAXED))
            if (special!!.fixedDeck) {
                assertSame(card, special!!.picked)
                assertEquals(card.plant, selected)
            } else {
                assertNull(special!!.picked)
                assertNull(selected)
            }
        }
        if (special!!.picked !== card) tapSupply(card, settings)
        assertSame(card, special!!.picked)
    }

    @Test fun eachSurvivalFieldKeepsItsBoardBeyondTheAdventureClock() {
        for (i in 1..11) {
            val g = game("SURVIVAL_$i")
            val run = g.garden!!
            val rests = mutableListOf<Int>()
            // A fixed high-power fixture isolates the schedule from individual deck strategies.
            for (row in 0 until g.battlefield.rowCount) {
                // Cover the leftmost melon, which is the catapult's first target on roofs.
                val support = if (g.battlefield.roof) 1 else 3
                for (col in 0..3) {
                    val type = when {
                        col != support -> DefensePlant.WINTERMELON
                        g.battlefield.roof -> DefensePlant.UMBRELLA
                        else -> DefensePlant.CACTUS
                    }
                    g.plants += DefensePlantUnit(type, row, col)
                }
            }
            val anchor = g.plants.first { it.type == DefensePlant.WINTERMELON }
            val flags = when { i <= 5 -> 5; i == 11 -> 12; else -> 10 }
            var ticks = 0
            while (run.completed < flags && !g.finished && ticks++ < 18000) {
                if (run.resting) {
                    val before = g.elapsedMs
                    rests += run.completed
                    g.waitMs(1_000)
                    assertEquals(before, g.elapsedMs)
                    run.resume(g)
                    assertTrue("field $i lost its first melon on flag ${run.completed}", g.plants.any { it === anchor })
                }
                g.stars.firstOrNull()?.let {
                    val q = g.tapStar(it.id, GameSettings())
                    if (q != null) g.answer(q.answer.toDouble(), DefenseDifficulty.RELAXED)
                }
                g.step(100L, DefenseDifficulty.RELAXED)
            }
            assertEquals("field $i lives=${g.lives} targets=${g.zombies.size} plants=${g.plants.size} " +
                "left=${run.killsLeft()}/${run.answersLeft(g)}", flags, run.completed)
            assertTrue(g.elapsedMs > 150_000)
            assertEquals((1 until flags).filter { i <= 5 || it % 2 == 0 }, rests)
            assertEquals(i != 11, g.won)
            if (g.won) assertEquals("已守住 $flags/$flags 旗", run.hint(g))
            assertTrue(g.answeredCorrectly >= flags * 3)
        }
    }

    @Test fun portalsCarryBothDirectionsAndGiantBallPiercesHeavyEquipment() {
        val g = game("MINI_11")
        val unit = g.specialEnemy(ZombieKind.DRIFTER, 3, 6.49f)
        val shot = DefenseShot(0, 3.55f, 20, false)
        g.shots += shot
        g.waitMs(100)
        assertEquals(0, unit.row)
        assertTrue(unit.x < 3.5f)
        assertEquals(3, shot.row)
        assertTrue(shot.x > 6.5f)
        val bowl = game("MINI_18")
        bowl.waitMs(4500)
        bowl.pick(bowl.special!!.cards.first { it.plant == DefensePlant.TALLNUT })
        bowl.specialEnemy(ZombieKind.HEAVY, 0, 2f)
        bowl.specialEnemy(ZombieKind.SHELL, 0, 4f)
        bowl.tapCell(0, 1)
        bowl.waitMs(1300)
        assertTrue(bowl.special!!.hits >= 2)
    }

    @Test fun hammerStarGraftAndSledBoardsUseTheirOwnRules() {
        val g = game("MINI_15")
        assertEquals(5, g.gravestones.size)
        g.waitMs(2100)
        val hammer = g.special!!.cards.first()
        g.pick(hammer)
        g.tapCell(4, 0)
        assertEquals(2, hammer.uses)
        val z = g.zombies.single()
        g.tapCell(z.row, z.x.toInt())
        assertEquals(1, hammer.uses)
        val star = game("MINI_7")
        val fruit = star.special!!.cards.first()
        star.pick(fruit)
        star.tapCell(0, 0)
        assertSame(fruit, star.special!!.picked)
        star.tapCell(0, 3)
        assertEquals(1, star.garden!!.arcade!!.lit(star))
        val graft = game("MINI_1")
        graft.waitMs(16_000)
        assertEquals(DefensePlant.PEA, graft.zombies.single().bud)
        val sled = game("MINI_13")
        assertEquals(16, sled.iceTrails.size)
        sled.waitMs(16_000)
        assertEquals(ZombieKind.ZAMBONI, sled.zombies.single().type)
    }

    @Test fun legalRaidDeploymentsCanCaptureEveryPatternAndContinueEndless() {
        for (id in 11..20) {
            val g = game("PUZZLE_$id")
            val run = g.garden!!
            val puzzle = run.puzzle!!
            repeat(if (id == 20) 3 else 1) { stage ->
                val pattern = if (id == 20) stage + 3 else id - 10
                val rows = (0..4).sortedByDescending { r ->
                    g.plants.single { it.row == r && it.type == DefensePlant.SUN }.col
                }
                for (row in rows) {
                    if (row in puzzle.captured) continue
                    val targets = g.plants.filter { it.row == row }.map { it.type }
                    val type = when (pattern) {
                        1 -> if (DefensePlant.WALL in targets) ZombieKind.HEAVY else ZombieKind.SHELL
                        2 -> ZombieKind.VAULT
                        3 -> ZombieKind.DIGGER
                        4 -> ZombieKind.LADDER
                        5 -> if (DefensePlant.CACTUS in targets) ZombieKind.HEAVY else ZombieKind.BALLOON
                        6 -> ZombieKind.GIANT
                        7 -> if (DefensePlant.SNOW in targets) ZombieKind.HEAVY else ZombieKind.DANCER
                        8 -> if (DefensePlant.PUFF in targets) ZombieKind.HEAVY else ZombieKind.VAULT
                        else -> if (DefensePlant.CACTUS in targets) ZombieKind.GIANT else ZombieKind.BALLOON
                    }
                    val card = g.special!!.cards.single { it.attacker == type }
                    assertTrue("budget $pattern row $row", card.price <= puzzle.budget)
                    g.pick(card)
                    g.tapCell(row, 6)
                    g.waitMs(145_000)
                    // A ladder or vault can open a lane without surviving the return fire.
                    if (row !in puzzle.captured && !g.finished) {
                        val escort = g.special!!.cards.filter { it.price <= puzzle.budget }.maxBy { it.price }
                        g.pick(escort)
                        g.tapCell(row, 6)
                        g.waitMs(145_000)
                    }
                    assertTrue("pattern $pattern row $row vs $targets, left=${g.plants.filter { it.row == row }}", row in puzzle.captured)
                }
                if (id == 20) {
                    assertTrue(run.resting && !g.finished)
                    assertEquals(stage + 1, run.completed)
                    run.resume(g)
                    assertTrue(puzzle.captured.isEmpty())
                } else assertTrue("raid $id", g.won)
            }
        }
    }

    @Test fun allVaseLayoutsHaveDistinctCellsAndClearWithPlantCards() {
        for (id in 1..10) {
            val g = game("PUZZLE_$id")
            val run = g.garden!!
            val battle = g.special!!
            val cells = battle.vases.map { it.row to it.col }
            assertEquals(cells.size, cells.distinct().size)
            assertTrue(cells.all { it.first in 0..4 && it.second in 0..8 })
            val ordered = battle.vases.sortedWith(compareByDescending<StarVase> { it.marked }.thenBy { it.row })
            for (vase in ordered) {
                if (vase !in battle.vases) continue
                g.tapCell(vase.row, vase.col)
                g.waitMs(200)
                val plant = battle.cards.firstOrNull { it.plant in listOf(DefensePlant.DOUBLE,
                    DefensePlant.FUME, DefensePlant.SPLITPEA) }
                if (plant != null && g.plants.none { it.row == vase.row && it.col == 0 }) {
                    g.pick(plant)
                    g.tapCell(vase.row, 0)
                }
                val target = g.zombies.firstOrNull { it.totalHealth > 0 }
                if (target != null) {
                    val bomb = battle.cards.firstOrNull { it.plant == DefensePlant.CHERRY }
                    val squash = battle.cards.firstOrNull { it.plant == DefensePlant.SQUASH }
                    val counter = bomb ?: squash
                    val col = target.x.toInt()
                    if (counter != null && g.plants.none { it.row == target.row && it.col == col }) {
                        g.pick(counter)
                        g.tapCell(target.row, col)
                        g.waitMs(1100)
                    }
                }
                battle.picked?.let { g.tapSupply(it, GameSettings()) }
            }
            while (run.answersLeft(g) > 0 && !g.finished) {
                val card = battle.cards.firstOrNull { !it.unlocked } ?: break
                g.tapAndRead(card)
                g.answer(g.question!!.problem.answer.toDouble(), DefenseDifficulty.RELAXED)
            }
            g.waitMs(180_000)
            assertTrue("vases $id lives=${g.lives} kills=${run.kills} left=${battle.vases.size} answers=${g.answeredCorrectly}",
                if (id == 10) run.resting else g.won)
        }
    }

    @Test fun timedMiniBoardsSupportRealAnswersAcrossSeedsAndPaces() {
        val results = mutableListOf<String>()
        for (n in listOf(1, 2, 3, 4, 6, 7, 10, 11, 12, 13, 14, 15, 17, 18, 19, 20)) {
            for (difficulty in DefenseDifficulty.entries) {
                val games = (1..3).map { seed ->
                    val g = game("MINI_$n", seed)
                    val battle = g.special!!
                    val run = g.garden!!
                    val arcade = run.arcade
                    var frame = 0
                    while (!g.finished && frame++ < 3000) {
                        g.step(100L, difficulty)
                        if (g.finished || frame % 20 != 0) continue
                        val enemy = g.zombies.filter { it.totalHealth > 0 }.minByOrNull { it.x }
                        val row = enemy?.row ?: run.nextEnemy?.row ?: 0
                        val actors = g.plants.filter { it.stackLayer > 0 }
                        val rows = (0 until g.battlefield.rowCount).sortedBy { lane ->
                            actors.count { it.row == lane && it.type.damage > 0 } * 10 + if (lane == row) 0 else 1
                        }
                        if (n == 4 && battle.picked == null && battle.cards.size < 8) {
                            arcade!!.seeds.toList().forEach { g.tapCell(it.lane(g.elapsedMs).toInt(), it.col) }
                        }
                        val boss = battle.mech
                        val counter = battle.cards.firstOrNull { boss != null && boss.active && it.plant == boss.kind.counter }
                        val card = when {
                            counter != null -> counter
                            battle.actionOnly -> if (enemy == null) null else battle.picked ?: battle.cards.firstOrNull()
                            n == 3 && arcade!!.points < 500 && battle.cards.size < 6 -> battle.cards.first { it.tool == GardenTool.SPIN }
                            n == 7 -> battle.cards.firstOrNull { it.plant == DefensePlant.STARFRUIT }
                            else -> battle.cards.firstOrNull { it.tool == null && (boss == null ||
                                it.plant !in listOf(DefensePlant.ICE, DefensePlant.JALAPENO)) }
                                ?: battle.cards.firstOrNull { it.tool == GardenTool.SPIN }
                        } ?: continue
                        if (!card.unlocked) {
                            val problem = g.tapAndRead(card)
                            g.waitMs(1800, difficulty)
                            if (g.finished) break
                            g.answer(problem.answer.toDouble(), difficulty)
                        }
                        g.pick(card)
                        when {
                            counter != null -> g.tapCell(boss!!.row, 0)
                            battle.actionOnly -> g.tapCell(row, enemy!!.x.toInt().coerceIn(0, 8))
                            card.tool != null -> g.tapCell(0, 0)
                            n == 7 -> arcade!!.starCells.firstOrNull { cell ->
                                actors.none { it.row == cell.first && it.col == cell.second }
                            }?.let { g.tapCell(it.first, it.second) }
                            else -> {
                                val front = card.plant in listOf(DefensePlant.WALL, DefensePlant.TALLNUT,
                                    DefensePlant.SQUASH, DefensePlant.SPIKEWEED, DefensePlant.CHERRY)
                                val order = if (front || card.plant == DefensePlant.JALAPENO)
                                    listOf(row) + rows else rows
                                val columns = if (front) 5 downTo 0 else 0..6
                                place@ for (lane in order) for (col in columns) {
                                    g.tapCell(lane, col)
                                    if (battle.picked == null) break@place
                                }
                            }
                        }
                        if (battle.picked == card && card.plant != DefensePlant.GRAVE) g.tapSupply(card, GameSettings())
                    }
                    g
                }
                if (games.none { it.won }) results += "$n-$difficulty " +
                    games.map { "life=${it.lives} kills=${it.garden!!.kills} cards=${it.answeredCorrectly}" }
            }
        }
        assertTrue(results.joinToString(), results.isEmpty())
    }

    @Test fun remainingActionsBelongToOnePhysicalCardAndAreVisibleInItsLabel() {
        for (key in listOf("MINI_5", "MINI_8", "MINI_9", "MINI_15")) {
            val g = game(key)
            val belt = g.special!!
            val first = belt.cards[0]
            val other = belt.cards[1]
            g.pick(first)
            assertTrue(first.label(belt.rule).endsWith("×2"))
            g.spendCard(first)
            assertSame(first, belt.picked)
            assertTrue(first.label(belt.rule).endsWith("×1"))
            assertTrue(other.label(belt.rule).endsWith("×2"))
            g.spendCard(first)
            assertNull(belt.picked)
            assertFalse(first in belt.cards)
            if (belt.fixedDeck) {
                assertSame(other, belt.cards[1])
                assertEquals(first.tool, belt.cards.first().tool)
                assertEquals(2, belt.cards.first().uses)
                assertFalse(belt.cards.first().unlocked)
            }
        }
    }

    @Test fun stageNamesMatchTheCampaignAndKeepExistingProgressKeys() {
        val campaign = DefenseCampaign.levels
        assertEquals("1-1", campaign.first().label)
        assertEquals("豌豆射手", campaign.first().title)
        assertEquals("路障僵尸", campaign[2].title)
        assertEquals("5-10", campaign.last().label)
        assertEquals(50, campaign.map { it.title }.distinct().size)
        for (stage in campaign) {
            assertFalse(stage.title.isBlank())
            stage.rule?.let { assertEquals(it.title, stage.title) }
        }
        val titles = GardenLevels.all.associate { it.key to it.title }
        assertEquals("植物僵尸", titles["MINI_1"])
        assertEquals(campaign[4].title, titles["MINI_2"])
        assertEquals(campaign[14].title, titles["MINI_15"])
        assertEquals(campaign[24].title, titles["MINI_10"])
        assertEquals(campaign[34].title, titles["PUZZLE_1"])
        assertEquals("我是僵尸", titles["PUZZLE_11"])
        assertEquals("泳池", titles["SURVIVAL_11"])
        assertEquals(51, GardenLevels.all.map { it.mode to (it.label to it.title) }.distinct().size)
    }

    @Test fun catalogAndProgressDoNotUseAdventureIds() {
        val all = GardenLevels.all
        assertEquals(51, all.map { it.key }.distinct().size)
        assertEquals(3, all.count { it.endless })
        assertEquals(listOf(20, 20, 11), GardenMode.entries.map { mode -> all.count { it.mode == mode } })
        assertEquals(20, all.take(20).map { it.task }.distinct().size)
        assertEquals(10, all.count { GardenLevels.unlocked(it, emptySet(), false) })
        assertTrue(all.all { GardenLevels.unlocked(it, emptySet(), true) })
        assertFalse(GardenLevels.unlocked(all.last(), setOf("SURVIVAL_10"), false))
        assertTrue(GardenLevels.unlocked(all.last(), (1..10).map { "SURVIVAL_$it" }.toSet(), false))
        assertTrue(GardenLevels.unlocked(all[3], setOf("MINI_2"), false))
        assertFalse(GardenLevels.unlocked(all[4], setOf("MINI_2"), false))
        assertFalse(GardenLevels.unlocked(all[31], setOf("PUZZLE_1"), false))
    }

    @Test fun everyBoardCanStartResetAndNeverWinsByWaiting() {
        for (level in GardenLevels.all) for (difficulty in DefenseDifficulty.entries) {
            val g = game(level.key, difficulty.ordinal + 2)
            val original = g.garden
            assertNull(g.campaignLevel)
            g.waitMs(165_000, difficulty)
            assertFalse(level.key, g.won)
            assertEquals(level.key, 0, g.garden!!.completed)
            g.reset()
            g.start()
            assertNotSame(original, g.garden)
            assertEquals(0L, g.elapsedMs)
            assertFalse(g.finished)
            assertEquals(0, g.answeredCorrectly)
            assertEquals(5, g.lives)
        }
    }

    @Test fun originalQuestionLivesOnEachCardAndOnlyWrongCardIsReplaced() {
        for (key in listOf("MINI_5", "MINI_8", "MINI_16", "PUZZLE_11", "PUZZLE_1")) {
            val g = game(key)
            val cards = g.special!!.cards
            val first = cards.first()
            val second = cards[1]
            g.pick(second)
            val question = g.tapAndRead(first)
            g.waitMs(1000)
            assertEquals(0L, g.elapsedMs)
            g.abandonQuestion()
            assertSame(question, g.tapAndRead(first))
            assertFalse(g.answer(-100000.0, DefenseDifficulty.HARD))
            assertSame(question, g.question!!.problem)
            g.waitMs(1000, DefenseDifficulty.HARD)
            if (key != "MINI_16") assertEquals(1000L, g.elapsedMs)
            assertFalse(g.answer(-100000.0, DefenseDifficulty.NIGHTMARE))
            assertFalse(first in cards)
            assertTrue(second in cards && second.unlocked)
            assertTrue(cards.any { it.plant == first.plant && it.attacker == first.attacker && !it.unlocked })
            if (g.special!!.fixedDeck) {
                assertSame(second, cards[1])
                assertEquals(first.tool, cards[0].tool)
                assertEquals(first.attacker, cards[0].attacker)
                assertEquals(first.plant, cards[0].plant)
            }
        }
    }

    private fun DefenseEngine.tapAndRead(card: SupplyCard): MathProblem {
        tapSupply(card, GameSettings())
        return question!!.problem
    }

    @Test fun bothMatchRulesChargeOnlySuccessfulMovesAndResolveRefills() {
        for (n in listOf(5, 9)) for (seed in 1..6) {
            val g = game("MINI_$n", seed)
            val m = g.garden!!.arcade!!.match!!
            var moves = 0
            while (!m.done && moves++ < 20) {
                val card = g.special!!.cards.first()
                g.pick(card)
                val uses = card.uses
                g.tapCell(4, 8)
                assertEquals(uses, card.uses)
                val (a, b) = checkNotNull(m.hint(g))
                g.tapCell(a / 6, a % 6)
                if (!m.twist) g.tapCell(b / 6, b % 6)
                assertEquals(uses - 1, card.uses)
                assertEquals(30, g.plants.size)
            }
            assertTrue(m.done)
            g.step(100, DefenseDifficulty.HARD)
            assertTrue(g.won)
        }
    }

    @Test fun fishNeedFeedingCollectionAndAnExplicitTrophyPurchase() {
        val g = game("MINI_8")
        val arcade = g.garden!!.arcade!!
        repeat(5) {
            g.pick(g.special!!.cards.first { it.tool == GardenTool.FEED })
            for (fish in arcade.fish) g.tapCell(fish.row, fish.x(g.elapsedMs).toInt())
            g.waitMs(4100)
            for (fish in arcade.fish) g.tapCell(fish.row, fish.x(g.elapsedMs).toInt())
        }
        assertEquals(500, arcade.points)
        assertFalse(g.won)
        g.pick(g.special!!.cards.first { it.tool == GardenTool.CUP })
        g.tapCell(0, 0)
        g.waitMs(100)
        assertTrue(g.won)
        val idle = game("MINI_8")
        idle.waitMs(37_000)
        assertTrue(idle.finished && !idle.won)
    }

    @Test fun rainStoresLockedSeedsAndColumnsOnlyCopyToVacantPots() {
        val rain = game("MINI_4")
        rain.waitMs(3000)
        val drop = rain.garden!!.arcade!!.seeds.first()
        rain.tapCell(drop.row, drop.col)
        val card = rain.special!!.cards.single()
        assertFalse(card.unlocked)
        rain.pick(card)
        rain.tapCell(2, 6)
        assertSame(card, rain.special!!.picked)
        rain.tapCell(2, 1)
        assertTrue(rain.special!!.cards.isEmpty())
        val g = game("MINI_12")
        val first = g.special!!.cards.first()
        g.pick(first)
        g.tapCell(1, 7)
        assertSame(first, g.special!!.picked)
        g.tapCell(1, 1)
        assertEquals(5, g.plants.count { it.type == first.plant })
    }

    @Test fun reserveLocksSpendingInCombatAndKeepsItsBudgetBetweenFlags() {
        val g = game("MINI_16")
        val run = g.garden!!
        assertFalse(run.launch(g))
        for (row in 0..5) {
            g.pick(g.special!!.cards.first { it.plant == DefensePlant.DOUBLE })
            g.tapCell(row, 0)
        }
        assertEquals(1200, run.arcade!!.points)
        assertTrue(run.launch(g))
        g.tapSupply(g.special!!.cards.first(), GameSettings())
        assertNull(g.question)
        g.waitMs(80_000)
        assertTrue(run.planning)
        assertEquals(1, run.completed)
        assertEquals(1500, run.arcade.points)
    }

    @Test fun reserveShowsTheLastFlagAtVictoryAndKeepsUnspentBonuses() {
        val g = game("MINI_16")
        val run = g.garden!!
        for (col in 0..1) for (row in 0..5) {
            g.pick(g.special!!.cards.first { it.plant == DefensePlant.DOUBLE })
            g.tapCell(row, col)
        }
        for (flag in 1..5) {
            assertEquals(300 * (flag - 1), run.arcade!!.points)
            assertTrue(run.launch(g))
            g.waitMs(120_000)
            assertEquals(flag, run.completed)
            assertEquals(flag < 5, run.planning)
        }
        assertTrue(g.won)
        assertEquals("已守住 5/5 旗", run.hint(g))
        assertEquals(5, run.nextFlag)
    }

    @Test fun vaseRecoveryAndReversePlacementAreNotNormalLawnVictory() {
        val g = game("PUZZLE_1")
        val battle = g.special!!
        battle.vases.toList().forEach { g.tapCell(it.row, it.col) }
        g.waitMs(55_000)
        assertFalse(g.won)
        assertEquals(0, g.garden!!.kills)
        assertTrue(g.garden!!.nextEnemy != null || g.zombies.isNotEmpty())
        val raid = game("PUZZLE_13")
        val attacker = raid.special!!.cards.first { it.attacker == ZombieKind.DIGGER }
        val before = raid.garden!!.puzzle!!.budget
        raid.pick(attacker)
        raid.tapCell(0, 2)
        assertSame(attacker, raid.special!!.picked)
        assertEquals(before, raid.garden!!.puzzle!!.budget)
        raid.tapCell(0, 6)
        assertTrue(raid.zombies.single().underground)
        raid.waitMs(40_000)
        assertTrue(0 in raid.garden!!.puzzle!!.captured)
        assertEquals(5, raid.lives)
        assertFalse(raid.won)
    }
}
