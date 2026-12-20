package com.game.maths

import com.game.maths.EstatePhase.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class EstateTravelTest {
    @Test fun aSmallMapRevealsTheWholeNextStopAndDoesNotRecenterAVisibleOne() {
        // The 395 x 320 dp layout shows less than three complete 48 dp rows.
        for (density in 1..3) {
            val step = 48 * density
            val height = 142 * density
            var y = 0
            for (cell in estateRing + estateRing.reversed()) {
                val start = step * cell.y
                val end = start + step
                val old = y
                y = estateReveal(y, start, end, height)
                assertTrue(start >= y && end <= y + height)
                assertTrue(y in 0..(step * ESTATE_ROWS - height))
                if (start >= old && end <= old + height) assertEquals(old, y)
            }
            assertEquals(0, y)
        }
        assertEquals(16, estateReveal(16, 48, 96, 120))
        assertEquals(48, estateReveal(0, 48, 96, 42))
    }

    private fun samePlace(a: EstatePlace, b: EstatePlace) {
        assertEquals(a.offset.x, b.offset.x, .001f)
        assertEquals(a.offset.y, b.offset.y, .001f)
        assertEquals(a.radius, b.radius, .001f)
    }

    private fun samePose(a: EstatePace, b: EstatePace) {
        assertEquals(a.facing.x, b.facing.x, .0001f)
        assertEquals(a.facing.y, b.facing.y, .0001f)
        assertEquals(a.stride, b.stride, .0001f)
        assertEquals(a.squash, b.squash, .0001f)
        assertEquals(a.airborne, b.airborne, .0001f)
        assertEquals(a.wave, b.wave, .0001f)
    }

    @Test fun customersSharingOneShopLeaveRoomForItsSignAndEachOther() {
        for (count in 2..4) for (index in 0 until ESTATE_STOPS) {
            val stack = EstateTravel(List(count) { index }, 0, 0, 0, 0, 4)
            val shift = stack.shopShift(index, 0f)
            for ((dx, dy) in listOf(48f to 51f, 66f to 90f, 187f to 136f)) {
                val origin = EstateTravel.center(index, dx, dy)
                // The shop canvas is inset by 1.5 dp on either side.
                val shopRight = origin.x + (.45f - shift * .40f) * minOf(dx - 3f, dy)
                val pawns = List(count) { stack.place(it, dx, dy, 0f) }
                for ((i, pawn) in pawns.withIndex()) {
                    assertTrue(pawn.offset.x - pawn.radius >= shopRight)
                    assertTrue(pawn.offset.x + pawn.radius < origin.x + dx * .5f)
                    assertTrue(pawn.offset.y + pawn.radius < origin.y + dy * .32f)
                    for (j in 0 until i) {
                        val other = pawns[j]
                        assertTrue((pawn.offset - other.offset).getDistance() >= pawn.radius + other.radius)
                    }
                }
            }
        }
    }

    @Test fun noTeleportAtAnyCornerOrWhenJoiningOrLeavingAStack() {
        for (i in 0 until ESTATE_STOPS) for (count in 2..4) for (active in 0 until count) {
            val to = (i + 1) % ESTATE_STOPS
            for (mask in 0 until (1 shl count)) {
                val before = List(count) { if (it == active || (mask and (1 shl it)) == 0) i else to }
                val after = before.toMutableList().apply { this[active] = to }
                val atRest = EstateTravel(before, active, 0, 0, 0, 4)
                val step = EstateTravel(before, active, 0, 2, 4, 4)
                val next = EstateTravel(after, active, 1, 1, 4, 4)
                val stop = EstateTravel(after, active, 0, 0, 0, 4)
                val last = EstateTravel(before, active, 0, 1, 4, 4)
                samePose(EstatePace(), step.pace(0f))
                samePose(step.pace(1f), next.pace(0f))
                samePose(last.pace(1f), stop.landing(0f))
                samePose(EstatePace(), stop.landing(1f))
                assertTrue(step.pace(.50f).airborne > .90f)
                assertTrue(step.pace(.50f).stride * next.pace(.5f).stride < 0f)
                for (p in before.indices) {
                    for ((dx, dy) in listOf(48f to 51f, 66f to 90f, 187f to 136f)) {
                        samePlace(atRest.place(p, dx, dy, 0f), step.place(p, dx, dy, 0f))
                        samePlace(step.place(p, dx, dy, 1f), next.place(p, dx, dy, 0f))
                        samePlace(last.place(p, dx, dy, 1f), stop.place(p, dx, dy, 0f))
                    }
                }
                for (index in listOf(i, to)) {
                    assertEquals(atRest.shopShift(index, 0f), step.shopShift(index, 0f), 0f)
                    assertEquals(step.shopShift(index, 1f), next.shopShift(index, 0f), 0f)
                }
            }
        }
    }

    @Test fun bothClocksCoverOneWholeStepAndPreserveTheExactPausedPose() {
        for (ticks in listOf(3, 4)) {
            assertEquals(0f, estateFraction(ticks, ticks, 0f), 0f)
            assertEquals(1f, estateFraction(1, ticks, 1f), 0f)
            for (timer in ticks downTo 1) {
                val a = EstateTravel(listOf(17, 0), 0, 1, 3, timer, ticks)
                val t = a.fraction(.375f)
                val pose = a.pace(t)
                assertTrue(t > a.fraction(0f))
                assertTrue(t < a.fraction(1f))
                if (timer > 1) assertEquals(a.fraction(1f), estateFraction(timer - 1, ticks, 0f), 0f)
                repeat(3) { samePose(pose, a.pace(a.fraction(.375f))) }
            }
        }
    }

    private fun EstateGame.copy(): EstateGame {
        val out = ByteArrayOutputStream()
        save(BattleWriter(out))
        return EstateGame.load(stage, BattleReader(ByteArrayInputStream(out.toByteArray())))
    }

    @Test fun intermediateAndTerminalContactsAreDistinctAcrossResumeAndSkip() {
        val game = EstateGame(1, 29)
        game.earn()
        game.switchOperator()
        assertNull(game.cues.take())
        game.select(2)
        game.select(4)
        assertEquals(GameCue.CARD, game.cues.take())
        game.switchOperator()
        assertEquals(GameCue.CARD, game.cues.take())
        assertEquals(2, game.move.steps)
        game.depart()
        assertEquals(GameCue.DEPART, game.cues.take())
        for (step in 1..2) {
            repeat(game.travelTicks - 1) { game.advance() }
            assertNull(game.cues.take())
            val saved = game.copy()
            assertNull(saved.cues.take())
            assertEquals(1, saved.timer)
            saved.advance()
            game.advance()
            val cue = if (step == 1) GameCue.STEP else GameCue.LAND
            assertEquals(cue, game.cues.take())
            assertEquals(cue, saved.cues.take())
            assertEquals(game.phase, saved.phase)
            assertEquals(step, game.current.position)
        }
        game.finishTurn(OFFER)
        assertEquals(THINK, game.phase)
        val reference = game.copy()
        game.skipComputer(game.active, game.round)
        assertNull(game.cues.take())
        while (reference.running) reference.advance()
        assertEquals(reference.phase, game.phase)
        assertEquals(reference.previous, game.previous)
        assertEquals(reference.players.map { it.cash }, game.players.map { it.cash })
        assertEquals(reference.players.map { it.position }, game.players.map { it.position })
    }

    @Test fun passBonusAndRentKeepTheirOwnCueOnContact() {
        val g = EstateGame(1, 83)
        g.earn()
        g.current.position = ESTATE_STOPS - 1
        g.lots[1].owner = 1
        g.lots[1].level = 1
        g.select(2)
        g.depart()
        assertEquals(GameCue.DEPART, g.cues.take())
        repeat(g.travelTicks) { g.advance() }
        assertEquals(0, g.current.position)
        assertEquals(GameCue.TILL, g.cues.take())
        repeat(g.travelTicks) { g.advance() }
        assertEquals(REVIEW, g.phase)
        assertEquals(GameCue.RENT, g.cues.take())
        assertEquals(100 + g.rent(1), g.players[1].cash)
        assertNull(g.copy().cues.take())
    }
}
