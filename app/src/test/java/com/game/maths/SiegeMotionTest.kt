package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.game.maths.SiegeCard.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class SiegeMotionTest {
    private fun battle(field: SiegeField = SiegeField.LAWN) =
        SiegeBattle(SiegeRoutes.all.first().copy(field = field), 42L)

    private fun SiegeBattle.frame() = SiegeFrame(ticks, home, rival, route.integrity, null,
        emptySet(), units.toList(), shots.toList(), sparks.toList(), null, result != OrbitResult.PLAYING)

    private fun SiegeBattle.scene(progress: Float = 0f) =
        frame().scene(Size(630f, 174f)).also { it.prepare(progress) }

    private fun deployed(card: SiegeCard, version: Int = 3): SiegeGame {
        val g = SiegeGame(1, 22L, version = version)
        g.earn()
        g.select(g.deck.indexOf(card))
        g.play(0, 2)
        assertTrue(g.running)
        g.cues.take()
        return g
    }

    private fun SiegeGame.bytes(): ByteArray {
        val bytes = ByteArrayOutputStream()
        save(BattleWriter(bytes))
        return bytes.toByteArray()
    }

    private fun near(expected: Float, actual: Float) = assertEquals(expected, actual, .001f)

    @Test fun aPlantedSoleStaysOnTheGroundInBothDirections() {
        for (cycle in listOf(64f, 70f, 76f, 78f)) for (nearFoot in listOf(true, false)) {
            for (n in -4..4) {
                val start = (n - if (nearFoot) 0f else .5f) * cycle
                val planted = start + .26f * cycle
                for (j in 1..51) {
                    val travel = start + j * .01f * cycle
                    val foot = siegeFoot(travel, cycle, 12f, nearFoot)
                    near(planted, travel + foot.x)
                    near(0f, foot.lift)
                    near(0f, foot.roll)
                }
                val swing = siegeFoot(start + .76f * cycle, cycle, 12f, nearFoot)
                near(12f, swing.lift)
            }
        }
        val hip = Offset(4f, 10f)
        val ankle = Offset(-9f, 35f)
        val knee = siegeKnee(hip, ankle, 17f)
        near(17f, (knee - hip).getDistance())
        near(17f, (ankle - knee).getDistance())
        for (end in listOf(hip, Offset(-80f, 74f))) {
            val k = siegeKnee(hip, end, 17f)
            assertTrue(k.x.isFinite() && k.y.isFinite())
        }
    }

    @Test fun wheelRotationUsesActualGroundTravelOnEveryTerrainAndDirection() {
        for (field in SiegeField.entries) for (foe in listOf(true, false)) {
            val b = battle(field)
            val a = SiegeFighter(1, HOUND, foe, if (field == SiegeField.SLOW) 1 else 0, 600)
            b.units += a
            repeat(6) {
                val before = a.x
                b.step()
                val scene = b.scene()
                val figure = scene.figures.single()
                val spin = siegeWheelAngle(figure.pose.travel, 10f)
                near(scene.g.x(before), figure.foot.x)
                scene.prepare(.5f)
                near((scene.g.x(before) + scene.g.x(a.x)) / 2f, figure.foot.x)
                val rolled = siegeWheelAngle(figure.pose.travel, 10f) - spin
                near(abs(figure.foot.x - scene.g.x(before)), rolled * .10f * figure.diameter)
                scene.prepare(1f)
                near(scene.g.x(a.x), figure.foot.x)
                if (field == SiegeField.SLOW) assertEquals(4, abs(a.x - before))
                if (field == SiegeField.BREEZE) assertTrue(abs(a.x - before) in 10..11)
            }
        }
    }

    @Test fun shieldImpactReachesItsPeakOnlyWhenTheEnemyActuallyLosesHp() {
        val g = deployed(GUARD)
        val guard = g.battle.units.single()
        val enemy = SiegeFighter(2, GUARD, true, 0, 570, stun = 99)
        g.battle.units += enemy
        repeat(4) { g.advance() }
        assertTrue(guard.swing(4, 0f).load > .8f)
        g.advance()
        val hit = g.battle.shots.single()
        assertEquals(5, hit.born)
        assertEquals(7, hit.due)
        assertEquals(guard.id, hit.sourceId)
        near(0f, guard.swing(5, 0f).drive)
        g.advance()
        assertTrue(guard.swing(6, .5f).drive in 0.8f..0.9f)
        assertEquals(GUARD.hp, enemy.hp)
        assertNull(g.cues.take())
        g.advance()
        assertEquals(hit.due, enemy.hurt)
        near(1f, guard.swing(7, 0f).drive)
        near(1f, guard.swing(7, 0f).contact)
        near(1f, enemy.swing(7, 0f).stagger)
        assertEquals(1, enemy.motion.hitDirection)
        assertEquals(8, enemy.motion.wound)
        assertEquals(GUARD.hp - 8, enemy.hp)
        assertEquals(GameCue.STEEL, g.cues.take())
        repeat(6) { g.advance() }
        near(0f, guard.swing(13, 0f).drive)
        near(0f, enemy.swing(13, 0f).stagger)
        val gait = checkNotNull(g.battle.scene().figure(guard.id)?.pose?.gait)
        near(0f, gait.far.lift + gait.near.lift)
    }

    @Test fun arrowStartsAtBowTracksAMovingTargetAndEndsOnTheKnockoutBeat() {
        val g = deployed(BOW)
        val b = g.battle
        val enemy = SiegeFighter(2, HOUND, true, 0, 714, hp = 12)
        b.units += enemy
        repeat(5) { g.advance() }
        val shot = b.shots.single()
        assertEquals(GameCue.BOW, g.cues.take())
        val scene = b.scene()
        assertNull(scene.meleeWave(shot, .5f))
        val shooter = checkNotNull(scene.figure(shot.sourceId))
        assertEquals(shooter.muzzle(), scene.flight(shot, 0f).point)
        near(0f, shooter.pose.nocked)
        val mid = scene.flight(shot, 3f)
        assertTrue(mid.point.y < shooter.muzzle().y)
        assertTrue(scene.flight(shot, 0f).tangent.y < scene.flight(shot, 6f).tangent.y)
        repeat(5) { g.advance() }
        assertTrue(enemy.hp > 0)
        assertTrue(enemy.x < shot.end)
        val last = b.scene(1f)
        val tip = last.flight(shot, 1f).point
        assertTrue(abs(tip.x - last.g.x(enemy.x)) < last.g.diameter * .25f)
        assertNull(g.cues.take())
        g.advance()
        assertEquals(shot.due, enemy.hurt)
        assertEquals(GameCue.ROUT, g.cues.take())
        assertNull(g.cues.take())
        assertFalse(b.units.contains(enemy))
        assertSame(enemy, b.scene().fallen.single().actor)
        repeat(5) { g.advance() }
        near(1f, b.scene().fallen.single().pose.fallen)
        repeat(6) { g.advance() }
        assertTrue(b.scene().fallen.isEmpty())
    }

    @Test fun sameTickOverkillCannotFreezeOrHitAFallenUnitButTheBlastStillLands() {
        val b = battle()
        val victim = SiegeFighter(1, HOUND, true, 0, 606, hp = 1)
        val left = SiegeFighter(2, HOUND, true, 0, 473)
        val right = SiegeFighter(3, HOUND, true, 0, 739)
        val outside = SiegeFighter(4, HOUND, true, 0, 740)
        val otherLane = SiegeFighter(5, HOUND, true, 1, 606)
        b.units += listOf(victim, left, right, outside, otherLane)
        // All three have tracked the same actor since launch. Its last position,
        // not the old launch target at 612, is the centre of the 133-unit blast.
        for (card in listOf(BOW, FROST, MORTAR)) {
            b.shots += SiegeShot(card, false, 0, 450, 612, victim.id, card.power, 0, 1)
        }
        b.step()
        assertEquals(3, b.impactCount)
        assertEquals(1, b.downed)
        assertEquals(0, victim.chill)
        assertFalse(b.sparks.any { it.effect == SiegeEffect.ICE })
        assertEquals(606, b.sparks.single { it.effect == SiegeEffect.BLAST }.x)
        assertEquals(-1, left.motion.hitDirection)
        assertEquals(1, right.motion.hitDirection)
        assertEquals(HOUND.hp - MORTAR.power * 3 / 5, left.hp)
        assertEquals(left.hp, right.hp)
        assertEquals(HOUND.hp, outside.hp)
        assertEquals(HOUND.hp, otherLane.hp)
    }

    @Test fun fireballHitsBothEdgesFacingAwayFromTheChosenCentre() {
        val b = battle()
        val x = siegeSpot(2)
        val left = SiegeFighter(1, HOUND, true, 0, x - METEOR.reach)
        val right = SiegeFighter(2, HOUND, true, 0, x + METEOR.reach)
        val outside = SiegeFighter(3, HOUND, true, 0, left.x - 1)
        b.units += listOf(left, right, outside)
        assertTrue(b.place(METEOR, 0, 2))
        assertEquals(2, b.impactCount)
        assertEquals(-1, left.motion.hitDirection)
        assertEquals(1, right.motion.hitDirection)
        assertEquals(HOUND.hp, outside.hp)
        assertEquals(METEOR, b.sparks.single().card)
    }

    @Test fun aFallenActorsDustCannotRedirectAnIncomingMortarOrItsRange() {
        val b = battle()
        val victim = SiegeFighter(1, HOUND, true, 0, 600, hp = 5)
        val bystander = SiegeFighter(2, HOUND, true, 0, 470)
        b.units += listOf(victim, bystander)
        val mortar = SiegeShot(MORTAR, false, 0, 410, 600, victim.id, MORTAR.power, 0, 1)
        b.shots += mortar
        assertTrue(b.place(GUST, 0, 3))
        assertTrue(victim.x > 730)
        val scene = b.scene()
        assertEquals(1, scene.fallen.size)
        val end = scene.flight(mortar, 1f).point
        near(scene.g.x(mortar.end), end.x)
        near(scene.g.roadY(0), end.y)
        b.step()
        assertEquals(HOUND.hp - MORTAR.power * 3 / 5, bystander.hp)
        val blast = b.sparks.single { it.effect == SiegeEffect.BLAST }
        val gust = b.sparks.single { it.effect == SiegeEffect.GUST }
        for (size in listOf(Size(568f, 140f), Size(1320f, 430f), Size(950f, 134f))) {
            val road = RoadLayout(size)
            val area = checkNotNull(road.area(blast))
            near(road.x(467), area.left)
            near(road.x(733), area.right)
            assertTrue(area.bottom < size.height * .5f)
            near(road.x(700 - GUST.reach), checkNotNull(road.area(gust)).left)
        }
    }

    @Test fun towersLeadBothLanesAndNeverAimAtTheOtherTeamByColourAlone() {
        for (lane in 0..1) for (foe in listOf(true, false)) {
            val g = deployed(GUARD)
            val b = g.battle
            b.units.clear()
            val victim = SiegeFighter(2, GUARD, !foe, lane, if (foe) 940 else 260)
            b.units += victim
            g.advance()
            val shot = b.shots.single()
            assertNull(shot.card)
            assertEquals(GameCue.CANNON, g.cues.take())
            val scene = b.scene()
            val gun = scene.guns.single { it.foe == foe }
            near(1f, gun.recoil)
            assertTrue(if (lane == 0) gun.pitch < 0f else gun.pitch > 0f)
            assertEquals(gun.muzzle, scene.flight(shot, 0f).point)
            repeat(5) { g.advance() }
            assertEquals(shot.due, victim.hurt)
            assertEquals(if (foe) -1 else 1, victim.motion.hitDirection)
            assertEquals(GameCue.STEEL, g.cues.take())
        }
    }

    @Test fun gustMovesTheArtworkWithoutChangingTheImmediateLogicalKnockback() {
        val b = battle()
        val a = SiegeFighter(1, GUARD, true, 0, 500)
        b.units += a
        assertTrue(b.place(GUST, 0, 2))
        assertEquals(696, a.x)
        assertEquals(20, a.stun)
        near(500f, a.roadX(0, 0f))
        near(647f, a.roadX(2, 0f))
        repeat(4) { b.step() }
        near(696f, a.roadX(4, 0f))
        assertFalse(a.motion.moving)
        assertEquals(696, a.x)
    }

    @Test fun aCommittedRamBlowOutlastsGustAtTheGateAcrossAllSaveVersions() {
        for (version in 1..3) {
            val game = SiegeGame(9, 22L, version = version)
            repeat(2) { game.earn() }
            game.select(game.deck.indexOf(GUARD))
            game.play(1, 0)
            repeat(219) { game.advance() }
            val b = game.battle
            val shot = b.shots.single { it.card == RAM }
            assertEquals(85, shot.from)
            assertEquals(221, shot.due)
            assertNull(b.scene().meleeWave(shot, .5f))
            game.select(game.deck.indexOf(GUST))
            game.play(0, 0)
            assertEquals(281, b.units.single { it.id == shot.sourceId }.x)
            game.cues.take()
            val saved = game.bytes()
            val resumed = SiegeGame.load(9, BattleReader(ByteArrayInputStream(saved)))
            assertEquals(0, resumed.battle.shots.single { it.card == RAM }.sourceId)
            for (run in listOf(game, resumed)) {
                val board = run.battle
                val blow = board.shots.single { it.card == RAM }
                val scene = board.scene()
                val launch = scene.g.point(85, 0)
                val gate = scene.g.point(0, 0)
                assertEquals(launch, checkNotNull(scene.meleeWave(blow, 0f)).point)
                assertArrayEquals(saved, run.bytes())
                run.advance()
                val middle = checkNotNull(board.scene().meleeWave(blow, 0f))
                near((launch.x + gate.x) / 2f, middle.point.x)
                near(gate.x, checkNotNull(board.scene(1f).meleeWave(blow, 1f)).point.x)
                assertEquals(550, board.home)
                run.cues.take()
                run.advance()
                assertEquals(521, board.home)
                assertEquals(GameCue.WALL, run.cues.take())
                near(1f, board.scene().guns[0].impact)
                assertFalse(board.shots.contains(blow))
            }
            assertArrayEquals(game.bytes(), resumed.bytes())
        }
    }

    @Test fun aPushedTargetTakesItsOwnBlowAtTheVisibleContactPoint() {
        val b = battle()
        val enemy = SiegeFighter(2, GUARD, true, 0, 570, stun = 99)
        b.units += SiegeFighter(1, GUARD, false, 0, 500)
        b.units += enemy
        b.step()
        val shot = b.shots.single()
        assertNull(b.scene().meleeWave(shot, .5f))
        assertTrue(b.place(GUST, 0, 2))
        b.step()
        val scene = b.scene(1f)
        val start = scene.g.point(500, 0)
        val contact = checkNotNull(scene.figure(enemy.id)).contactFrom(start)
        val tip = checkNotNull(scene.meleeWave(shot, 1f)).point
        near(contact.x, tip.x)
        near(contact.y, tip.y)
        assertTrue(tip.x > scene.g.x(shot.end))
        val hp = enemy.hp
        b.step()
        assertEquals(hp - 8, enemy.hp)
        assertEquals(shot.due, enemy.hurt)
    }

    @Test fun fallingStopsIncomingWavesButDoesNotRevokeAnOutgoingStrike() {
        val b = battle()
        val guard = SiegeFighter(1, GUARD, false, 0, 500)
        val enemy = SiegeFighter(2, GUARD, true, 0, 570, hp = 5)
        b.units += listOf(guard, enemy)
        b.step()
        val outgoing = b.shots.single { it.foe }
        val incoming = b.shots.single { !it.foe }
        assertTrue(b.place(METEOR, 0, 2))
        val replacement = SiegeFighter(3, GUARD, true, 0, 570, stun = 99)
        b.units += replacement
        val scene = b.scene()
        assertSame(enemy, scene.fallen.single().actor)
        assertNotNull(scene.meleeWave(outgoing, .5f))
        assertNull(scene.meleeWave(incoming, .5f))
        repeat(2) { b.step() }
        assertEquals(GUARD.hp - 8, guard.hp)
        assertEquals(GUARD.hp, replacement.hp)
    }

    @Test fun crowdedFormationSpreadsInDepthWithoutChangingRoadOrContactCoordinates() {
        val b = battle()
        b.units += SiegeFighter(1, GUARD, false, 0, 650)
        b.units += SiegeFighter(2, BOW, false, 0, 650)
        b.units += SiegeFighter(3, HOUND, false, 0, 650)
        repeat(6) { siegeRows(b.units) }
        val frame = b.frame()
        for (size in listOf(Size(548f, 102f), Size(630f, 174f), Size(1190f, 390f))) {
            val scene = frame.scene(size)
            scene.prepare(.5f)
            val ranks = scene.figures
            assertEquals(listOf(BOW, GUARD, HOUND), ranks.map { it.actor.card })
            for (f in ranks) {
                near(scene.g.x(650), f.foot.x)
                assertTrue(abs(f.foot.y - scene.g.roadY(0)) < .24f * scene.g.diameter)
            }
            assertTrue(ranks.last().foot.y - ranks.first().foot.y > .35f * scene.g.diameter)
            val low = scene.bars[0].single { it.figure.actor.card == HOUND }
            assertTrue(low.y - .5f * scene.barHeight > low.figure.foot.y + .43f * low.figure.diameter)
            val high = scene.bars[0].single { it.figure.actor.card == BOW }
            assertTrue(high.y + .5f * scene.barHeight < high.figure.foot.y - .46f * high.figure.diameter)
            assertSame(scene, frame.scene(size))
        }
    }

    @Test fun fullLaneBarsStayDisjointAtTheTwoGatesAndTheBridge() {
        val types = SiegeCard.entries.filterNot { it.spell }
        for (x in listOf(65, 600, 1135)) for (lane in 0..1) {
            val b = battle()
            repeat(2 * SiegeBattle.SIDE_CAP) { i ->
                val foe = i >= SiegeBattle.SIDE_CAP
                val card = types[i % types.size].takeIf { foe || !it.boss } ?: GUARD
                b.units += SiegeFighter(i + 1, card, foe, lane, x)
            }
            repeat(6) { siegeRows(b.units) }
            for (size in listOf(Size(548f, 102f), Size(630f, 174f), Size(1190f, 390f))) {
                val scene = b.frame().scene(size)
                scene.prepare(.5f)
                val bars = scene.bars[lane]
                assertEquals(2 * SiegeBattle.SIDE_CAP, bars.size)
                for (i in bars.indices) {
                    val a = bars[i]
                    assertTrue(a.y - scene.barHeight / 2 > 0 && a.y + scene.barHeight / 2 < size.height)
                    assertTrue(a.x - a.half > 0 && a.x + a.half < size.width)
                    for (j in 0 until i) {
                        val other = bars[j]
                        assertTrue(abs(a.y - other.y) > scene.barHeight ||
                            abs(a.x - other.x) > a.half + other.half)
                    }
                }
            }
        }
    }

    @Test fun everyRangedWeaponLeavesItsOwnMuzzleAndReachesTheTargetOnTheOriginalTick() {
        for (card in SiegeCard.entries.filter { it.antiair }) for (foe in listOf(true, false)) {
            if (card.boss && !foe) continue
            val b = battle()
            val unit = SiegeFighter(1, card, foe, 0, if (foe) 730 else 470)
            val target = SiegeFighter(2, GUARD, !foe, 0, unit.x + unit.sign * 160, stun = 99)
            b.units += unit
            b.units += target
            b.step()
            val shot = b.shots.single()
            val scene = b.scene()
            val muzzle = checkNotNull(scene.figure(1)).muzzle()
            val start = scene.flight(shot, 0f)
            val halfway = scene.flight(shot, 3f)
            val end = scene.flight(shot, 6f)
            assertEquals(card.name, muzzle, start.point)
            assertTrue(card.name, start.tangent.x * unit.sign > 0f)
            assertTrue(card.name, halfway.point.y < (start.point.y + end.point.y) / 2f)
            repeat(5) { b.step() }
            assertEquals(GUARD.hp, target.hp)
            b.step()
            assertEquals(7, target.hurt)
            assertEquals(GUARD.hp - card.power + 3, target.hp)
        }
    }

    @Test fun chargingTheGateAndFiringBackUseDifferentBeats() {
        val game = deployed(GUARD)
        val b = game.battle
        val ram = SiegeFighter(2, RAM, false, 0, 1125)
        b.units.clear()
        b.units += ram
        game.advance()
        assertEquals(GameCue.CANNON, game.cues.take())
        assertEquals(listOf(3, 6), b.shots.map { it.due }.sorted())
        game.advance()
        assertEquals(game.route.integrity, b.rival)
        game.advance()
        assertEquals(GameCue.WALL, game.cues.take())
        assertEquals(game.route.integrity - RAM.power, b.rival)
        val atGate = b.scene()
        near(1f, atGate.figures.single().pose.strike)
        near(1f, atGate.guns[1].impact)
        assertEquals(atGate.g.point(SiegeBattle.LENGTH, 0), atGate.figures.single().goal)
        repeat(3) { game.advance() }
        assertEquals(GameCue.STEEL, game.cues.take())
        assertEquals(RAM.hp - 17, ram.hp)
    }

    @Test fun simultaneousBreachesTakePriorityAndAnimationCannotMutateTheFinalScore() {
        val g = deployed(GUARD)
        val b = g.battle
        for (foe in listOf(true, false)) repeat(4) {
            b.shots += SiegeShot(RAM, foe, 1, if (foe) 70 else 1130,
                if (foe) 0 else 1200, 0, 99, 0, 1)
        }
        b.shots += SiegeShot(ROLLER, true, 0, 550, 500, 1, 150, 0, 1)
        val pending = SiegeShot(RAM, true, 0, 85, 0, 0, 29, 0, 2)
        b.shots += pending
        g.advance()
        assertEquals(OrbitResult.DRAW, g.result)
        assertEquals(GameCue.WALL, g.cues.take())
        val scene = b.scene()
        assertNull(scene.meleeWave(pending, 1f))
        assertTrue(scene.guns.all { it.impact == 1f && it.breach == 0f })
        assertEquals(g.route.integrity * 2, b.sparks.sumOf { it.wallLoss })
        scene.prepare(6f)
        assertTrue(scene.guns.all { it.impact == 0f && it.breach == 1f })
        assertEquals(1, b.ticks)
        assertEquals(0, b.home + b.rival)
        assertNull(g.cues.take())
    }

    @Test fun allThreeSaveVersionsResumeMidFlightWithoutReplayingOrChangingTheSimulation() {
        for (version in 1..3) {
            val g = deployed(BOW, version)
            repeat(48) { g.advance() }
            assertTrue(g.battle.shots.any { it.card == BOW })
            val before = g.bytes()
            val resumed = SiegeGame.load(1, BattleReader(ByteArrayInputStream(before)))
            val scene = resumed.battle.scene()
            val shot = resumed.battle.shots.first { it.card == BOW }
            val point = scene.flight(shot, .5f).point
            assertTrue(point.x.isFinite() && point.y.isFinite())
            assertArrayEquals(before, resumed.bytes())
            assertNull(resumed.cues.take())
            repeat(130) {
                g.advance()
                resumed.advance()
                if (it % 10 == 0) {
                    resumed.battle.scene(.6f)
                    assertArrayEquals(g.bytes(), resumed.bytes())
                }
            }
        }
    }
}
