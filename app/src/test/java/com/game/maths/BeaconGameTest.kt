package com.game.maths

import com.game.maths.BeaconFoe.*
import com.game.maths.BeaconKind.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.abs

class BeaconGameTest {
    private fun BeaconGame.bytes(): ByteArray {
        val stream = ByteArrayOutputStream()
        save(BattleWriter(stream))
        return stream.toByteArray()
    }

    private fun BeaconGame.resume(): BeaconGame {
        val bytes = bytes()
        val input = BattleReader(ByteArrayInputStream(bytes))
        return BeaconGame.load(stage, input).also {
            assertEquals(0, input.available())
            assertArrayEquals(bytes, it.bytes())
        }
    }

    private fun BeaconGame.build(kind: BeaconKind, cell: Int) {
        val before = battle.crystals
        choose(kind)
        tap(cell)
        assertEquals(kind, battle.towers[cell]?.kind)
        assertEquals(before - kind.price, battle.crystals)
        assertNull(card)
    }

    @Test fun shortSplitWindowKeepsTheTowerCardsOutOfTheFixedControls() {
        // 395 x 320, minus the 52 dp HUD and 4 dp of padding on each edge.
        for (height in listOf(249f, 260f, 300f, 360f)) {
            val panel = requireNotNull(beaconBottomPanel(387f, height))
            assertTrue(panel.split)
            val inside = height - panel.fieldHeight - 6f - 8f
            assertTrue(inside >= 48f * 2 + 3f) // Guide and launch, on the right.
            assertTrue(inside >= 20f * 2 + 4f + 48f) // Two-line hint and cards, on the left.
        }
        assertNull(beaconBottomPanel(560f, 260f))
        assertNull(beaconBottomPanel(1272f, 728f))
        assertFalse(requireNotNull(beaconBottomPanel(387f, 600f)).split)
    }

    @Test fun buildMarkersMatchStartingTowerRangeOnEveryMapEvenAfterClearing() {
        for (map in BeaconStages.all + BeaconStages.originalOpening) {
            for (i in 0 until BEACON_SIZE) {
                val expected = map.towers.filter { kind ->
                    i !in map.path && map.path.any { BeaconTower(i, kind).covers(beaconPoints[it]) }
                }
                assertEquals("${map.name} · $i", expected, map.reachesRoad[i])
            }
        }
        val first = BeaconGame(1, 10)
        for (corner in listOf(21, 27)) {
            assertTrue(first.towerChoices(corner).isEmpty())
            first.tap(corner)
            assertNull(first.visiblePreview)
            assertTrue("不能建塔" in first.hint)
        }
    }

    @Test fun clearingRockCanPayWithoutOpeningAnUnreachableSite() {
        val game = BeaconGame(3, 10)
        game.earn()
        game.build(ARROW, 19) // F3 reaches the G2 rock, but G2 cannot reach the road.
        game.tap(13)
        repeat(180) { game.advance() }
        assertEquals(4, game.battle.crystals)
        assertNull(game.battle.blocks[13])
        assertTrue(game.towerChoices(13).isEmpty())
        game.tap(13)
        val old = game.resume()
        assertEquals(13, old.preview)
        assertNull(old.visiblePreview)
        assertTrue("不能建塔" in old.hint)
        old.choose(ARROW)
        old.tap(13)
        assertTrue("不能建塔" in old.hint)
        assertEquals(4, old.battle.crystals)
        assertNull(old.battle.towers[13])
    }

    @Test fun distantSitesOfferOnlyTheUnlockedLongRangeTowers() {
        for ((stage, cell) in listOf(8 to 6, 9 to 13, 12 to 20, 17 to 21)) {
            val game = BeaconGame(stage, 12)
            assertTrue(game.towerChoices(cell).isEmpty())
            game.battle.blocks.remove(cell)
            val choices = if (stage < 10) listOf(RAY, FORK) else listOf(RAY, FORK, WIND)
            assertEquals(choices, game.towerChoices(cell))
            game.tap(cell)
            assertEquals(cell, game.visiblePreview)
            for (kind in BeaconKind.entries) assertEquals(kind in choices, kind.title in game.hint)
            game.choose(ICE)
            assertNull(game.visiblePreview)
            assertTrue("射程不够" in game.hint)
            game.earn()
            game.tap(cell)
            assertEquals(6, game.battle.crystals)
            assertNull(game.battle.towers[cell])
            game.build(RAY, cell)
            assertEquals(RAY, game.resume().battle.towers[cell]?.kind)
        }
    }

