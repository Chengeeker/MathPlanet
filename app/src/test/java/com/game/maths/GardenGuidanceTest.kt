package com.game.maths

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GardenGuidanceTest {
    private fun game(key: String): DefenseEngine {
        val level = checkNotNull(GardenLevels.get(key))
        return DefenseEngine(Random(91), level.field, gardenLevel = level).apply { start() }
    }

    private fun campaign(id: Int) = checkNotNull(DefenseCampaign.level(id)).let {
        DefenseEngine(Random(id), it.battlefield, it).apply { start() }
    }

    private fun DefenseEngine.message() = garden?.hint(this) ?: special!!.hint(this, "")

    private fun DefenseEngine.expect(text: String) =
        assertTrue("expected $text in ${message()}", message().contains(text))

    private fun DefenseEngine.unlock(card: SupplyCard) {
        tapSupply(card, GameSettings())
        assertTrue(answer(question!!.problem.answer.toDouble(), DefenseDifficulty.RELAXED))
        assertTrue(card.unlocked)
    }

    private fun DefenseEngine.selectCard(card: SupplyCard) {
        if (!card.unlocked) unlock(card)
        if (special!!.picked !== card) tapSupply(card, GameSettings())
        assertSame(card, special!!.picked)
    }

    private fun DefenseEngine.tick() = step(100L, DefenseDifficulty.RELAXED)

    // Remove arrivals without awarding kills so each last-wave gate can be tested in isolation.
    private fun DefenseEngine.reachLastEnemy() {
        while (garden!!.nextEnemy != null && elapsedMs < 150_000L && !finished) {
            zombies.clear()
            tick()
        }
        assertNull(garden!!.nextEnemy)
        assertTrue(zombies.isNotEmpty())
    }

    @Test fun endlessVasesResumeUnfinishedCardsAndResetAcrossEightBoards() {
        val g = game("PUZZLE_10")
        val run = g.garden!!
        val puzzle = run.puzzle!!
        val lives = g.lives
        val cleaners = g.mowerRows.toSet()
        repeat(8) { index ->
            val battle = g.special!!
            assertFalse(battle.vasesOpened)
            g.expect("无尽·第${index + 1}盘")
            assertEquals(puzzle.vaseCount(index), battle.vases.size)
            assertEquals(8, run.answerGoal)
            assertEquals(if (index < 3) 6 else 7, run.killGoal)
            val last = battle.vases.first { it.card != null }
            for (vase in battle.vases.toList()) if (vase !== last) g.tapCell(vase.row, vase.col)
            g.expect("剩 1 个罐子")
            g.expect("点金框")
            if (index == 1) puzzle.chain(g, last.row, last.col) else g.tapCell(last.row, last.col)
            assertTrue(battle.vasesOpened)
            g.expect("罐子全开")
            g.expect("还剩 ${g.zombies.size} 个敌人")
            assertNull(battle.promptCard(g))
            g.zombies.clear()
            repeat(run.killGoal) { run.defeated() }
            repeat(5) { g.unlock(battle.cards.first { !it.unlocked }) }
            repeat(25) { g.tick() }
            g.expect("再答对 3 题就过盘")
            val old = battle.cards.last { !it.unlocked }
            g.tapSupply(old, GameSettings())
            val question = g.question!!.problem
            g.abandonQuestion()
            assertSame(old, battle.promptCard(g))
            g.tapSupply(old, GameSettings())
            assertSame(question, g.question!!.problem)
            assertNull(battle.promptCard(g))
            assertTrue(g.answer(question.answer.toDouble(), DefenseDifficulty.RELAXED))
            g.expect("再答对 2 题")
            repeat(2) { g.unlock(checkNotNull(battle.promptCard(g))) }
            g.tapSupply(battle.cards.first { !it.unlocked }, GameSettings())
            g.step(100, DefenseDifficulty.HARD)
            assertFalse(run.resting)
            g.abandonQuestion()
            g.tick()
            assertTrue(run.resting)
            assertEquals(index + 1, run.completed)
            assertNull(battle.promptCard(g))
            run.resume(g)
            assertNotSame(battle, g.special)
            assertFalse(g.special!!.vasesOpened)
            assertEquals(lives, g.lives)
            assertEquals(cleaners, g.mowerRows)
            assertNull(g.question)
            assertTrue(g.zombies.isEmpty())
        }
    }

    @Test fun vaseRecoveryShowsTheActualLaneBeforePointingToANewQuestion() {
        for (g in listOf(campaign(35), game("PUZZLE_1"))) {
            val battle = g.special!!
            val last = battle.vases.first { it.card == null }
            for (v in battle.vases.toList()) if (last !== v) g.tapCell(v.row, v.col)
            g.zombies.clear()
            g.tapCell(last.row, last.col)
            g.expect("罐子全开！还剩 1 个敌人")
            g.zombies.clear()
            fun record() {
                g.garden?.defeated() ?: battle.recordVaseDefeat()
            }
            repeat((g.garden?.killGoal ?: VASE_DEFEATS) - 1) { record() }
            repeat(2) {
                g.tick()
                g.expect("还差1次植物击倒")
                val lane = checkNotNull(battle.promptRow(g))
                g.expect("第${lane + 1}行8秒")
                assertNull(battle.promptCard(g))
                repeat(10) { g.tick() }
                g.expect("7秒")
                repeat(70) { g.tick() }
                assertEquals(lane, g.zombies.single().row)
                assertNull(battle.promptRow(g))
                g.zombies.clear()
            }
            record()
            // Simulate a belt on which every remaining reward is already unlocked.
            battle.cards.forEach { it.unlocked = true }
            val initial = battle.cards.size
            g.tick()
            assertEquals(initial + 1, battle.cards.size)
            g.expect("点金框里的卡")
            repeat(5) {
                g.unlock(checkNotNull(battle.promptCard(g)))
                g.tick()
            }
            assertTrue(g.won)
            assertNull(battle.promptCard(g))
        }
    }

    @Test fun ordinaryDefenseBoardsDistinguishFutureArrivalsFromRemainingEnemiesAndCards() {
        for (n in listOf(1, 4, 6, 10, 11, 12, 13, 14, 17, 19)) {
            val g = game("MINI_$n")
            val run = g.garden!!
            val battle = g.special!!
            g.expect("下一波")
            if (n == 4) g.expect("点种子")
            g.reachLastEnemy()
            g.expect("还剩 1 个敌人")
            g.zombies.clear()
            g.tick()
            g.expect("植物击倒")
            if (n == 6) {
                assertNull(battle.promptRow(g))
                assertFalse(g.message().contains("行"))
            } else assertNotNull(battle.promptRow(g))
            repeat(80) { g.tick() }
            g.zombies.clear()
            repeat(run.killGoal) { run.defeated() }
            g.tick()
            if (n == 4) {
                val seed = run.arcade!!.seeds.first()
                g.tapCell(seed.lane(g.elapsedMs).toInt(), seed.col)
            }
            g.expect("再答对 8 题")
            assertFalse(checkNotNull(battle.promptCard(g)).unlocked)
            assertFalse(g.finished)
        }
    }

    @Test fun survivalShowsEachActualRemainingEnemyAndDoesNotAdvanceWithoutAnswers() {
        for (i in 1..11) {
            val g = game("SURVIVAL_$i")
            if (i == 11) g.expect("无尽·第1旗")
            g.reachLastEnemy()
            repeat(2) { g.garden!!.defeated() }
            g.expect("还剩 1 个敌人")
            assertFalse(g.garden!!.awaitingSunAnswer(g))
            g.zombies.clear()
            g.tick()
            g.expect("点阳光，再答对 3 题")
            assertTrue(g.garden!!.awaitingSunAnswer(g))
            assertEquals(0, g.garden!!.completed)
        }
    }

    @Test fun aquariumGuidanceTracksEachPurchaseStepAndTheLiveBalance() {
        val g = game("MINI_8")
        val arcade = g.garden!!.arcade!!
        val battle = g.special!!
        val cup = battle.cards.first { it.tool == GardenTool.CUP }
        arcade.points = 450
        val fish = arcade.fish.first()
        fish.bubble = true
        g.expect("点金泡")
        g.tapCell(fish.row, fish.x(g.elapsedMs).toInt())
        assertEquals(500, arcade.points)
        g.expect("点奖杯答题")
        assertSame(cup, battle.promptCard(g))
        g.unlock(cup)
        assertSame(cup, battle.picked)
        g.expect("点水面兑换")
        g.tapSupply(cup, GameSettings())
        assertNull(battle.picked)
        g.expect("再点一次选奖杯")
        g.selectCard(cup)
        g.expect("点水面兑换")
        assertNull(battle.promptCard(g))
        g.selectCard(battle.cards.first { it.tool == GardenTool.BUY })
        g.tapCell(0, 0)
        g.expect("425/500")
        assertFalse(g.message().contains("兑换"))
        assertNull(battle.promptCard(g))
    }

    @Test fun reelsGivePlantPriorityWhenFullAndStopAskingForSpinsOncePaid() {
        val g = game("MINI_3")
        val battle = g.special!!
        val arcade = g.garden!!.arcade!!
        g.expect("点摇杆答题")
        val spin = checkNotNull(battle.promptCard(g))
        assertEquals(GardenTool.SPIN, spin.tool)
        g.selectCard(spin)
        g.expect("点棋盘抽卡")
        g.tapCell(0, 0)
        assertTrue(arcade.points > 0)
        while (battle.cards.size < 8) battle.cards += SupplyCard(DefensePlant.PEA, 0)
        g.expect("卡栏已满")
        assertNull(checkNotNull(battle.promptCard(g)).tool)
        arcade.points = 500
        assertFalse(g.message().contains("摇杆"))
        assertNull(battle.promptCard(g))
        g.reachLastEnemy()
        g.expect("还剩 1 个敌人")
    }

    @Test fun starsReopenWhenAPlantIsLostAndPointToTheCardAfterClearing() {
        val g = game("MINI_7")
        val run = g.garden!!
        val arcade = run.arcade!!
        g.reachLastEnemy()
        g.zombies.clear()
        repeat(run.killGoal) { run.defeated() }
        for ((row, col) in arcade.starCells)
            g.plants += DefensePlantUnit(DefensePlant.STARFRUIT, row, col)
        g.expect("再答对 9 题")
        val lost = g.plants.removeAt(0)
        assertTrue(arcade.missingStar(g, lost.row, lost.col))
        g.expect("8/9")
        g.expect("杨桃")
        assertEquals(DefensePlant.STARFRUIT, g.special!!.promptCard(g)!!.plant)
        g.plants += DefensePlantUnit(DefensePlant.WALL, lost.row, lost.col)
        g.expect("先铲除")
        assertNull(g.special!!.promptCard(g))
    }

    @Test fun reserveExplainsLaunchGatesSeparatelyAndNeverOffersPlantingInCombat() {
        val g = game("MINI_16")
        val run = g.garden!!
        val battle = g.special!!
        g.expect("再答对 5 题")
        repeat(5) { g.unlock(battle.cards.first { !it.unlocked }) }
        g.expect("攻击植物")
        val attack = battle.cards.first { it.plant == DefensePlant.DOUBLE }
        assertTrue(attack.label(battle.rule).contains("☀"))
        g.selectCard(attack)
        g.tapCell(0, 0)
        assertNull(run.launchRequirement(g))
        g.expect("点出击")
        assertTrue(run.launch(g))
        assertFalse(run.canShovel)
        assertNull(battle.promptCard(g))
        assertFalse(g.message().contains("种"))
        assertFalse(g.message().contains("铲"))
    }

    @Test fun raidDifferentiatesSelectionInTransitAndNoAffordableUnit() {
        game("PUZZLE_20").expect("无尽·第1盘")
        val g = game("PUZZLE_11")
        val battle = g.special!!
        repeat(1500) { g.tick() }
        assertNull(battle.promptCard(g))
        repeat(4) { count ->
            val card = battle.cards.first { it.attacker == ZombieKind.SHELL }
            assertTrue(card.label(battle.rule).contains("☀ 75"))
            g.unlock(card)
            assertSame(card, battle.picked)
            g.expect("派出后还剩${225 - 75 * count}")
            g.tapSupply(card, GameSettings())
            assertNull(battle.picked)
            g.expect("选僵尸，点右侧蓝格派出")
            g.selectCard(card)
            g.expect("派出后还剩${225 - 75 * count}")
            g.tapCell(count, 8)
        }
        g.expect("等队员吃向日葵")
        g.plants.removeAll { it.type == DefensePlant.SUN }
        g.expect("还有队员在路上")
        g.zombies.clear()
        g.tick()
        g.expect("最便宜的队员要50")
        assertTrue(g.finished && !g.won)
    }

    @Test fun timedCampaignUsesTheRealDeadlineAndSeparatesEmptyFromFullBelts() {
        for (id in listOf(10, 20, 25, 30, 40, 45)) {
            val g = campaign(id)
            val battle = g.special!!
            g.expect("还需守 150 秒")
            repeat(1499) {
                g.zombies.clear()
                g.tick()
            }
            g.expect("还需守 1 秒")
            g.zombies.clear()
            g.specialEnemy(ZombieKind.DRIFTER, 0, 8f)
            g.tick()
            g.expect("剩余 1 个敌人")
            g.zombies.clear()
            g.expect("再答对 10 题")
            assertNotNull(battle.promptCard(g))
            battle.cards.forEach { it.unlocked = true }
            g.expect("先用一张卡")
            battle.cards.clear()
            g.expect("等新卡")
            assertNull(battle.promptCard(g))
        }
    }

    @Test fun matchAndBossRequireCleanupWhileHammerAndBowlingFinishOnCount() {
        for (n in listOf(5, 9)) {
            val g = game("MINI_$n")
            val match = g.garden!!.arcade!!.match!!
            repeat(20) {
                if (!match.done) {
                    g.selectCard(g.special!!.cards.first())
                    val (a, b) = checkNotNull(match.hint(g))
                    g.tapCell(a / 6, a % 6)
                    if (!match.twist) g.tapCell(b / 6, b % 6)
                }
            }
            assertTrue(match.done)
            g.specialEnemy(ZombieKind.DRIFTER, 0, 8f)
            g.expect("剩余 1 个敌人")
            g.tick()
            assertFalse(g.won)
            g.zombies.clear()
            g.tick()
            assertTrue(g.won)
        }
        for (g in listOf(game("MINI_20"), campaign(50))) {
            val mech = g.special!!.mech!!
            mech.counter(g)
            assertTrue(mech.hit(Int.MAX_VALUE))
            g.specialEnemy(ZombieKind.DRIFTER, 0, 8f)
            g.expect("剩余 1 个敌人")
            g.zombies.clear()
            g.tick()
            assertTrue(g.won)
        }
        for (g in listOf(game("MINI_2"), game("MINI_15"), game("MINI_18"), campaign(5), campaign(15))) {
            val battle = g.special!!
            repeat(battle.goal) { battle.strike(g, g.specialEnemy(ZombieKind.DRIFTER, 0, 8f)) }
            g.specialEnemy(ZombieKind.DRIFTER, 0, 8f)
            g.expect("${battle.goal} / ${battle.goal}")
            g.tick()
            assertTrue(g.won)
        }
    }
}
