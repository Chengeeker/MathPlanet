package com.game.maths

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.game.maths.ChessBeast.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class ChessMotionTest {
    private fun duel(left: ChessBeast, right: ChessBeast, slot: Int = 3): ChessFight =
        ChessFight(List(12) {
            when (it) {
                slot -> ChessPiece(left)
                9 -> ChessPiece(right)
                else -> null
            }
        }, ChessGround.MEADOW, emptySet())

    private val boards = listOf(Size(304f, 235f), Size(860f, 332f), Size(1700f, 1024f)).map(::ChessGrid)

    @Test fun contactIsAtTheClawsOrShoulderAndNeverMovesTheTargetSquare() {
        val fight = duel(BEAR, SQUIRREL)
        val exchange = ChessExchange(fight, fight.rounds.first())
        val clash = duel(RAM, BOAR)
        val charge = ChessExchange(clash, clash.rounds.first())
        val rear = duel(BEAR, SQUIRREL, 2)
        assertFalse(ChessExchange(rear, rear.rounds.first()).touches(2, 9))
        assertTrue(exchange.touches(3, 9))
        assertFalse(exchange.touches(9, 3))
        for (grid in boards) {
            val start = grid.bounds(3)
            val tick = ChessFight.IMPACT.toFloat()
            val fist = exchange.center(grid, 3, tick, exchange.pose(3, tick)).x + .49f * .78f * grid.unit
            assertEquals(fist, exchange.impact(grid, 9).x, .002f)
            assertTrue(exchange.impact(grid, 3).y < exchange.impact(grid, 9).y - .15f * grid.unit)
            assertEquals(grid.size.width / 2f, charge.impact(grid, 3).x, .002f)
            assertEquals(grid.size.width / 2f, charge.impact(grid, 9).x, .002f)
            assertEquals(start, grid.bounds(3))
        }
    }

    @Test fun everyRangedDefenderPlantsAtImpactOnEitherSideIncludingFlyingAndRoyalPieces() {
        val melee = setOf(BEAR, BOAR, RAM, GOLEM, CRAB)
        val tick = ChessFight.IMPACT.toFloat()
        for (defender in ChessBeast.entries.filterNot { it in melee }) for (i in listOf(3, 9)) {
            val attacker = 12 - i
            val side = if (i == 9) 1f else -1f
            val fight = if (i == 9) duel(BEAR, defender) else duel(defender, BEAR)
            val exchange = ChessExchange(fight, fight.rounds.first())
            assertTrue(exchange.touches(attacker, i))
            for (grid in boards) {
                val p = exchange.center(grid, i, tick, exchange.pose(i, tick))
                assertEquals(defender.name, grid.x(i), p.x, .002f)
                val bear = exchange.center(grid, attacker, tick, exchange.pose(attacker, tick))
                val contact = exchange.impact(grid, i)
                assertEquals(defender.name, bear.x + side * .49f * .78f * grid.unit, contact.x, .002f)
                assertEquals(defender.name, bear.y + .03f * grid.unit, contact.y, .002f)
            }
        }
    }

    @Test fun aRearHitDoesNotSteerACrabsOwnChargeOrLaunchItsReflectionsEarly() {
        val fight = ChessFight(List(12) {
            when (it) {
                2 -> ChessPiece(SQUIRREL)
                3 -> ChessPiece(BEAR)
                9 -> ChessPiece(CRAB)
                else -> null
            }
        }, ChessGround.MEADOW, emptySet())
        for ((index, beat) in fight.rounds.take(2).withIndex()) {
            val exchange = ChessExchange(fight, beat)
            val crab = beat.strikes.filter { it.from == 9 }
            assertTrue(crab.first().reflected)
            assertEquals(2 + index, crab.count { it.reflected }) // two nuts on the second beat
            assertTrue(crab.filter { it.reflected }.all { it.amount == 5 && !it.attack })
            assertEquals(3, crab.single { it.attack }.to)
            assertTrue(exchange.touches(9, 3))
            assertTrue(exchange.touches(3, 9))
            assertFalse(exchange.touches(9, 2))
            assertTrue(exchange.reflected[2] && exchange.reflected[3])
            assertEquals(5 * (index + 1), beat.before[2] - beat.after[2])
            assertEquals(11, beat.before[3] - beat.after[3]) // reflected 5 plus 10 minus bear armour 4
        }
    }

    @Test fun acornLeavesThePaintedHandOnBothSidesAndReloadsAfterContact() {
        val fight = duel(SQUIRREL, SQUIRREL)
        val exchange = ChessExchange(fight, fight.rounds[1])
        assertEquals(4, exchange.beat.strikes.size)
        val frame = ChessExchange.RELEASE
        for (hit in exchange.beat.strikes) {
            val i = hit.from
            val pose = exchange.pose(i, frame)
            assertEquals(1f, exchange.pose(i, frame - .01f).carry, 0f)
            assertEquals(0f, pose.carry, 0f)
            assertEquals(1f, exchange.pose(i, 17f).carry, 0f)
            for (grid in boards) {
                val hand = Offset(if (i < 6) pose.nut.x else -pose.nut.x, pose.nut.y)
                val p = exchange.center(grid, i, frame, pose) + hand * (.0078f * grid.unit)
                val nut = exchange.launch(grid, hit)
                assertEquals(p.x, nut.x, .002f)
                assertEquals(p.y, nut.y, .002f)
            }
        }
    }

    @Test fun allSpeciesWindUpBeforeReleaseAndDefeatHasARealFollowThrough() {
        for (kind in ChessBeast.entries) {
            val fight = duel(kind, SQUIRREL)
            val opening = ChessExchange(fight, fight.rounds.first())
            assertEquals(0f, opening.pose(3, 0f).load, 0f)
            assertEquals(1f, opening.pose(3, 4f).load, 0f)
            assertEquals(1f, opening.pose(3, if (opening.touches(3, 9)) 10f else 6f).action, .001f)
            val end = ChessExchange(fight, fight.rounds.last())
            val slot = listOf(3, 9).first { end.dying[it] }
            assertEquals(0f, end.pose(slot, 10f).fall, 0f)
            assertTrue(end.pose(slot, 11.5f).recoil > .9f)
            assertTrue(end.pose(slot, 14f).fall > .85f)
            assertEquals(1f, end.pose(slot, 17f).fall, 0f)
        }
    }

    @Test fun doubledOddTicksCannotShowAHitBeforeItIsResolved() {
        for (boundary in listOf(ChessFight.SWING, ChessFight.IMPACT, ChessFight.FALL, ChessFight.TICKS)) {
            for (speed in listOf(true, false)) {
                val t = boundary - 1 + ChessFight.TICKS * 2
                assertEquals(boundary - 1f, chessFrame(t, speed, 0f), 0f)
                assertTrue(chessFrame(t, speed, .99f) < boundary)
            }
        }
    }

    private fun copy(game: ChessGame): ChessGame {
        val out = ByteArrayOutputStream()
        game.save(BattleWriter(out))
        return ChessGame.load(game.stage, BattleReader(ByteArrayInputStream(out.toByteArray())))
    }

    @Test fun resumeOnEveryTickAndChangeSpeedWithoutRepeatingAttackSoundsOrRevivingTheFinalEnemy() {
        val game = ChessGame(1, 73)
        repeat(2) { game.earn() }
        for (slot in listOf(3, 1, 3)) {
            game.select(0)
            game.tap(slot)
        }
        assertEquals(2, game.party[3]?.stars)
        assertEquals(GameCue.PROMOTE, game.cues.take())
        repeat(2) { wave ->
            if (wave > 0) {
                game.equip(game.prizes.first())
                game.earn()
            }
            game.deploy()
            val fight = checkNotNull(game.fight)
            var frame = 0
            while (game.running) {
                if (frame % 5 == 1) game.toggleSpeed()
                val restored = copy(game)
                assertNull(restored.cues.take())
                val from = game.ticks
                val to = from + if (game.fast) 2 else 1
                val round = from / ChessFight.TICKS
                val beat = fight.rounds[round]
                fun crossed(tick: Int) = round * ChessFight.TICKS + tick in (from + 1)..to
                val expected = when {
                    crossed(ChessFight.SWING) -> GameCue.SWING
                    crossed(ChessFight.IMPACT) -> GameCue.CLASH
                    crossed(ChessFight.FALL) && beat.before.indices.any {
                        beat.before[it] > 0 && beat.after[it] == 0
                    } -> GameCue.KNOCKOUT
                    else -> null
                }
                game.advance()
                restored.advance()
                assertEquals(expected, game.cues.take())
                assertEquals(expected, restored.cues.take())
                assertEquals(game.ticks, restored.ticks)
                assertEquals(game.result, restored.result)
                assertTrue(++frame < 500)
            }
            if (wave == 0) assertNull(game.visibleFight) else {
                assertEquals(OrbitResult.WON, game.result)
                assertNull(game.fight)
                assertSame(fight, game.visibleFight)
                assertEquals(fight.rounds.lastIndex, game.visibleTicks / ChessFight.TICKS)
                assertTrue(fight.rounds.last().after.drop(6).all { it == 0 })
                assertNull(copy(game).visibleFight)
            }
        }
    }
}