    @Test fun oldLampNoticeUsesTheNewNameWithoutRewritingTheCheckpoint() {
        val game = BeaconGame(1, 0)
        game.earn()
        game.build(ARROW, (0 until BEACON_SIZE).first { game.canPlace(ARROW, it) })
        game.battle.note("保护这盏星灯")
        val resumed = game.resume()
        assertEquals("保护这盏灯笼", resumed.hint)
        assertEquals("保护这盏星灯", resumed.battle.notice)
    }

    @Test fun theGuideAndTowerCardsOnlyRecommendAvailableCountersIncludingOldOpeningSaves() {
        for (map in BeaconStages.all + BeaconStages.originalOpening) {
            val tips = BeaconFoe.entries.map(map::enemyTip) + BeaconKind.entries.map(map::towerTip)
            for (tip in tips) {
                for (locked in BeaconKind.entries - map.towers.toSet()) {
                    assertFalse("${map.name} · $tip", locked.title in tip)
                }
                if (BOMB !in map.towers) assertFalse("${map.name} · $tip", "群攻" in tip)
            }
            if (WIND !in map.towers) assertTrue("快箭" in map.enemyTip(FROST))
            else assertTrue("风轮" in map.enemyTip(FROST))
            if (BOMB in map.towers && RAY !in map.towers) assertTrue("焰果" in map.enemyTip(SHELL))
            if (RAY in map.towers) assertTrue("棱镜" in map.enemyTip(SHELL))
        }
    }

    @Test fun theLastBreachUsesTheSamePlayableAdviceAsTheGuide() {
        for ((stage, foe) in listOf(4 to SHELL, 7 to FROST, 8 to FROST, 9 to FROST)) {
            val game = BeaconGame(stage, 2L)
            game.earn()
            val end = beaconPoints[game.map.end]
            game.build(ARROW, (0 until BEACON_SIZE).first { game.canPlace(ARROW, it) && !BeaconTower(it, ARROW).covers(end) })
            game.launch()
            val b = game.battle
            b.spawned = b.script.size
            b.lives = 1
            b.enemies += b.make(foe, 0).apply { distance = road.length - .001f }
            game.advance()
            assertEquals(OrbitResult.LOST, game.result)
            assertEquals(foe, b.breach)
            assertTrue(game.summary.contains(game.map.enemyTip(foe)))
            assertEquals(game.summary, game.resume().summary)
        }
    }

    @Test fun everyRouteIsContinuousAndEveryObjectCanBeReachedFromABuildableCell() {
        assertEquals(20, BeaconWorld.stages.count { !it.bonus })
        assertEquals(2, BeaconWorld.stages.count { it.bonus })
        for (stage in BeaconStages.all.indices) {
            val g = BeaconGame(stage + 1, 0)
            val map = g.map
            for (lane in map.roads) {
                assertEquals(map.end, lane.cells.last())
                assertEquals(lane.cells.size, lane.cells.distinct().size)
                for ((a, b) in lane.cells.zipWithNext()) {
                    val dx = abs(a % BEACON_W - b % BEACON_W)
                    val dy = abs(a / BEACON_W - b / BEACON_W)
                    assertEquals(1, dx + dy)
                }
                assertEquals(beaconPoints[lane.cells.first()], lane.point(-1f))
                assertEquals(beaconPoints[map.end], lane.point(999f))
            }
            if (map.roads.size == 2) {
                val (a, b) = map.roads.map { it.cells }
                val merge = a.first { it in b }
                assertEquals(a.drop(a.indexOf(merge)), b.drop(b.indexOf(merge)))
            }
            assertTrue(map.blocks.keys.intersect(map.path).isEmpty())
            val candidates = map.towers.flatMap { kind ->
                (0 until BEACON_SIZE).filter { g.canPlace(kind, it) }.map { BeaconTower(it, kind) }
            }
            assertTrue(candidates.count { it.kind == ARROW } >= 3)
            for (i in map.blocks.keys) {
                assertTrue("Unreachable obstacle in ${map.name} at $i", candidates.any { it.covers(beaconPoints[i]) })
            }
        }
    }

