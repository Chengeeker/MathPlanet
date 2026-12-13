package com.game.maths

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class DefenseSpecialTest {
    private fun game(id: Int) = DefenseCampaign.level(id)!!.let {
        DefenseEngine(Random(id), it.battlefield, it).apply { start() }
    }

    private fun DefenseEngine.runFor(ms: Int, difficulty: DefenseDifficulty = DefenseDifficulty.RELAXED) =
        repeat(ms / 100) { step(100L, difficulty) }

    private fun DefenseEngine.solve(card: SupplyCard) {
        tapSupply(card, GameSettings())
        assertTrue(answer(question!!.problem.answer.toDouble(), DefenseDifficulty.RELAXED))
    }

    @Test fun onlyTheTenChallengeStagesReplaceTheSunEconomy() {
        for (id in 1..50) {
            val engine = game(id)
            val rule = engine.special
            assertEquals(id % 5 == 0, rule != null)
            if (rule == null) continue
            assertTrue(rule.cards.isNotEmpty())
            engine.runFor(10_000)
            assertTrue(engine.stars.isEmpty())
            assertEquals(0, engine.sun)
            assertFalse(engine.select(DefensePlant.CHOMPER).startsWith("已选"))
            assertNull(engine.selected)
        }
    }

    @Test fun wrongAnswersAndDeferralAreBoundToOneCardEvenIfOtherCardsArrive() {
        for (difficulty in DefenseDifficulty.entries) {
            val engine = game(50)
            val battle = engine.special!!
            val card = battle.cards.first()
            val other = battle.cards.last()
            engine.tapSupply(card, GameSettings())
            val problem = engine.question!!.problem
            engine.abandonQuestion()
            engine.tapSupply(card, GameSettings())
            assertSame(problem, engine.question!!.problem)
            engine.runFor(5000, difficulty)
            assertEquals(if (difficulty == DefenseDifficulty.RELAXED) 0L else 5000L, engine.elapsedMs)
            assertFalse(engine.answer(problem.answer + 1.0, difficulty))
            assertTrue(other in battle.cards)
            assertEquals(1, engine.answeredIncorrectly)
            if (difficulty == DefenseDifficulty.NIGHTMARE) {
                assertFalse(card in battle.cards)
                assertNull(engine.question)
                assertFalse(engine.answer(problem.answer.toDouble(), difficulty))
            } else {
                assertSame(problem, engine.question!!.problem)
                assertTrue(engine.answer(problem.answer.toDouble(), difficulty))
                assertSame(card, battle.picked)
                assertFalse(engine.tapCell(2, 8).startsWith("已种下"))
                assertSame(card, battle.picked)
                assertTrue(engine.tapCell(2, 0).startsWith("已种下"))
                assertFalse(card in battle.cards)
                assertNull(engine.selected)
                assertTrue(engine.readyAt.isEmpty())
            }
        }
    }

    @Test fun fireAndIceUseDifferentCountersAndWrongLaneDoesNotSpend() {
        val engine = game(50)
        val battle = engine.special!!
        val mech = battle.mech!!
        engine.runFor(12_000)
        assertTrue(mech.active)
        assertEquals(OrbKind.FIRE, mech.kind)
        assertTrue(engine.zombies.isNotEmpty())
        engine.solve(battle.cards.first { it.plant == DefensePlant.ICE })
        engine.runFor(5600)
        assertNotNull(mech.ballX)
        engine.tapCell((mech.row + 1) % 5, 0)
        assertFalse(mech.active)
        assertTrue(mech.staggerMs > 0L)
        engine.runFor(19_400)
        assertEquals(OrbKind.ICE, mech.kind)
        assertTrue(mech.active)
        val chili = battle.cards.first { it.plant == DefensePlant.JALAPENO }
        engine.solve(chili)
        engine.tapCell((mech.row + 1) % 5, 0)
        assertTrue(mech.active)
        assertSame(chili, battle.picked)
        engine.tapCell(mech.row, 0)
        assertFalse(mech.active)
        assertNull(battle.picked)
    }

    @Test fun nightmareDestroysOriginalCounterAndSendsNewLockedCard() {
        val engine = game(50)
        engine.runFor(4000)
        val battle = engine.special!!
        val ice = battle.cards.first { it.plant == DefensePlant.ICE }
        engine.tapSupply(ice, GameSettings())
        engine.answer(engine.question!!.problem.answer + 1.0, DefenseDifficulty.NIGHTMARE)
        assertFalse(ice in battle.cards)
        engine.runFor(2100, DefenseDifficulty.NIGHTMARE)
        val again = battle.cards.first { it.plant == DefensePlant.ICE }
        assertNotSame(ice, again)
        assertFalse(again.ready)
        assertNull(again.problem)
    }

    @Test fun anUnopposedOrbClearsOnlyOneLaneAndItsCleaner() {
        val engine = game(50)
        engine.runFor(12_000)
        val row = engine.special!!.mech!!.row
        engine.runFor(12_000)
        assertTrue(engine.plants.none { it.row == row })
        assertEquals(12, engine.plants.size)
        assertFalse(row in engine.mowerRows)
        assertEquals(4, engine.mowerRows.size)
    }

    @Test fun rollingAndHammerAttacksRequireMathAndHaveRealTargets() {
        val bowling = game(5)
        bowling.specialEnemy(ZombieKind.DRIFTER, 2, 2f)
        bowling.tapCell(2, 0)
        assertTrue(bowling.special!!.nuts.isEmpty())
        bowling.solve(bowling.special!!.cards.first())
        bowling.tapCell(2, 0)
        bowling.runFor(600)
        assertEquals(1, bowling.special!!.hits)
        assertNotEquals(2, bowling.special!!.nuts.single().row)
        val tap = game(15)
        val hammer = tap.special!!.cards.first()
        tap.solve(hammer)
        tap.tapCell(0, 0)
        assertEquals(3, hammer.uses)
        tap.runFor(2100)
        val enemy = tap.zombies.single()
        tap.tapCell(enemy.row, enemy.x.toInt())
        assertEquals(1, tap.special!!.hits)
        assertEquals(2, hammer.uses)
    }

    @Test fun vasesRevealBothRewardsAndThreatsWithoutOrdinaryWaves() {
        val game = game(35)
        val battle = game.special!!
        val marked = battle.vases.first { it.marked }
        game.tapCell(marked.row, marked.col)
        assertEquals(2, battle.cards.size)
        assertFalse(battle.cards.first().ready)
        val hostile = battle.vases.first { it.card == null }
        game.tapCell(hostile.row, hostile.col)
        assertEquals(1, game.zombies.size)
        assertEquals(13, battle.vases.size)
        game.runFor(155_000)
        assertFalse(game.finished)
    }

    @Test fun stormMiniatureAndAirdropAreActiveOnlyOnTheirOwnBoards() {
        val storm = game(40)
        storm.runFor(4000)
        assertTrue(storm.isFogged(2, 8))
        storm.runFor(6000)
        assertFalse(storm.isFogged(2, 8))
        val mini = game(25)
        mini.runFor(41000)
        assertTrue(mini.zombies.size >= 2)
        assertTrue(mini.zombies.all { it.health <= it.type.health / 4 })
        val raid = game(45)
        raid.runFor(18_000)
        assertNotNull(raid.special!!.drop)
        raid.runFor(3500)
        assertTrue(raid.zombies.any { it.type == ZombieKind.BUNGEE })
    }

    @Test fun realConveyorAndLobbersCanWinFinaleWithoutInjectingDamage() {
        for (difficulty in DefenseDifficulty.entries) {
            val game = game(50)
            val battle = game.special!!
            val mech = battle.mech!!
            var count = 0
            var fired = 0
            for (frame in 1..3000) {
                game.step(100L, difficulty)
                if (game.finished) break
                if (frame % 20 != 0) continue
                val counter = battle.cards.firstOrNull { mech.active && it.plant == mech.kind.counter }
                val cell = game.plants.filter { it.type == DefensePlant.FLOWERPOT }.sortedBy { it.col }
                    .firstOrNull { pot -> game.plants.none { it.row == pot.row && it.col == pot.col && it.stackLayer > 0 } }
                if (counter == null && cell == null) continue
                val card = counter ?: battle.cards.firstOrNull {
                    it.plant in setOf(DefensePlant.CABBAGE, DefensePlant.KERNEL, DefensePlant.MELON)
                } ?: continue
                game.tapSupply(card, GameSettings())
                val problem = checkNotNull(game.question).problem
                game.runFor(1800, difficulty)
                if (game.finished) break
                assertTrue(game.answer(problem.answer.toDouble(), difficulty))
                if (counter != null) {
                    if (mech.health == 0) {
                        // In a running quiz, an airborne melon can finish the boss before the answer.
                        assertNotEquals(DefenseDifficulty.RELAXED, difficulty)
                        assertFalse(mech.active)
                        assertTrue(card in battle.cards && card.ready)
                    } else {
                        val result = game.tapCell(mech.row, 0)
                        assertTrue("$difficulty at ${game.elapsedMs}ms, hp=${mech.health}: $result", result.startsWith("已化解"))
                        fired++
                    }
                } else {
                    checkNotNull(cell)
                    val result = game.tapCell(cell.row, cell.col)
                    assertTrue("$difficulty at ${game.elapsedMs}ms, hp=${mech.health}: $result", result.startsWith("已种下"))
                    count++
                }
            }
            assertTrue("difficulty=$difficulty hp=${mech.health} plants=$count counters=$fired", game.won)
            assertTrue(fired >= 2)
            assertEquals(0, mech.health)
            assertTrue(game.zombies.isEmpty())
            game.reset()
            game.start()
            assertFalse(game.finished)
            assertEquals(0, game.answeredCorrectly)
            assertEquals(mech.maxHealth, game.special!!.mech!!.health)
        }
    }
}
