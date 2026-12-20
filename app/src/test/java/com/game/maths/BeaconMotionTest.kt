package com.game.maths

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class BeaconMotionTest {
    @Test fun plantedFeetStayFixedAndAlternateWithoutAJumpAtToeOff() {
        for (kind in BeaconFoe.entries) {
            val length = BeaconStride(kind, 0f, 0).stride
            val rear = .26f * length
            val front = .76f * length
            for (i in 0..100) {
                val distance = length * i / 100f
                val gait = BeaconStride(kind, distance, 0)
                if (i <= 52) assertEquals(rear, distance + gait.rear.lead * length, 1e-5f)
                if (i in 50..100) assertEquals(front, distance + gait.front.lead * length, 1e-5f)
                assertTrue(gait.rear.lift in 0f..1f && gait.front.lift in 0f..1f)
                assertTrue(gait.rear.lift < .001f || gait.front.lift < .001f)
                assertTrue(abs(gait.rear.lead - BeaconFoot(gait.cycles + .001f).lead) < .004f)
            }
        }
    }

    @Test fun everyBendIsContinuousAndWithinTheWidthOfTheRoad() {
        for (stage in BeaconStages.all) for (road in stage.roads) {
            var last = road.pose(0f)
            for (i in 0..road.cells.lastIndex * 100) {
                val d = i * .01f
                val p = road.pose(d)
                val square = road.point(d)
                assertTrue(abs(p.x - square.x) <= .071f && abs(p.y - square.y) <= .071f)
                assertTrue(abs(p.x - last.x) < .011f && abs(p.y - last.y) < .011f)
                assertTrue(abs(p.dx - last.dx) < .021f && abs(p.dy - last.dy) < .021f)
                last = p
            }
        }
    }

    @Test fun aSlowOrChargeCannotFlipTheStanceAndWindDoesNotTeleportOrRewind() {
        val battle = BeaconCombat(BeaconStages.all.first(), 51L)
        val runner = battle.make(BeaconFoe.RUNNER, 0)
        runner.distance = 1.70f
        val stance = runner.stride(0f).angle
        val fast = runner.drawDistance(.8f)
        runner.slow = 18
        assertEquals(stance, runner.stride(0f).angle, 1e-5f)
        // Merely changing speed cannot move an actor without a committed tick.
        assertEquals(fast, runner.drawDistance(.8f), 1e-5f)
        val origin = runner.distance
        battle.hit(BeaconTower(2, BeaconKind.WIND), runner)
        assertEquals(origin - .72f, runner.distance, 1e-5f)
        assertEquals(origin, runner.drawDistance(0f), 1e-5f)
        assertEquals(stance, runner.stride(0f).angle, 1e-5f)
        assertTrue(runner.drawDistance(2.5f) < origin - .15f)
        runner.pushed -= 5
        assertEquals(runner.distance, runner.drawDistance(0f), 1e-5f)
        battle.start()
        battle.spawned = battle.script.size
        battle.enemies += runner
        battle.tick()
        assertEquals(stance, runner.stride(0f).angle, 1e-5f)
        assertTrue(runner.stride(.5f).angle > stance)
        assertEquals(runner.speed * .05f, runner.drawDistance(1f) - runner.drawDistance(0f), .0001f)
    }

    @Test fun groundContactIsFixedVerticallyHorizontallyAndAroundCorners() {
        val road = BeaconRoad("A1 B1 B4 F4")
        for ((width, height) in listOf(60f to 60f, 108f to 67f, 70f to 99f)) {
            for (footprint in listOf(.68f, 1f, 1.04f, 1.89f, 4f, 4.62f)) {
                val want = road.pose(footprint)
                val r = minOf(width, height) * BeaconFoe.RUNNER.radius
                for (i in 0..52) {
                    val lead = BeaconFoot(i * .01f).lead * .74f
                    val distance = footprint - lead
                    val pos = road.pose(distance)
                    val boot = road.ankle(pos, distance, lead, width / r, height / r)
                    assertEquals(want.x * width, pos.x * width + boot.x * r, .0001f)
                    assertEquals(want.y * height, pos.y * height + boot.y * r, .0001f)
                }
            }
        }
    }

    @Test fun tappingTheVisibleWindTargetKeepsItsIdOrCancelsWhenItDies() {
        val game = BeaconGame(10, 42L)
        repeat(2) { game.earn() }
        game.choose(BeaconKind.WIND)
        game.tap(5) // F1 is in range of the C1–D1 bend.
        game.launch()
        val b = game.battle
        b.entrance = 1
        repeat(19) { game.advance() }
        val puff = b.enemies.first { it.lane == 1 }
        assertEquals(2, puff.cell)
        assertSame(puff, b.figureAt(3, .3f))
        val held = checkNotNull(b.figureAt(3, .3f)).id
        repeat(5) { game.advance() }
        game.focus(held)
        assertEquals(held, b.markedId)
        game.focus(held)
        assertNull(b.markedId)
        val next = b.make(BeaconFoe.RUNNER, 1)
        next.distance = 1f
        b.enemies.remove(puff)
        b.enemies.add(next)
        assertSame(next, b.figureAt(3, .1f))
        game.focus(held)
        assertNull(b.markedId)
    }

    @Test fun fastMovementCannotExtrapolateBeyondAKillOrReverseAtASpeedSwitch() {
        val b = BeaconCombat(BeaconStages.all.first(), 103L)
        b.start()
        b.spawned = b.script.size
        val echo = b.make(BeaconFoe.ECHO, 0)
        echo.age = 37
        echo.distance = 1.75f
        b.enemies.add(echo)
        b.tick()
        b.tick(continued = true)
        assertEquals(2, b.frameSteps)
        val end = echo.drawDistance(1f)
        assertEquals(echo.distance, end, .0001f)
        assertEquals(1.75f, echo.drawDistance(0f), .0001f)
        val stance = echo.stride(1f).angle
        echo.hp = 1
        b.towers[2] = BeaconTower(2, BeaconKind.ARROW)
        b.tick()
        assertSame(echo, b.exits.single().unit)
        assertEquals(end, echo.drawDistance(0f), .0001f)
        assertEquals(stance, echo.stride(0f).angle, .0001f)
        val game = BeaconGame(1, 77L)
        game.earn()
        game.choose(BeaconKind.ARROW)
        game.tap(0)
        game.launch()
        game.speed()
        game.advance()
        game.speed()
        assertEquals(2, game.battle.frameSteps)
        game.advance()
        assertEquals(1, game.battle.frameSteps)
    }

    @Test fun recoilAndContactAreOrderedAndTheBarrelTurnsByTheShortArc() {
        val rad = PI.toFloat() / 180f
        assertEquals(2 * rad, beaconTurn(179 * rad, -179 * rad), .0001f)
        assertEquals(-2 * rad, beaconTurn(-179 * rad, 179 * rad), .0001f)
        assertTrue(beaconBarrelLength(0f, 1f) > beaconBarrelLength(0f, 0f))
        assertTrue(beaconRecoil(.65f) > beaconRecoil(0f))
        assertTrue(beaconRecoil(.65f) > beaconRecoil(1.5f))
        assertEquals(0f, beaconFlinch(BEACON_CONTACT), .001f)
        assertTrue(beaconFlinch(1.5f) > .98f)
        assertEquals(0f, beaconFlinch(4.5f), .001f)
        assertEquals(0f, beaconRecoil(4.5f), .001f)
    }

    @Test fun allSixLaunchersUseTheirOwnVoiceExactlyOnceOnRelease() {
        val pairs = mapOf(
            BeaconKind.ARROW to GameCue.BOLT, BeaconKind.ICE to GameCue.ICE,
            BeaconKind.BOMB to GameCue.BURST, BeaconKind.RAY to GameCue.PRISM,
            BeaconKind.FORK to GameCue.ARC, BeaconKind.WIND to GameCue.GUST
        )
        assertEquals(BeaconKind.entries.toSet(), pairs.keys)
        for ((kind, sound) in pairs) {
            val game = BeaconGame(1, 29L)
            game.earn()
            val b = game.battle
            b.towers[0] = BeaconTower(0, kind)
            game.launch()
            assertEquals(GameCue.WAVE, game.cues.take())
            game.advance()
            assertEquals(sound, game.cues.take())
            assertSame(b.enemies.single(), b.beams.first().victim)
            assertEquals(b.clock, b.enemies.first().contact?.tick)
            repeat(BEACON_SHOT_LIFE) {
                game.advance()
                assertNull(game.cues.take())
            }
            assertTrue(b.beams.isEmpty())
        }
    }

    @Test fun twinsSeparateFromOneLocationAndTheParentNeverCountsAsATargetAgain() {
        val b = BeaconCombat(BeaconStages.all.first(), 88L)
        val t = BeaconTower(0, BeaconKind.ARROW)
        b.towers[0] = t
        b.start()
        b.spawned = b.script.size
        val twin = b.make(BeaconFoe.TWIN, 0)
        twin.hp = 1
        twin.distance = 1f
        b.enemies.add(twin)
        b.tick()
        assertEquals(2, b.enemies.size)
        assertSame(twin, b.exits.single().unit)
        assertNotSame(twin, b.target(t))
        assertEquals(1, b.kills)
        for (child in b.enemies) {
            assertEquals(BeaconFoe.DROP, child.kind)
            assertEquals(twin.distance, child.drawDistance(0f), .0001f)
        }
        assertTrue(b.enemies[1].distance < b.enemies[0].distance)
        repeat(BEACON_SHOT_LIFE) { b.tick() }
        assertTrue(b.exits.isEmpty())
        assertTrue(b.beams.isEmpty())
    }

    @Test fun drawingAndOpeningTheGuideCannotChangeOrReplayAResumedShot() {
        fun BeaconGame.bytes(): ByteArray {
            val output = ByteArrayOutputStream()
            save(BattleWriter(output))
            return output.toByteArray()
        }
        val game = BeaconGame(1, 17L)
        game.earn()
        game.choose(BeaconKind.ARROW)
        game.tap(0)
        game.launch()
        game.cues.take()
        game.advance()
        val saved = game.bytes()
        val b = game.battle
        val tower = b.towers.getValue(0)
        val actor = b.enemies.single()
        assertEquals(GameCue.BOLT, game.cues.take())
        repeat(121) { i ->
            val p = i / 121f
            tower.barrel.bearing(b, tower, p)
            actor.stride(p)
            actor.road.pose(actor.drawDistance(p))
        }
        assertArrayEquals(saved, game.bytes())
        game.guide(true)
        assertTrue(game.holdingFrame)
        assertFalse(game.running)
        repeat(80) { game.advance() }
        game.guide(false)
        assertArrayEquals(saved, game.bytes())
        val other = BeaconGame.load(1, BattleReader(ByteArrayInputStream(saved)))
        assertNull(other.cues.take())
        repeat(190) {
            game.advance()
            other.advance()
            assertEquals(game.cues.take(), other.cues.take())
            assertArrayEquals(game.bytes(), other.bytes())
        }
    }
}