    @Test fun invalidPlacementAndSelectionCannotSpendOrLaunchAndWaveFundingIsBounded() {
        val g = BeaconGame(1, 1)
        g.launch()
        assertFalse(g.running)
        g.choose(RAY)
        assertNull(g.card)
        g.choose(ARROW)
        g.tap(0)
        assertEquals(0, g.preview)
        assertEquals(2, g.battle.crystals)
        g.earn()
        for (bad in listOf(-1, g.map.path.first(), g.map.blocks.keys.first(), BEACON_SIZE)) {
            g.tap(bad)
            assertEquals(ARROW, g.card)
            assertEquals(6, g.battle.crystals)
            assertTrue(g.battle.towers.isEmpty())
        }
        assertTrue(g.cancel())
        assertNull(g.card)
        g.launch()
        assertFalse(g.running)
        repeat(10) { g.earn() }
        assertEquals(10, g.battle.crystals)
        assertNull(g.reward)
        g.build(ARROW, 0)
        g.choose(ICE)
        g.tap(0)
        assertEquals(6, g.battle.crystals)
        assertEquals(ARROW, g.battle.towers[0]?.kind)
        g.choose(ICE)
        assertNull(g.card)
        g.launch()
        assertTrue(g.battle.live)
        repeat(3) { g.advance() }
        val before = g.bytes()
        g.launch()
        g.earn()
        assertArrayEquals(before, g.bytes())
    }

    @Test fun startWorksFromUpgradedTowerButCannotDismissOrBypassASale() {
        val g = BeaconGame(1, 17)
        repeat(2) { g.earn() }
        val cell = 2 * BEACON_W + 1
        g.build(ARROW, cell)
        g.tap(cell)
        g.upgrade(cell, 1)
        assertEquals(2, g.tower?.level)
        assertEquals(2, g.battle.crystals)
        assertTrue(g.ready)
        g.offerSale(cell)
        assertTrue(g.sale)
        assertFalse(g.ready)
        val pending = g.bytes()
        g.launch()
        g.speed()
        assertArrayEquals(pending, g.bytes())
        assertTrue(g.cancel())
        assertTrue(g.ready)
        assertEquals(cell, g.towerCell)
        g.launch()
        assertTrue(g.battle.live)
        assertFalse(g.ready)
        assertNull(g.towerCell)
        assertEquals(2, g.battle.towers[cell]?.level)
        val started = g.bytes()
        g.launch()
        assertArrayEquals(started, g.bytes())
    }

    @Test fun anUnpaidPreviewKeepsThePadEmptyAndGivesActionableFeedback() {
        val g = BeaconGame(1, 8)
        g.choose(ARROW)
        g.tap(g.map.path.first())
        assertTrue(g.hint.contains("道路"))
        g.tap(1)
        assertTrue(g.hint.contains("障碍"))
        g.tap(10)
        assertTrue(g.hint.contains("差 2"))
        assertEquals(10, g.preview)
        g.earn()
        assertTrue(g.hint.contains("再点"))
        g.launch()
        assertFalse(g.running)
        assertEquals(6, g.battle.crystals)
        assertTrue(g.battle.towers.isEmpty())
        g.tap(10)
        g.tap(10)
        assertEquals(1, g.battle.towers.size)
        assertEquals(2, g.battle.crystals)
        assertEquals(10, g.towerCell)
        assertTrue(g.cancel())
        g.launch()
        g.launch()
        assertTrue(g.battle.live)
        assertFalse(g.doubleSpeed)
    }

