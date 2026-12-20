package com.game.maths

import androidx.compose.ui.geometry.Offset
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class TribeMotionTest {
    private fun fleet(stage: Int, full: Boolean): TribeGame {
        val g = TribeGame(stage, 88, "")
        if (!g.canSail) {
            g.earn()
            g.pick(0)
            g.preview(TribeBuilding.TOWER)
            g.construct(TribeBuilding.TOWER)
        }
        g.show(TribePage.PLAN)
        for (r in TribeCoast.entries.indices) {
            if (g.hp(r) == 0) continue
            g.mark(r)
            val unit = if (full) checkNotNull(g.enemy(r)).counter else TribeUnit.ARCHER
            repeat(if (full) TribeGame.SQUADS else 1) {
                if (g.needsSquad(r)) {
                    if (g.flags == 0) g.earn()
                    g.add(r, unit)
                }
            }
        }
        g.launch()
        if (g.decision == TribeDecision.RISK) g.confirmRisk()
        assertTrue(g.running)
        g.cues.take()
        return g
    }

    @Test fun allThreeLanesAndTheLastFrameMatchTheActualResolution() {
        val foes = mutableSetOf<TribeFoe>()
        val units = mutableSetOf<TribeUnit>()
        var replies = 0
        var victories = 0
        for (stage in 1..TribeVoyage.campaign.size) for (full in listOf(true, false)) {
            val g = fleet(stage, full)
            val rows = TribeCoast.entries.indices.filter { g.hp(it) > 0 }
            val lanes = rows.associateWith { TribeShots(g, it) }
            val end = lanes.values.first().end
            for ((r, data) in lanes) {
                foes += checkNotNull(g.enemy(r))
                units += data.team
                if (data.risky) replies++
            }
            assertTrue(end <= TribeGame.FRAMES)
            for (i in 0 until end) {
                assertEquals(i, g.frame)
                val volley = i / TribeGame.SHOT_FRAMES - 1
                val fire = lanes.values.any { it.shoots(volley) }
                val cue = g.cues.take()
                when {
                    fire && i % TribeGame.SHOT_FRAMES == 3 -> assertEquals(GameCue.VOLLEY, cue)
                    fire && i % TribeGame.SHOT_FRAMES == 9 -> assertEquals(GameCue.SPLASH, cue)
                    else -> assertNull(cue)
                }
                for ((r, data) in lanes) {
                    assertEquals(g.attackPower(r) > 0, data.shoots(volley))
                    assertEquals(g.visibleHp(r), data.hpAt(i.toFloat()))
                    assertEquals(g.visibleHp(r), data.hpAt(i + .999f))
                    if (data.shoots(volley) && volley < data.reply && i % TribeGame.SHOT_FRAMES == 9) {
                        assertEquals(0f, data.sinceHit(i.toFloat()), 0f)
                    }
                }
                g.advance()
            }
            assertFalse(g.running)
            assertEquals(0, g.assigned)
            if (g.result == OrbitResult.WON) victories++
            for ((r, data) in lanes) {
                assertEquals(g.hp(r), data.hpAt(end + 6f))
                assertTrue(data.team.isNotEmpty())
            }
        }
        assertTrue(replies > 0 && victories > 0)
        assertEquals(TribeUnit.entries.toSet(), units)
        assertEquals(TribeFoe.entries.toSet(), foes)
    }

    @Test fun aRestoredArrowIsAlreadyOffTheStringAndOnlyHitsOnce() {
        val g = fleet(1, true)
        repeat(TribeGame.SHOT_FRAMES + TRIBE_RELEASE + 1) { g.advance() }
        val bytes = ByteArrayOutputStream().also { g.save(BattleWriter(it)) }
        val restored = TribeGame.load(g.stage, BattleReader(ByteArrayInputStream(bytes.toByteArray())))
        assertNull(restored.cues.take())
        val shots = TribeShots(restored, 0)
        val firing = restored.firing
        assertTrue(shots.shoots(firing))
        assertTrue(tribePose((restored.frame - tribeStart(firing)).toFloat()).fired)
        repeat(TRIBE_CONTACT - TRIBE_RELEASE - 2) {
            restored.advance()
            assertNull(restored.cues.take())
        }
        assertEquals(shots.hp, restored.visibleHp(0))
        restored.advance()
        assertEquals(GameCue.SPLASH, restored.cues.take())
        assertEquals(restored.visibleHp(0), shots.hpAt(restored.frame.toFloat()))
        restored.advance()
        assertNull(restored.cues.take())
        assertEquals(1, restored.impactCount)
    }

    @Test fun archerFingersLetGoAtTheCheekWithoutFlyingForwardWithTheArrow() {
        for (row in listOf(0f, .35f, .72f)) {
            val loading = tribePose(1f, row = row)
            assertEquals(0f, (loading.nock - loading.drawingHand).getDistance(), .001f)
            val before = tribePose(TRIBE_RELEASE - .001f, row = row)
            val after = tribePose(TRIBE_RELEASE.toFloat(), row = row)
            assertTrue((after.drawingHand - before.drawingHand).getDistance() < .01f)
            assertTrue(after.nock.x > after.drawingHand.x + 25f)
            val rest = tribePose(8f, row = row)
            assertEquals(rest.oarGrip, rest.drawingHand)
        }
    }

    @Test fun movingGunwalesNeverEnterTheTowerAndCarryTheMuzzleWithThem() {
        val w = 600f
        for (count in 1..3) for (n in 0..288) {
            val clock = n / 4f
            val d = w * .154f
            var previous = w * .082f
            for (i in 0 until count) {
                val deck = tribeDeck(i, count, clock, true, w, 80f, d)
                assertTrue(deck.center.x - previous > d)
                assertTrue(deck.center.x + d < w * .871f)
                previous = deck.center.x
            }
        }
        val drawn = tribePose(1.92f)
        val fired = tribePose(TRIBE_RELEASE.toFloat())
        assertFalse(drawn.fired)
        assertTrue(fired.fired)
        assertTrue(drawn.nock.x < fired.nock.x)
        val deck = tribeDeck(0, 3, (tribeStart(1) + TRIBE_RELEASE).toFloat(), true, w, 80f, 90f)
        val end = Offset(491f, 77f)
        for (unit in TribeUnit.entries) {
            val tip = deck.release(fired.unitTip(unit), 90f)
            assertTrue(tip.x > deck.center.x)
            assertEquals(tip, tribeFlight(tip, end, 0f, 38f))
            assertEquals(end.x, tribeFlight(tip, end, 1f, 38f).x, .0001f)
            assertEquals(end.y, tribeFlight(tip, end, 1f, 38f).y, .0001f)
        }
        assertEquals(0f, tribePose(-1f, -.01f).flinch, 0f)
        assertTrue(tribePose(-1f, 1f).flinch > .95f)
        assertEquals(0f, tribePose(-1f, 4f, false).dive, 0f)
        assertEquals(1f, tribePose(-1f, 8f, true).dive, 0f)
    }
}
