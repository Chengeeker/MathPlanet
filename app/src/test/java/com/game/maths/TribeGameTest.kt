package com.game.maths

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class TribeGameTest {
    @Test fun smallSplitScreenFitsFourTabsAndSitesWithoutShrinkingTheNormalPanel() {
        val width = 395f - 10f
        val panel = tribeCommandWidth(width)
        val field = width - panel - 6f
        assertTrue((field - 12f) / 4f >= 48f) // Four tabs, three gaps.
        assertTrue((field - 2f - 4f - 18f) / 4f >= 48f) // Edge, gaps and shore label.
        assertTrue((panel - 16f - 4f) / 2f >= 70f) // Two unit cards or buildings.
        assertEquals(222f, tribeCommandWidth(568f - 10f), .01f)
        assertEquals(800f * .38f, tribeCommandWidth(800f), .01f)
        assertEquals(380f, tribeCommandWidth(1100f), .01f)
    }

    private fun TribeGame.bytes(): ByteArray = ByteArrayOutputStream().also { save(BattleWriter(it)) }.toByteArray()

    private fun TribeGame.resume(): TribeGame {
        val saved = bytes()
        val reader = BattleReader(ByteArrayInputStream(saved))
        return TribeGame.load(stage, reader).also {
            assertEquals(0, reader.available())
            assertEquals(voyage, it.voyage)
            assertArrayEquals(saved, it.bytes())
        }
    }

    private fun TribeGame.runBattle() {
        assertTrue(running)
        var ticks = 0
        val original = impactCount
        while (running) {
            advance()
            check(++ticks <= TribeGame.FRAMES)
        }
        assertTrue(impactCount > original)
        assertEquals(0, assigned)
    }

    private fun TribeGame.voyageWithCounters(shieldsOnly: Boolean = false): Int {
        var questions = 0
        var earned = 0
        fun replenish() {
            assertNotNull(reward)
            val gain = gainFlag
            assertTrue(gain in 1..harvest)
            earned += gain
            earn()
            questions++
        }
        if (!canSail) {
            replenish()
            pick(0)
            preview(TribeBuilding.TOWER)
            construct(TribeBuilding.TOWER)
        }
        assertTrue(canSail)
        show(TribePage.PLAN)
        for (index in voyage.waves.indices) {
            assertEquals(index, waveIndex)
            for (r in TribeCoast.entries.indices) {
                if (hp(r) == 0) continue
                val foe = checkNotNull(enemy(r))
                mark(r)
                while (team(r).isEmpty() || hp(r) > strength(r)) {
                    assertTrue("${voyage.title} wave $index row $r: ${strength(r)} / ${hp(r)}",
                        team(r).size < TribeGame.SQUADS)
                    if (flags == 0) replenish()
                    val count = team(r).size
                    add(r, if (shieldsOnly) TribeUnit.SHIELD else foe.counter)
                    assertEquals(count + 1, team(r).size)
                }
                assertFalse(needsSquad(r))
                assertTrue(covered(r))
            }
            assertTrue(canLaunch)
            assertTrue(atRisk.isEmpty())
            launch()
            runBattle()
            assertEquals(TribeGame.HEARTS, hearts)
            if (index < voyage.waves.lastIndex) {
                assertEquals(TribePage.REPORT, page)
                continueVoyage()
            }
        }
        assertEquals(OrbitResult.WON, result)
        assertEquals(voyage.waves.lastIndex, waveIndex)
        assertEquals("已结算", idleLabel)
        assertEquals(used, minimumFlags)
        assertEquals(used + flags, earned)
        assertTrue(score in 2..3)
        assertTrue(used in voyage.waves.sumOf { it.busiest }..27)
        assertTrue(questions in 1..used)
        assertTrue(questions <= if (harvest == 1) 9 * voyage.waves.size else 5 * voyage.waves.size)
        return questions
    }

    @Test fun everyRouteWorksWithOnlyItsAvailableCounterUnitsAndNewAnswers() {
        assertEquals(20, TribeVoyage.campaign.size)
        val sample = mutableListOf<String>()
        var profile = ""
        for (stage in 1..20) {
            val fresh = TribeGame(stage, 123L, "")
            val answers = fresh.voyageWithCounters()
            val campaign = TribeGame(stage, 123L, profile)
            assertEquals(0, campaign.flags)
            val continued = campaign.voyageWithCounters()
            profile = campaign.profile()
            assertTrue(continued <= answers)
            if (stage == 20) {
                assertEquals(15, answers)
                assertEquals(27, fresh.used)
            }
            sample += "$stage=$continued/$answers"
        }
        println("TRIBE 20/20 intact voyages, carried island / fresh island answers: " + sample.joinToString(" "))
    }

    @Test fun surpriseRoutesAreSeededAndAlwaysPlayableWithThreeSlotsPerLane() {
        val variants = (1L..64L).map {
            val run = TribeGame(TribeVoyage.SURPRISE, it, "").resume()
            run.voyageWithCounters()
            run.voyage
        }
        assertTrue(variants.distinct().size >= 40)
    }

    /** Build through the same prices, hall locks and correct-answer grants as the UI.
     * No profile bytes or rank numbers are patched in. */
    private fun developedHome(): String {
        val g = TribeGame(1, 8L, "")
        fun fund(cost: TribeCost) {
            var count = 0
            while (!g.island.fits(cost)) {
                assertNotNull(g.reward)
                g.earn()
                check(++count < 30)
            }
        }
        val special = listOf(TribeBuilding.CAMP, TribeBuilding.HALL, TribeBuilding.PORT)
        val coast = listOf(TribeBuilding.TOWER, TribeBuilding.LAMP, TribeBuilding.FORGE)
        for (i in 0 until TribeIsland.CELLS) {
            if (i == TribeIsland.HALL) continue
            val building = if (i % 4 == 0) special[i / 4] else coast[i % 4 - 1]
            g.pick(i)
            g.preview(building)
            fund(building.price)
            g.construct(building)
            assertEquals(building, g.island.site(i)?.type)
        }
        assertEquals(11, g.island.buildings)
        for (i in listOf(TribeIsland.HALL) + (0 until TribeIsland.CELLS).filterNot { it == TribeIsland.HALL }) {
            g.pick(i)
            repeat(2) {
                val current = checkNotNull(g.island.site(i))
                fund(current.cost)
                g.improve(current)
            }
            assertEquals(3, g.island.site(i)?.level)
        }
        g.show(TribePage.TRAIN)
        for (unit in TribeUnit.entries) {
            g.selectUnit(unit)
            for (rank in 1 until TribeIsland.MAX_RANK) {
                fund(g.island.tuition(unit))
                g.train(unit, rank)
            }
            assertEquals(TribeIsland.MAX_RANK, g.island.rank(unit))
        }
        return g.resume().profile()
    }

    @Test fun developedIslandStillRequiresMathAndAllTwentyStarTargetsAreAchievable() {
        val profile = developedHome()
        val counts = (1..20).map { stage ->
            val game = TribeGame(stage, 78L, profile)
            val answers = game.voyageWithCounters()
            assertEquals("star target $stage", 3, game.score)
            assertTrue(game.flags in 0 until game.harvest)
            answers
        }
        assertEquals(8, counts.last())
        assertEquals(18, TribeVoyage.campaign.last().thrifty)
        val allShields = TribeGame(20, 78L, profile)
        allShields.voyageWithCounters(shieldsOnly = true)
        assertEquals(21, allShields.used)
        assertEquals(2, allShields.score)
        println("TRIBE 20/20 three-star voyages with trained squads: " + counts.joinToString(" "))
    }

    @Test fun aNewVoyageCannotSailOnBuildingSupportOrFlagsFromThePreviousSave() {
        val home = developedHome()
        for (stage in 1..TribeVoyage.SURPRISE) {
            val g = TribeGame(stage, 20L, home).resume()
            g.show(TribePage.PLAN)
            assertTrue(g.canSail)
            for (row in TribeCoast.entries.indices) {
                g.mark(row)
                g.enemy(row)?.let { g.add(row, it.counter) }
            }
            g.launch()
            g.confirmRisk()
            repeat(TribeGame.FRAMES) { g.advance() }
            assertEquals(TribePage.PLAN, g.page)
            assertEquals(OrbitResult.PLAYING, g.result)
            assertEquals(0, g.assigned)
            assertEquals(0, g.flags)
            assertEquals("先答题拿旗", g.orderAdvice)
            assertNotNull(g.reward)
        }
    }

    @Test fun evenTheBestIslandNeedsMoreThanOneFlagAgainstTheFinalBosses() {
        val g = TribeGame(20, 9L, "")
        g.show(TribePage.PLAN)
        // 19 HP turtle on defence and 20 HP gull on attack need two
        // squads each. All three 21 HP bosses require two as well.
        assertEquals(4 + 4 + 6, g.minimumFlags)
        repeat(5) { g.earn() }
        g.add(0, TribeUnit.RAM)
        g.add(0, TribeUnit.RAM)
        assertEquals(14, g.minimumFlags)
        g.add(0, TribeUnit.RAM)
        assertEquals(15, g.minimumFlags)
        for (r in 1..2) {
            g.mark(r)
            repeat(3) { g.add(r, checkNotNull(g.enemy(r)).counter) }
        }
        assertEquals(19, g.minimumFlags)
        assertEquals("超标·可撤", g.orderAdvice)
        g.launch()
        g.runBattle()
        g.continueVoyage()
        assertEquals(19, g.minimumFlags)
        assertEquals("最多二星", g.orderAdvice)
        assertEquals(0, g.assigned)
    }

    @Test fun oldBuildAndUpgradeButtonsNeverSpendOnAnIdenticalNeighbor() {
        val g = TribeGame(1, 7L, "")
        repeat(9) { g.earn() }
        val tower = TribeBuilding.TOWER
        g.pick(0)
        g.preview(tower)
        g.pick(1)
        g.preview(tower)
        val before = g.bytes()
        g.construct(tower, 0)
        assertArrayEquals(before, g.bytes())
        g.construct(tower, 1)
        g.pick(0)
        g.preview(tower)
        g.construct(tower, 0)
        g.locate(TribeBuilding.HALL)
        g.improve(checkNotNull(g.island.site(g.cell)))
        g.pick(0)
        val first = checkNotNull(g.island.site(0))
        g.pick(1)
        assertEquals(first, g.island.site(1))
        val ready = g.bytes()
        g.improve(first, 0)
        assertArrayEquals(ready, g.bytes())
        g.improve(checkNotNull(g.island.site(1)), 1)
        assertEquals(2, g.island.site(1)?.level)
        assertEquals(1, g.island.site(0)?.level)
    }

    @Test fun repeatedRecycleAndRebuildNeverMintsExtraWoodOrStone() {
        var g = TribeGame(18, 16L, developedHome())
        g.pick(1)
        g.rearrange(recycle = true)
        g.confirmRecycle()
        // The first refund can be capped. Subsequent cycles spend and refund exactly the same costs.
        val reserve = g.stock
        repeat(25) {
            g.preview(TribeBuilding.TOWER)
            g.construct(TribeBuilding.TOWER)
            assertEquals(TribeBuilding.TOWER, g.island.site(1)?.type)
            g.rearrange(recycle = true)
            g = g.resume()
            g.confirmRecycle()
            assertEquals(reserve, g.stock)
        }
        g.locate(TribeBuilding.HALL)
        g.rearrange(recycle = true)
        assertNull(g.decision)
        g.confirmRecycle()
        assertEquals(3, g.island.hall)
    }

    @Test fun noBuildingNoSquadNoVictoryAndNoNegativeCurrency() {
        val g = TribeGame(1, 2L, "")
        g.pick(0)
        g.preview(TribeBuilding.TOWER)
        g.construct(TribeBuilding.TOWER)
        assertNull(g.island.site(0))
        assertEquals(TribeCost(1, 1), g.stock)
        g.show(TribePage.PLAN)
        g.add(0, TribeUnit.SHIELD)
        g.launch()
        assertFalse(g.running)
        assertEquals(0, g.assigned)
        repeat(25) { g.earn() }
        assertNull(g.reward)
        assertEquals(TribeCost(36, 36), g.stock)
        assertEquals(9, g.flags)
        g.add(0, TribeUnit.SHIELD)
        g.launch()
        assertFalse(g.running)
        g.show(TribePage.HOME)
        g.locate(TribeBuilding.TOWER)
        g.construct(TribeBuilding.TOWER)
        val before = g.stock
        g.construct(TribeBuilding.TOWER)
        assertEquals(before, g.stock)
        assertTrue(g.canSail)
        g.show(TribePage.PLAN)
        g.withdraw(0, 0)
        assertEquals(9, g.flags)
        g.launch()
        assertFalse(g.running)
        assertEquals(TribePage.PLAN, g.page)
    }

    @Test fun upgradingAndSwappingAPlotChangesItsActualCoastWithoutDuplicatingAnything() {
        val g = TribeGame(4, 2L, "")
        repeat(20) { g.earn() }
        val island = g.island
        val hall = checkNotNull(island.site(TribeIsland.HALL))
        g.locate(TribeBuilding.HALL)
        g.improve(hall)
        assertEquals(1, island.hall)
        g.locate(TribeBuilding.MILL)
        g.construct(TribeBuilding.MILL)
        g.locate(TribeBuilding.TOWER)
        g.construct(TribeBuilding.TOWER)
        val tower = g.cell
        assertEquals(2, island.buildings)
        assertEquals(3, island.income.wood)
        assertEquals(2, island.support(0, TribeFoe.CLAW, true))
        g.locate(TribeBuilding.HALL)
        g.improve(hall)
        g.improve(hall)
        assertEquals(2, island.hall)
        g.pick(tower)
        val original = checkNotNull(island.site(tower))
        g.improve(original)
        assertEquals(3, island.support(0, TribeFoe.CLAW, true))
        g.rearrange(recycle = false)
        g.pick(TribeIsland.HALL)
        assertEquals(TribeDecision.MOVE, g.decision)
        val restored = g.resume()
        restored.pick(8)
        assertNull(restored.decision)
        assertEquals(3, restored.island.support(2, TribeFoe.CLAW, true))
        assertEquals(0, restored.island.support(0, TribeFoe.CLAW, true))
        restored.rearrange(recycle = false)
        restored.pick(0)
        assertEquals(TribeBuilding.MILL, restored.island.site(8)?.type)
        assertEquals(TribeBuilding.TOWER, restored.island.site(0)?.type)
        assertNotNull(restored.island.buildReason(10, TribeBuilding.MILL))
        restored.rearrange(recycle = true)
        assertTrue(restored.cancel())
        assertEquals(2, restored.island.buildings)
        val before = restored.stock
        val refund = restored.island.accepted(checkNotNull(restored.island.site(0)).refund)
        restored.rearrange(recycle = true)
        restored.confirmRecycle()
        restored.confirmRecycle()
        assertEquals(before + refund, restored.stock)
        assertEquals(1, restored.island.buildings)
        assertNull(restored.island.site(0))
    }

    @Test fun permanentTrainingRequiresTheRightBarracksAndNeverGrantsFreeFlags() {
        val g = TribeGame(2, 3L, "")
        repeat(22) { g.earn() }
        g.show(TribePage.TRAIN)
        g.train(TribeUnit.SHIELD, 1)
        assertEquals(1, g.island.rank(TribeUnit.SHIELD))
        g.locate(TribeBuilding.CAMP)
        g.construct(TribeBuilding.CAMP)
        g.show(TribePage.TRAIN)
        g.train(TribeUnit.SHIELD, 1)
        g.train(TribeUnit.SHIELD, 2)
        assertEquals(2, g.island.rank(TribeUnit.SHIELD))
        g.locate(TribeBuilding.CAMP)
        g.rearrange(recycle = true)
        g.confirmRecycle()
        val replay = TribeGame(5, 3L, g.profile())
        assertEquals(2, replay.island.rank(TribeUnit.SHIELD))
        assertEquals(0, replay.flags)
        assertEquals(0, replay.assigned)
        replay.show(TribePage.PLAN)
        replay.launch()
        assertFalse(replay.running)
    }

    @Test fun lastSlotAndRefundsRecomputePositionBonusAndRejectStaleLaneSelection() {
        val g = TribeGame(2, 4L, "")
        g.show(TribePage.PLAN)
        repeat(12) { g.earn() }
        g.mark(1)
        g.add(0, TribeUnit.RAM)
        g.add(2, TribeUnit.SHIELD)
        assertEquals(0, g.assigned)
        g.add(1, TribeUnit.SHIELD)
        assertTrue(g.nextExceedsBudget(1))
        assertEquals("撤回换弓手", g.orderAdvice)
        assertEquals(2, g.minimumFlags)
        g.add(1, TribeUnit.ARCHER)
        assertEquals(3, g.minimumFlags)
        assertEquals(17, g.strength(1))
        assertEquals(3, g.combo(1, 1, TribeUnit.ARCHER))
        g.withdraw(1, 0)
        assertEquals(7, g.strength(1))
        assertFalse(g.nextExceedsBudget(1))
        assertEquals(2, g.minimumFlags)
        g.add(1, TribeUnit.ARCHER)
        g.add(1, TribeUnit.ARCHER)
        g.add(1, TribeUnit.SHIELD)
        assertEquals(1, g.assigned)
        assertEquals(8, g.flags)
        g.earn()
        assertEquals(8, g.flags)
        g.launch()
        assertFalse(g.running)
        assertEquals(2, g.lane)
        g.withdraw(1, 0)
        assertEquals(8, g.flags)
        g.add(2, TribeUnit.SHIELD)
        g.launch()
        assertTrue(g.running)
        g.runBattle()
        assertEquals(OrbitResult.WON, g.result)
        assertEquals(3, g.score)
    }

    @Test fun firstIslandGuideNeedsOneCorrectAnswerAndNeverPaysForAPreview() {
        val start = TribeGame(1, 8L, "")
        assertEquals(TribeHomeStep.GATHER, start.homeStep)
        assertEquals(TribeCost(1, 1), start.stock)
        assertEquals(0, start.island.buildings)
        assertEquals("已用 1/12 格", start.island.plotLabel)
        start.show(TribePage.PLAN)
        assertNull(start.homeStep)
        assertFalse(start.canSail)
        start.add(0, TribeUnit.SHIELD)
        assertEquals(0, start.assigned)
        start.show(TribePage.HOME)
        val run = OrbitSession(start, BattleRandom(21))
        assertTrue(run.open(GameSettings(), 0))
        val prompt = checkNotNull(run.pending)
        val answer = prompt.problem.answer.toDouble()
        assertEquals(AttemptOutcome.RETRY, run.answer(prompt, answer + 1, 100))
        assertEquals(TribeHomeStep.GATHER, start.homeStep)
        assertEquals(AttemptOutcome.CORRECT_AFTER_RETRY, run.answer(prompt, answer, 200))
        assertEquals(1, run.answered)
        assertEquals(TribeHomeStep.NORTH, start.homeStep)
        assertEquals(TribeCost(3, 3), start.stock)
        start.locate(TribeBuilding.TOWER)
        val preview = start.resume()
        assertEquals(0, preview.cell)
        assertEquals(TribeBuilding.TOWER, preview.recipe)
        assertNull(preview.homeStep)
        assertNull(preview.island.site(0))
        assertTrue(preview.cancel())
        preview.construct(TribeBuilding.TOWER)
        assertEquals(TribeCost(3, 3), preview.stock)
        assertTrue(preview.cancel())
        assertEquals(TribeHomeStep.NORTH, preview.homeStep)
        preview.locate(TribeBuilding.TOWER)
        preview.construct(TribeBuilding.TOWER)
        val built = preview.resume()
        assertEquals(TribeCost(1, 1), built.stock)
        assertEquals(1, built.flags)
        assertEquals(TribeHomeStep.PLAN, built.homeStep)
        assertEquals(1, built.island.buildings)
        assertEquals("已用 2/12 格", built.island.plotLabel)
        assertTrue(built.canSail)
        built.show(TribePage.PLAN)
        built.add(0, TribeUnit.SHIELD)
        built.show(TribePage.HOME)
        assertNull(built.homeStep) // The flag has already been spent on the right squad.
        built.show(TribePage.PLAN)
        built.launch()
        built.runBattle()
        assertEquals(3, built.score)
    }

    @Test fun aRetainedIslandDoesNotAskForTheSameSuppliesOrAssumeFlagsCarryOver() {
        val stocked = TribeGame(1, 4L, "")
        stocked.earn()
        val replay = TribeGame(1, 5L, stocked.profile())
        assertEquals(TribeHomeStep.NORTH, replay.homeStep)
        replay.locate(TribeBuilding.TOWER)
        replay.construct(TribeBuilding.TOWER)
        assertEquals(TribeHomeStep.FLAG, replay.homeStep)
        val built = TribeGame(1, 6L, replay.profile())
        assertEquals(TribeHomeStep.FLAG, built.homeStep)
        built.earn()
        assertEquals(TribeHomeStep.PLAN, built.homeStep)
        assertNull(TribeGame(2, 7L, built.profile()).homeStep)
    }

    @Test fun firstShieldEndsRecruitmentEvenAfterResumeAndWithdrawRestoresIt() {
        val first = TribeGame(1, 5L, "")
        repeat(2) { first.earn() }
        first.locate(TribeBuilding.TOWER)
        first.construct(TribeBuilding.TOWER)
        first.show(TribePage.PLAN)
        first.add(0, TribeUnit.SHIELD)
        val g = first.resume()
        assertEquals(11, g.strength(0))
        assertTrue(g.covered(0))
        assertFalse(g.needsSquad(0))
        assertEquals(g.voyage.thrifty, g.committed)
        val before = g.bytes()
        for (unit in TribeUnit.entries) g.add(0, unit)
        assertArrayEquals(before, g.bytes())
        g.withdraw(0, 0)
        assertEquals(2, g.flags)
        assertTrue(g.needsSquad(0))
        g.add(0, TribeUnit.SHIELD)
        g.launch()
        g.runBattle()
        assertEquals(1, g.used)
        assertEquals(3, g.score)
    }

    @Test fun twoFlagsNeverOverflowOrDuplicateAndWeakRepeatsCanBeReplaced() {
        val g = TribeGame(20, 12L, "")
        assertEquals(2, g.gainFlag)
        g.earn()
        assertEquals(TribeCost(5, 5), g.stock)
        assertEquals(2, g.flags)
        g.locate(TribeBuilding.MILL)
        g.construct(TribeBuilding.MILL)
        assertEquals(TribeCost(6, 4), g.collection)
        g.show(TribePage.PLAN)
        repeat(3) { g.earn() }
        g.add(0, TribeUnit.ARCHER)
        assertEquals(-2, g.combo(0, 1, TribeUnit.ARCHER))
        assertEquals(3, g.combo(0, 1, TribeUnit.RAM))
        assertEquals(1, g.gainFlag)
        g.earn()
        assertEquals(0, g.gainFlag)
        repeat(4) { g.add(0, TribeUnit.ARCHER) }
        assertFalse(g.needsSquad(0))
        assertFalse(g.covered(0))
        assertEquals(5, g.strength(0))
        assertEquals(3, g.assigned)
        assertEquals(6, g.flags)
        val stored = g.resume()
        repeat(3) { stored.withdraw(0, 0) }
        assertEquals(9, stored.flags)
        repeat(3) { stored.add(0, TribeUnit.RAM) }
        assertEquals(21, stored.strength(0))
        assertTrue(stored.covered(0))
        assertEquals(9, stored.flags + stored.assigned)
    }

    @Test fun oldCommittedSortieFinishesWithItsOriginalStrength() {
        val g = TribeGame(2, 23L, "")
        repeat(3) { g.earn() }
        g.show(TribePage.PLAN)
        g.add(1, TribeUnit.SHIELD)
        g.add(1, TribeUnit.ARCHER)
        g.mark(2)
        g.add(2, TribeUnit.SHIELD)
        assertTrue(g.overBudget)
        assertEquals(17, g.strength(1))
        g.launch()
        val checkpoint = g.bytes().also { it[0] = 1 }
        val old = TribeGame.load(2, BattleReader(ByteArrayInputStream(checkpoint))).resume()
        assertEquals(14, old.strength(1))
        old.runBattle()
        assertEquals(2, old.score)
        assertEquals(2, old.bytes().first().toInt())
    }

    @Test fun oneUnderpoweredCoastCanBeReinforcedWithoutReplayingItsNeighbor() {
        var g = TribeGame(2, 1L, "")
        g.show(TribePage.PLAN)
        repeat(3) { g.earn() }
        g.add(1, TribeUnit.SHIELD)
        g.mark(2)
        g.add(2, TribeUnit.SHIELD)
        g.launch()
        assertEquals(TribeDecision.RISK, g.decision)
        assertTrue(g.cancel())
        assertEquals(2, g.assigned)
        g.launch()
        g = g.resume()
        g.confirmRisk()
        var previous = g.hp(1)
        while (g.running) {
            g = g.resume()
            val same = g.bytes()
            g.withdraw(2, 0)
            g.add(2, TribeUnit.SHIELD)
            g.show(TribePage.HOME)
            g.earn()
            assertArrayEquals(same, g.bytes())
            g.advance()
            assertTrue(g.visibleHp(1) <= previous)
            previous = g.visibleHp(1)
        }
        assertEquals(TribePage.REPORT, g.page)
        assertEquals(2, g.hearts)
        assertEquals(2, g.hp(1))
        assertEquals(0, g.hp(2))
        assertEquals(1, g.flags)
        g = g.resume()
        g.continueVoyage()
        g.mark(2)
        assertEquals(1, g.lane)
        assertEquals("点兵种派兵", g.orderAdvice)
        g.add(1, TribeUnit.ARCHER)
        assertEquals("点兵撤回", g.orderAdvice)
        g.launch()
        g.runBattle()
        assertEquals(OrbitResult.WON, g.result)
        assertEquals(1, g.score)
    }

    @Test fun lethalSortieNeedsExplicitConfirmationAndNeverErodesPermanentProgress() {
        val g = TribeGame(20, 45L, "")
        repeat(3) { g.earn() }
        g.pick(0)
        g.preview(TribeBuilding.WALL)
        g.construct(TribeBuilding.WALL)
        val profile = g.profile()
        g.show(TribePage.PLAN)
        for (row in 0..2) {
            g.mark(row)
            g.add(row, TribeUnit.ARCHER)
        }
        assertEquals(3, g.atRisk.size)
        g.launch()
        assertEquals(TribeDecision.RISK, g.decision)
        g.launch()
        assertFalse(g.running)
        g.confirmRisk()
        g.runBattle()
        assertEquals(OrbitResult.LOST, g.result)
        assertEquals(0, g.hearts)
        assertEquals("已结算", g.idleLabel)
        assertEquals(0, g.waveIndex)
        val ended = g.resume().bytes()
        g.advance()
        g.continueVoyage()
        g.earn()
        g.launch()
        assertArrayEquals(ended, g.bytes())
        assertEquals(profile, g.profile())
        assertNull(g.reward)
    }

    @Test fun damagedResourcesOrInvalidMissionAreNotSilentlyAccepted() {
        val profile = TribeIsland.read("").encode()
        assertTrue(runCatching { TribeIsland.read(profile.dropLast(9)) }.isFailure)
        assertTrue(runCatching { TribeIsland.read("bad!") }.isFailure)
        assertTrue(runCatching { TribeGame(0, 0L, "") }.isFailure)
    }
}