    @Test fun holdingAnUnpaidPreviewOrAnObstacleThroughSalvageNeverBuysATower() {
        val g = BeaconGame(1, 17)
        g.earn()
        g.build(ARROW, 26) // F4 can reach both the road and the treasure chest on F3.
        g.tap(19)
        g.choose(ICE)
        assertTrue(g.battle.breaking)
        assertTrue(g.battle.crystals < ICE.price)
        assertFalse(g.canPlace(ICE, 19))
        assertTrue(g.canPlace(ICE, 10))
        repeat(100) { g.advance() }
        assertEquals(6, g.battle.crystals)
        assertTrue(g.canPlace(ICE, 19))
        val paidOut = g.bytes()
        g.tap(10, ICE, allowBuild = false)
        g.tap(19, ICE, allowBuild = false)
        assertArrayEquals(paidOut, g.bytes())
        g.choose(ARROW)
        g.tap(10, ICE, allowBuild = true)
        assertEquals(6, g.battle.crystals)
        repeat(2) { g.tap(10, ARROW, allowBuild = true) }
        assertEquals(ARROW, g.battle.towers.getValue(10).kind)
        assertEquals(2, g.battle.crystals)
        assertNull(g.towerCell)
    }

    @Test fun oneAnswerPerWaveCanFundASuccessfulUpgradeButNotAnIdleSingleArrow() {
        for ((stage, pad) in listOf(1 to 10, 2 to 19)) {
            for (seed in 0L..15L) {
                // D2 and F3 were former single-tower wins. Test the same
                // setup with no further action, one upgrade or a second tower.
                for (plan in 0..(if (stage == 1) 2 else 1)) {
                    val g = BeaconGame(stage, seed)
                    val run = OrbitSession(g, BattleRandom(seed + 4))
                    val settings = GameSettings()
                    while (g.result == OrbitResult.PLAYING) {
                        val wave = g.battle.wave
                        val now = wave * 20_000L
                        assertTrue(run.open(settings, now))
                        val q = run.pending!!
                        assertEquals(AttemptOutcome.CORRECT, run.answer(q, q.problem.answer.toDouble(), now + 1000))
                        if (wave == 1) g.build(ARROW, pad)
                        if (wave == 2) {
                            assertTrue(g.hint.contains("升级"))
                            if (plan == 1) {
                                g.tap(pad)
                                g.upgrade(pad, 1)
                                assertEquals(2, g.tower!!.level)
                                g.cancel()
                            } else if (plan == 2) g.build(ARROW, 15)
                        }
                        g.launch()
                        assertTrue(g.battle.live)
                        var ticks = 0
                        while (g.running) {
                            g.advance()
                            assertTrue(++ticks < 1500)
                        }
                        if (stage == 1 && wave == 1) {
                            assertEquals(3, g.battle.crystals)
                            assertTrue(g.hint.contains("晶石 +1"))
                        }
                    }
                    assertEquals(3, run.answered)
                    assertEquals("stage $stage seed $seed plan $plan",
                        if (plan == 0) OrbitResult.LOST else OrbitResult.WON, g.result)
                    if (plan != 0) assertEquals(g.map.hearts, g.battle.lives)
                }
            }
            println("Beacon $stage: 16/16 one-upgrade wins, 0/16 idle single-arrow wins")
        }
    }

    @Test fun legacyOpeningResumesWithTheSameWaveTimingsAndExistingHealth() {
        for (stage in 1..2) {
            val g = BeaconGame(stage, 50, originalOpening = true)
            g.earn()
            g.build(ARROW, if (stage == 1) 10 else 19)
            g.launch()
            repeat(12) { g.advance() }
            val restored = g.resume()
            assertSame(BeaconStages.originalOpening[stage - 1], restored.map)
            assertNotSame(BeaconGame(stage, 50).map, restored.map)
            repeat(400) { g.advance(); restored.advance() }
            assertArrayEquals(g.bytes(), restored.bytes())
            assertEquals(2, restored.battle.wave)
        }
    }

    @Test fun salvagePausesForGuidePersistsItsProgressAndAwardsTheDropExactlyOnce() {
        var g = BeaconGame(1, 17)
        g.earn()
        g.build(ARROW, 0)
        g.tap(1)
        assertTrue(g.running)
        g.advance()
        assertTrue(g.impactCount > 0)
        assertTrue(g.battle.blocks.getValue(1).hp < BeaconBlock.VINE.hp)
        assertTrue(g.battle.enemies.isEmpty())
        g.guide(true)
        assertFalse(g.running)
        assertNull(g.reward)
        val frozen = g.bytes()
        repeat(80) { g.advance() }
        g.earn()
        assertArrayEquals(frozen, g.bytes())
        g = g.resume()
        assertTrue(g.cancel())
        repeat(100) { g.advance() }
        assertFalse(g.running)
        assertEquals(3, g.battle.crystals)
        assertNull(g.battle.blocks[1])
        assertNull(g.battle.markedCell)
        g.earn()
        g.build(ICE, 1)
        assertEquals(3, g.battle.crystals)
        assertEquals(1, g.battle.cleared)
        val reopened = g.resume()
        assertNull(reopened.battle.blocks[1])
        assertEquals(ICE, reopened.battle.towers.getValue(1).kind)
    }

    @Test fun upgradeAndTwoStepSaleIgnoreStaleInputsAndDoNotMoveOtherTowers() {
        var g = BeaconGame(1, 77)
        g.earn()
        g.earn()
        g.build(ARROW, 0)
        g.tap(0)
        g.upgrade(0, 1)
        g.upgrade(0, 1)
        assertEquals(2, g.tower!!.level)
        assertEquals(2, g.battle.crystals)
        g.changeAim(0)
        assertEquals(BeaconAim.STRONG, g.tower!!.aim)
        g.sell(0)
        assertNotNull(g.tower)
        g.offerSale(0)
        assertTrue(g.sale)
        assertTrue(g.cancel())
        g.sell(0)
        assertNotNull(g.tower)
        g.offerSale(0)
        g = g.resume()
        g.sell(0)
        g.sell(0)
        assertEquals(10, g.battle.crystals)
        assertNull(g.tower)
        g.build(ARROW, 0)
        g.tap(1)
        g.advance()
        g.tap(0)
        assertEquals(3, g.tower!!.refund)
        g.offerSale(0)
        assertFalse(g.running)
        g.sell(0)
        assertEquals(9, g.battle.crystals)
        assertNull(g.battle.markedCell)
    }

    @Test fun targetOverrideHasRangePriorityAndDeadUnitsCannotSoakShots() {
        val b = BeaconGame(1, 6).battle
        val tower = BeaconTower(0, ARROW)
        val front = b.make(PUFF, 0).apply { distance = 1f }
        val strong = b.make(SHELL, 0).apply { distance = .1f }
        val fast = b.make(RUNNER, 0).apply { distance = .25f }
        b.enemies.addAll(listOf(front, strong, fast))
        assertSame(front, b.target(tower))
        tower.aim = BeaconAim.STRONG
        assertSame(strong, b.target(tower))
        tower.aim = BeaconAim.FAST
        assertSame(fast, b.target(tower))
        b.markedId = strong.id
        assertSame(strong, b.target(tower))
        strong.distance = 5f
        assertSame(fast, b.target(tower))
        fast.hp = 0
        assertSame(front, b.target(tower))
    }

    @Test fun armorColdResistanceKnockbackImmunityAndClusterDamageMatchTheGuide() {
        val b = BeaconGame(15, 3).battle
        val target = b.make(SHELL, 0).apply { distance = 1.2f }
        b.hit(BeaconTower(0, ARROW), target)
        assertEquals(3, target.maxHp - target.hp)
        b.hit(BeaconTower(0, RAY), target)
        assertEquals(21, target.maxHp - target.hp)
        b.hit(BeaconTower(0, BOMB), target)
        assertEquals(29, target.maxHp - target.hp)
        val cold = b.make(FROST, 0)
        b.hit(BeaconTower(0, ICE), cold)
        assertEquals(0, cold.slow)
        b.hit(BeaconTower(0, ICE), target)
        assertEquals(30, target.maxHp - target.hp)
        assertEquals(32, target.slow)
        b.hit(BeaconTower(0, WIND), target)
        val pushed = target.distance
        b.hit(BeaconTower(0, WIND), target)
        assertTrue(pushed < 1.2f)
        assertEquals(pushed, target.distance, .0001f)
        repeat(4) { i -> b.enemies += b.make(PUFF, 0).apply { distance = .24f * i } }
        b.hit(BeaconTower(0, FORK), b.enemies.first())
        assertEquals(3, b.enemies.count { it.hp < it.maxHp })
        b.hit(BeaconTower(0, BOMB), b.enemies.first())
        assertEquals(4, b.enemies.count { it.hp < it.maxHp })
    }

    @Test fun blastAndHealingIncludeTheirLastFractionOfACellWithoutLeakingBeyondIt() {
        val b = BeaconGame(1, 31).battle
        val target = b.make(PUFF, 0)
        val edge = b.make(PUFF, 0).apply { distance = 1f }
        val far = b.make(PUFF, 0).apply { distance = 1.01f }
        b.enemies += listOf(target, edge, far)
        b.hit(BeaconTower(0, BOMB), target)
        assertEquals(target.hp, edge.hp)
        assertEquals(far.maxHp, far.hp)
        val healer = b.make(MENDER, 0).apply { age = 39 }
        b.enemies += healer
        edge.distance = 1.5f
        far.distance = 1.51f
        far.hp = edge.hp
        val injured = edge.hp
        b.start()
        b.spawned = b.script.size
        b.tick()
        assertEquals(injured + 12, edge.hp)
        assertEquals(injured, far.hp)
    }

    @Test fun splittingDoesNotClearTheWaveAndALeakingChiefAlwaysExtinguishesTheLamp() {
        val g = BeaconGame(20, 4)
        g.earn()
        val b = g.battle
        b.start()
        b.spawned = b.script.size
        b.enemies += b.make(TWIN, 0).apply { hp = 0; distance = 1.8f }
        g.advance()
        assertEquals(2, b.enemies.size)
        assertTrue(b.enemies.all { it.kind == DROP })
        assertTrue(b.live)
        assertEquals(1, b.kills)
        b.enemies += b.make(CHIEF, 1).apply { distance = road.length - .001f }
        g.advance()
        assertEquals(OrbitResult.LOST, g.result)
        assertEquals(0, b.lives)
        assertFalse(g.running)
        assertNull(g.reward)
    }

    @Test fun theLastFrameNeverOffersAnotherWaveEvenAtDoubleSpeedOrAfterReload() {
        for (fast in listOf(false, true)) for (win in listOf(false, true)) {
            val g = BeaconGame(1, 23)
            val b = g.battle
            b.wave = g.map.waves.size
            g.earn()
            g.build(ARROW, 10)
            if (fast) g.speed()
            g.launch()
            b.spawned = b.script.size
            val tower = b.towers.getValue(10)
            val last = b.make(b.script.last(), 0)
            b.enemies += last
            if (win) {
                last.distance = last.road.cells.indexOfFirst { tower.covers(beaconPoints[it]) }.toFloat()
                last.hp = 1
            } else {
                b.lives = 1
                tower.cooldown = 5
                last.distance = last.road.length - .001f
            }
            g.advance()
            assertEquals(1, b.clock)
            for (done in listOf(g, g.resume())) {
                assertEquals(if (win) OrbitResult.WON else OrbitResult.LOST, done.result)
                assertTrue(done.status.startsWith(if (win) "守住" else "失守"))
                assertTrue(done.hint.contains(if (win) "守住" else "灯笼"))
                assertFalse(done.ready)
                assertNull(done.reward)
                val end = done.bytes()
                done.launch()
                done.earn()
                done.speed()
                done.advance()
                assertArrayEquals(end, done.bytes())
            }
        }
    }

    @Test fun aMarkedTargetCanBeChangedAndAHiddenWaveCannotRunDuringSaleConfirmation() {
        val g = BeaconGame(1, 29)
        g.earn()
        g.build(ARROW, 0)
        g.tap(1)
        assertEquals(1, g.battle.markedCell)
        g.launch()
        assertNull(g.battle.markedCell)
        g.advance()
        val enemy = g.battle.enemies.single()
        g.tap(enemy.cell)
        assertEquals(enemy.id, g.battle.markedId)
        g.tap(1)
        assertNull(g.battle.markedId)
        assertEquals(1, g.battle.markedCell)
        g.tap(1)
        g.tap(0)
        g.offerSale(0)
        assertTrue(g.sale)
        val frozen = g.bytes()
        repeat(31) { g.advance() }
        g.tap(1)
        g.earn()
        assertArrayEquals(frozen, g.bytes())
        assertTrue(g.cancel())
        assertTrue(g.running)
        g.advance()
        assertTrue(enemy.age > 1)
    }

    @Test fun aHealerRestoresOnlyNearbyAlliesAndUnattendedDamageAloneCannotWin() {
        val g = BeaconGame(15, 99)
        val b = g.battle
        val helper = b.make(MENDER, 0).apply { age = 39; hp -= 12 }
        val near = b.make(SHELL, 0).apply { hp -= 20; distance = 1f }
        val far = b.make(PUFF, 0).apply { hp -= 20; distance = 4f }
        b.enemies.addAll(listOf(helper, near, far))
        b.start()
        b.spawned = b.script.size
        b.tick()
        assertEquals(helper.maxHp - 12, helper.hp)
        assertEquals(near.maxHp - 8, near.hp)
        assertEquals(far.maxHp - 20, far.hp)

        val unattended = BeaconGame(1, 12)
        unattended.earn()
        unattended.build(ARROW, 0)
        unattended.launch()
        repeat(1000) { unattended.advance() }
        assertFalse(unattended.running)
        assertEquals(OrbitResult.PLAYING, unattended.result)
        assertEquals(2, unattended.battle.wave)
        assertEquals(0, unattended.answers)
        unattended.launch()
        assertFalse(unattended.running)
    }

    @Test fun realTimeAndDoubleSpeedResolveTheSameBoardIncludingAfterReloadAndGuideMerge() {
        val g = BeaconGame(15, 42)
        repeat(3) { g.earn() }
        val a = (0 until BEACON_SIZE).first { g.canPlace(RAY, it) }
        g.build(RAY, a)
        g.build(WIND, (0 until BEACON_SIZE).first { g.canPlace(WIND, it) })
        g.launch()
        repeat(7) { g.advance() }
        val h = g.resume()
        h.speed()
        repeat(21) {
            g.advance()
            g.advance()
            h.advance()
        }
        h.speed()
        assertArrayEquals(g.bytes(), h.bytes())
        val k = h.resume()
        val existing = k.battle.discovered.toList()
        k.mergeProfile("CHIEF,DROP")
        assertTrue(k.battle.discovered.containsAll(existing + listOf(CHIEF, DROP)))
        assertEquals(k.battle.discovered, k.resume().battle.discovered)
    }

    private enum class Plan { MIXED, CENTER_RAYS, BEND_RAYS }

    /** Invest in two towers, then upgrade before expanding. The center plan uses only the
     * distance to the middle of the board. The other two plans use identical road coverage. */
    private fun BeaconGame.equip(plan: Plan) {
        val order = when {
            plan != Plan.MIXED -> listOf(RAY)
            stage >= 5 -> listOf(RAY, FORK, ICE)
            else -> listOf(ARROW, ARROW, ICE, ARROW, BOMB, ARROW)
        }
        repeat(64) {
            val count = battle.towers.size
            val kind = order[count % order.size].takeIf { it in map.towers } ?: ARROW
            val spot = (0 until BEACON_SIZE).filter { battle.crystals >= kind.price && canPlace(kind, it) }
                .maxByOrNull { cell ->
                    if (plan == Plan.CENTER_RAYS) {
                        val dx = 2 * (cell % BEACON_W) + 1 - BEACON_W
                        val dy = 2 * (cell / BEACON_W) + 1 - BEACON_H
                        return@maxByOrNull -(dx * dx + dy * dy)
                    }
                    val tower = BeaconTower(cell, kind)
                    val hits = map.roads.map { road -> road.cells.count { tower.covers(beaconPoints[it]) } }
                    hits.sum() + 2 * hits.min()
                }
            val boost = battle.towers.values.filter { it.level < 3 && it.upgrade <= battle.crystals }.minByOrNull { it.level }
            if (boost != null && (count >= 2 || spot == null)) {
                tap(boost.cell)
                upgrade(boost.cell, boost.level)
                cancel()
            } else if (spot != null) build(kind, spot) else return
        }
        error("Repeated an investment without spending")
    }

    private data class Trial(val lives: Int, val answers: Int, val ticks: Int)

    private fun trial(stage: Int, seed: Long, plan: Plan): Trial {
        var g = BeaconGame(stage, seed)
        var session = OrbitSession(g, BattleRandom(seed + 71))
        val settings = GameSettings()
        var ticks = 0
        var waves = 0
        while (g.result == OrbitResult.PLAYING) {
            val wave = ++waves
            assertEquals(wave, g.battle.wave)
            assertTrue(wave <= g.map.waves.size)
            g.launch()
            assertFalse(g.battle.live)
            while (g.reward != null) {
                val now = session.answered * 1000L + ticks * 50L
                assertTrue(session.open(settings, now))
                val q = session.pending!!
                assertEquals(AttemptOutcome.CORRECT, session.answer(q, q.problem.answer.toDouble(), now + 900))
                assertTrue(session.answered <= 19)
            }
            g.equip(plan)
            if (plan != Plan.MIXED) assertTrue(g.battle.towers.values.all { it.kind == RAY })
            g.launch()
            assertTrue(g.battle.live)
            var time = 0
            while (g.running) {
                if (plan == Plan.MIXED && seed == 0L && time % 47 == 0) {
                    val output = ByteArrayOutputStream()
                    session.save(BattleWriter(output), session.answered * 1000L + (ticks + time) * 50L)
                    val input = BattleReader(ByteArrayInputStream(output.toByteArray()))
                    val before = g.bytes()
                    val count = session.answered
                    session = OrbitSession.load(BeaconWorld, input)
                    g = session.game as BeaconGame
                    assertEquals(0, input.available())
                    assertEquals(count, session.answered)
                    assertArrayEquals(before, g.bytes())
                }
                g.advance()
                assertTrue(++time < 3000)
            }
            ticks += time
        }
        if (g.result == OrbitResult.WON) {
            assertEquals(g.map.waves.size, g.battle.wave)
            assertEquals(0, g.battle.remaining)
        } else assertEquals(0, g.battle.lives)
        return Trial(g.battle.lives, session.answered, ticks)
    }

    @Test fun everyStageCanBeClearedUsingActualActionsAcrossSpawnSeeds() {
        for (stage in 1..BeaconStages.all.size) {
            val attempts = (0L..7L).map { trial(stage, it, Plan.MIXED) }
            val wins = attempts.count { it.lives > 0 }
            val totalAnswers = attempts.sumOf { it.answers }
            val hearts = attempts.sumOf { it.lives }
            val ticks = attempts.sumOf { it.ticks }
            println("Beacon $stage: $wins/8 clears, ${totalAnswers / 8f} answers, ${hearts / 8f} hearts, ${ticks / 160f}s")
            assertTrue("Mixed towers should be reliable on stage $stage", wins >= 6)
            if (stage <= 5) assertEquals(8, wins)
        }
    }

    @Test fun stackingOnlyPrismsCannotSweepTheLateCampaignEvenWithFullFunding() {
        val stages = 12..20
        fun wins(plan: Plan) = stages.map { stage -> (0L..7L).count { trial(stage, it, plan).lives > 0 } }
        val center = wins(Plan.CENTER_RAYS)
        val bends = wins(Plan.BEND_RAYS)
        println("Prisms only 12–20: center $center, route coverage $bends (out of 8 each)")
        assertTrue("Placing every prism in the center should fail on multiple maps", center.count { it <= 2 } >= 2)
        assertTrue("Even well-placed prisms should need support on the final maps", bends.takeLast(2).sum() <= 8)
    }
}
