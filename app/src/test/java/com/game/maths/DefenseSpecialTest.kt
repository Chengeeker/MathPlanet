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

    private fun DefenseEngine.unlock(card: SupplyCard) {
        assertFalse(card.unlocked)
        tapSupply(card, GameSettings())
        assertTrue(answer(question!!.problem.answer.toDouble(), DefenseDifficulty.RELAXED))
        assertTrue(card.unlocked)
        assertNull(selected)
        assertNull(special!!.picked)
    }

    private fun DefenseEngine.unlockAndPick(card: SupplyCard) {
        unlock(card)
        tapSupply(card, GameSettings())
        assertSame(card, special!!.picked)
        assertNull(question)
    }

    @Test fun onlyTheTenChallengeStagesReplaceTheSunEconomy() {
        for (id in 1..50) {
            val engine = game(id)
            val rule = engine.special
            assertEquals(id % 5 == 0, rule != null)
            if (rule == null) continue
            assertTrue(rule.cards.isNotEmpty())
            assertTrue(rule.cards.none { it.unlocked })
            engine.runFor(10_000)
            assertTrue(engine.stars.isEmpty())
            assertEquals(0, engine.sun)
            assertFalse(engine.select(DefensePlant.CHOMPER).startsWith("已选"))
            assertNull(engine.selected)
        }
    }

    @Test fun bankCardsIndividuallyAndPickOneLaterWithoutAnotherQuestion() {
        val game = game(10)
        val battle = game.special!!
        val pea = battle.cards[0]
        val double = battle.cards[1]
        game.unlock(pea)
        game.unlock(double)
        game.tapCell(0, 0)
        assertTrue(game.plants.isEmpty())
        game.runFor(45_000)
        assertEquals(8, battle.cards.size)
        assertTrue(pea.unlocked && double.unlocked)
        assertTrue(battle.cards.any { it.plant == pea.plant && !it.unlocked })
        game.tapSupply(pea, GameSettings())
        game.tapSupply(pea, GameSettings())
        assertNull(battle.picked)
        game.tapSupply(double, GameSettings())
        assertNull(game.question)
        assertTrue(game.tapCell(0, 0).startsWith("已种下"))
        assertTrue(pea in battle.cards && pea.unlocked)
        assertFalse(double in battle.cards)
        assertEquals(2, game.answeredCorrectly)
        game.runFor(3000)
        assertEquals(7, battle.cards.size)
        game.runFor(6000)
        assertEquals(8, battle.cards.size)
        assertFalse(battle.cards.last().unlocked)
    }

    @Test fun nightmareMistakeDoesNotSpendAnUnlockedCopyOfTheSamePlant() {
        val game = game(5)
        val battle = game.special!!
        val (first, second) = battle.cards
        assertEquals(first.plant, second.plant)
        game.unlock(first)
        game.tapSupply(second, GameSettings())
        assertFalse(game.answer(game.question!!.problem.answer + 1.0, DefenseDifficulty.NIGHTMARE))
        assertTrue(first in battle.cards && first.unlocked)
        assertFalse(second in battle.cards)
        game.tapCell(2, 0)
        assertTrue(battle.nuts.isEmpty())
        game.tapSupply(first, GameSettings())
        game.tapCell(2, 0)
        assertEquals(1, battle.nuts.size)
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
                assertTrue(card.unlocked)
                assertNull(battle.picked)
                assertNull(engine.selected)
                engine.tapSupply(card, GameSettings())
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
        engine.unlockAndPick(battle.cards.first { it.plant == DefensePlant.ICE })
        engine.runFor(5600)
        assertNotNull(mech.ballX)
        engine.tapCell((mech.row + 1) % 5, 0)
        assertFalse(mech.active)
        assertTrue(mech.staggerMs > 0L)
        engine.runFor(19_400)
        assertEquals(OrbKind.ICE, mech.kind)
        assertTrue(mech.active)
        val chili = battle.cards.first { it.plant == DefensePlant.JALAPENO }
        engine.unlockAndPick(chili)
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
        assertFalse(again.unlocked)
        assertNull(again.problem)
    }

    @Test fun bothOrbsTakeTenSecondsAndClearOnlyTheTargetLane() {
        val engine = game(50)
        val mech = engine.special!!.mech!!
        // Isolate rolling damage from walkers that would eat pots between the two attacks.
        fun advance(ms: Int) = repeat(ms / 100) {
            engine.step(100L, DefenseDifficulty.HARD)
            engine.zombies.clear()
        }
        advance(17_000)
        for (kind in listOf(OrbKind.FIRE, OrbKind.ICE)) {
            assertEquals(kind, mech.kind)
            val row = mech.row
            val otherCleaners = engine.mowerRows - row
            val otherPots = engine.plants.filter { it.row != row }
            assertEquals(7.4f, mech.ballX!!, .001f)
            assertTrue(mech.visibleOrbX + .53f < 7.9f - .42f)
            advance(5000)
            assertEquals(3.8f, mech.ballX!!, .001f)
            assertEquals(mech.ballX!!, mech.visibleOrbX, .001f)
            advance(1800)
            if (kind == OrbKind.FIRE) assertEquals(3, engine.plants.count { it.row == row })
            advance(100)
            if (kind == OrbKind.FIRE) assertEquals(2, engine.plants.count { it.row == row })
            advance(3000)
            assertTrue(mech.active)
            if (kind == OrbKind.FIRE) assertTrue(row in engine.mowerRows)
            advance(100)
            assertFalse(mech.active)
            assertEquals(otherPots, engine.plants)
            assertEquals(otherCleaners, engine.mowerRows.toSet())
            if (kind == OrbKind.FIRE) advance(15_000)
        }
    }

    @Test fun unusedCounterSurvivesFullRailAndCanStopALateOrbWithoutAQuiz() {
        val engine = game(50)
        val battle = engine.special!!
        val mech = battle.mech!!
        engine.runFor(4000)
        val ice = battle.cards.first()
        assertEquals(DefensePlant.ICE, ice.plant)
        engine.unlock(ice)
        engine.runFor(24_000)
        assertEquals(8, battle.cards.size)
        engine.runFor(1000)
        assertEquals(9, battle.cards.size)
        val chili = battle.cards.first()
        assertEquals(DefensePlant.JALAPENO, chili.plant)
        engine.unlock(chili)
        engine.runFor(25_000)
        assertSame(ice, battle.cards.first())
        engine.runFor(21_000)
        assertTrue(mech.active)
        assertTrue(mech.ballX!! < 2f)
        engine.tapSupply(ice, GameSettings())
        assertNull(engine.question)
        assertTrue(engine.tapCell(mech.row, 0).startsWith("已化解"))
        assertFalse(mech.active)
        assertEquals(3000L, mech.exposedMs)
        assertTrue(chili in battle.cards && chili.unlocked)
    }

    @Test fun bothNutEffectsPassThroughVisibleIntermediateFrames() {
        for (kind in NutKind.entries) {
            val game = game(5)
            game.nutImpact(game.specialEnemy(ZombieKind.DRIFTER, 1, 5f), kind)
            val impact = game.explosions.single()
            assertEquals(0f, impact.progress, .001f)
            repeat(5) { game.step(impact.durationMs / 10, DefenseDifficulty.RELAXED) }
            assertEquals(.5f, impact.progress, .001f)
            repeat(5) { game.step(impact.durationMs / 10, DefenseDifficulty.RELAXED) }
            assertTrue(game.explosions.isEmpty())
        }
    }

    @Test fun normalNutStopsOnContactThenReboundsAndHitsAgain() {
        val game = game(5)
        val battle = game.special!!
        val card = battle.cards.first()
        assertEquals("普通坚果", battle.rule.label(card.plant))
        game.unlockAndPick(card)
        game.specialEnemy(ZombieKind.DRIFTER, 0, 2f)
        game.tapCell(0, 0)
        val nut = battle.nuts.single()
        assertEquals(NutKind.NORMAL, nut.kind)
        game.runFor(400)
        assertEquals(1, battle.hits)
        assertEquals(1L, game.plantHitSoundEvents)
        assertTrue(game.explosions.any { it.kind == DefenseEffectKind.NUT_IMPACT })
        assertEquals(1, nut.row)
        assertEquals(0f, nut.lane, .001f)
        val contactX = nut.x
        game.step(50L, DefenseDifficulty.RELAXED)
        assertEquals(contactX, nut.x, .001f)
        assertTrue(nut.compression > 0f)
        game.specialEnemy(ZombieKind.DRIFTER, 1, 3.8f)
        game.runFor(200)
        assertTrue(nut.lift > .9f)
        assertTrue(nut.lane in 0.4f..0.6f)
        assertTrue(nut.x > contactX)
        game.runFor(400)
        assertEquals(2, battle.hits)
        assertEquals(2L, game.plantHitSoundEvents)
        assertSame(nut, battle.nuts.single())
    }

    @Test fun separateNormalNutsMustBreakEachArmorLayerBeforeScoring() {
        for (type in listOf(ZombieKind.DRIFTER, ZombieKind.SHELL, ZombieKind.HEAVY)) {
            val game = game(5)
            val battle = game.special!!
            val target = game.specialEnemy(type, 0, 2.8f)
            val required = when (type) {
                ZombieKind.SHELL -> 2
                ZombieKind.HEAVY -> 3
                else -> 1
            }
            for (shot in 1..required) {
                if (shot == 3) game.runFor(2500) // Wait for the fourth card at 5.5 s.
                val card = battle.cards.first { it.plant.bowlingKind == NutKind.NORMAL }
                game.unlockAndPick(card)
                game.tapCell(0, 0)
                game.runFor(600)
                assertEquals(shot.toLong(), game.plantHitSoundEvents)
                if (shot < required) {
                    assertTrue(target in game.zombies)
                    assertEquals(type.health, target.health)
                    val armorGone = shot == required - 1
                    assertEquals(if (armorGone) 0 else type.armor / 2, target.armor)
                    assertEquals(armorGone, target.equipmentRemoved)
                    assertEquals(armorGone, target.gearLostMs > 0)
                    assertEquals(0, battle.hits)
                } else {
                    assertFalse(target in game.zombies)
                    assertEquals(1, battle.hits)
                }
                // Let the nut finish bouncing past this target before firing again.
                game.runFor(900)
                assertEquals(shot.toLong(), game.plantHitSoundEvents)
            }
        }
    }

    @Test fun strippingAConeStillReboundsAndCanScoreOnAnotherLane() {
        val game = game(5)
        val battle = game.special!!
        val cone = game.specialEnemy(ZombieKind.SHELL, 0, 2f)
        val plain = game.specialEnemy(ZombieKind.DRIFTER, 1, 4f)
        game.unlockAndPick(battle.cards.first())
        game.tapCell(0, 0)
        repeat(80) { game.step(16L, DefenseDifficulty.RELAXED) }
        assertTrue(cone.equipmentRemoved)
        assertEquals(cone.type.health, cone.health)
        assertTrue(cone in game.zombies)
        assertFalse(plain in game.zombies)
        assertEquals(1, battle.hits)
        assertEquals(2L, game.plantHitSoundEvents)
    }

    @Test fun explosiveNutOnlyDetonatesOnContactAndClearsNearbyEnemiesOnce() {
        val game = game(5)
        val battle = game.special!!
        val card = battle.cards.first { it.plant.bowlingKind == NutKind.EXPLOSIVE }
        assertEquals("爆炸坚果", battle.rule.label(card.plant))
        game.unlockAndPick(card)
        game.specialEnemy(ZombieKind.HEAVY, 1, 1.5f)
        game.specialEnemy(ZombieKind.DRIFTER, 3, 3.6f)
        val farRow = game.specialEnemy(ZombieKind.DRIFTER, 0, 2.4f)
        val farCol = game.specialEnemy(ZombieKind.DRIFTER, 2, 4.3f)
        game.tapCell(2, 0)
        game.runFor(300)
        assertEquals(0, battle.hits)
        assertEquals(NutKind.EXPLOSIVE, battle.nuts.single().kind)
        game.specialEnemy(ZombieKind.SHELL, 2, 2.4f)
        game.runFor(300)
        assertTrue(battle.nuts.isEmpty())
        assertEquals(3, battle.hits)
        assertEquals(1L, game.plantHitSoundEvents)
        assertEquals(1, game.explosions.count { it.kind == DefenseEffectKind.NUT_BLAST })
        assertEquals(listOf(farRow, farCol), game.zombies)
        game.runFor(1000)
        assertEquals(3, battle.hits)
        assertTrue(game.explosions.isEmpty())
    }

    @Test fun rollingAndHammerAttacksRequireMathAndHaveRealTargets() {
        val bowling = game(5)
        bowling.specialEnemy(ZombieKind.DRIFTER, 2, 2f)
        bowling.tapCell(2, 0)
        assertTrue(bowling.special!!.nuts.isEmpty())
        bowling.unlockAndPick(bowling.special!!.cards.first())
        bowling.tapCell(2, 0)
        bowling.runFor(600)
        assertEquals(1, bowling.special!!.hits)
        assertNotEquals(2, bowling.special!!.nuts.single().row)
        val tap = game(15)
        val hammer = tap.special!!.cards.first()
        tap.unlockAndPick(hammer)
        tap.tapCell(0, 0)
        assertEquals(2, hammer.uses)
        tap.runFor(2100)
        val enemy = tap.zombies.single()
        tap.tapCell(enemy.row, enemy.x.toInt())
        assertEquals(1, tap.special!!.hits)
        assertEquals(1, hammer.uses)
    }

    @Test fun vasesRevealBothRewardsAndThreatsWithoutOrdinaryWaves() {
        val game = game(35)
        val battle = game.special!!
        val marked = battle.vases.first { it.marked }
        game.tapCell(marked.row, marked.col)
        assertEquals(2, battle.cards.size)
        assertFalse(battle.cards.first().unlocked)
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
        assertFalse(ZombieKind.BUNGEE in raid.campaignLevel!!.roofZombiePool!!)
        raid.runFor(18_000)
        assertNotNull(raid.special!!.drop)
        raid.runFor(4900)
        assertNotNull(raid.special!!.drop)
        raid.runFor(100)
        assertTrue(raid.zombies.any { it.type == ZombieKind.BUNGEE })
        raid.runFor(96_000)
        assertNull(raid.special!!.drop)
    }

    @Test fun fifteenHammerHitsTakeEightAnswersAndSeventyTwoSeconds() {
        for (difficulty in DefenseDifficulty.entries) {
            val engine = game(15)
            val battle = engine.special!!
            assertEquals("星锤 ×2", battle.rule.label(DefensePlant.GRAVE))
            for (hit in 1..15) {
                engine.runFor(if (hit == 1) 1900 else 4900, difficulty)
                assertTrue(engine.zombies.isEmpty())
                engine.step(100, difficulty)
                val enemy = engine.zombies.single()
                if (battle.picked == null) engine.unlockAndPick(battle.cards.first())
                engine.tapCell(enemy.row, enemy.x.toInt())
                assertEquals(hit, battle.hits)
                assertEquals((hit + 1) / 2, engine.answeredCorrectly)
            }
            assertEquals(72_000L, engine.elapsedMs)
            engine.step(100, difficulty)
            assertTrue(engine.won)
        }
    }

    @Test fun eachConveyorUsesItsOwnClockAndUnlocksStayIndependent() {
        for (id in listOf(5, 10, 15, 20, 25, 30, 40, 45)) {
            val engine = game(id)
            val battle = engine.special!!
            val gap = battle.rule.deliveryMs.toInt()
            val first = battle.cards.first()
            engine.unlockAndPick(first)
            if (id == 15) {
                engine.runFor(2000)
                val enemy = engine.zombies.single()
                engine.tapCell(enemy.row, enemy.x.toInt())
            } else engine.tapCell(0, 0)
            engine.runFor(gap - 100 - engine.elapsedMs.toInt())
            assertTrue(battle.cards.none { it.arrivedAt > 0 })
            engine.step(100, DefenseDifficulty.RELAXED)
            assertEquals(gap.toLong(), battle.cards.last().arrivedAt)
            assertFalse(battle.cards.last().unlocked)
            if (battle.usesWaves) {
                assertEquals(10, battle.goal)
                assertTrue(3 + 150_000 / gap in 19..23)
            }
        }
        assertEquals(1, DefenseRule.BOWLING.rotation.count { it == DefensePlant.CHERRY })
        assertEquals(4, DefenseRule.BOWLING.rotation.size)
    }

    @Test fun openingEverythingAndOnlyAnsweringCannotWinButRecoveryIsPlayable() {
        val engine = game(35)
        val battle = engine.special!!
        battle.vases.toList().forEach { engine.tapCell(it.row, it.col) }
        assertEquals(11, battle.cards.size)
        engine.runFor(36_000)
        battle.cards.filter { it.plant == DefensePlant.DOUBLE }.forEach { engine.unlock(it) }
        engine.step(100, DefenseDifficulty.RELAXED)
        assertEquals(5, engine.answeredCorrectly)
        assertEquals(0, battle.hits)
        assertFalse(engine.finished)
        assertNotNull(battle.practiceRow)
        repeat(3) { index ->
            val lane = checkNotNull(battle.practiceRow)
            engine.tapSupply(battle.cards.first { it.unlocked }, GameSettings())
            assertTrue(engine.tapCell(lane, 0).startsWith("已种下"))
            val deadline = engine.elapsedMs + 25_000
            while (battle.hits == index && !engine.finished && engine.elapsedMs < deadline)
                engine.step(100, DefenseDifficulty.RELAXED)
            assertEquals(index + 1, battle.hits)
            engine.step(100, DefenseDifficulty.RELAXED)
        }
        assertEquals(3, battle.hits)
        assertTrue(engine.won)
    }

    @Test fun plantingBeforeOpeningTheVasesCanWinWithoutExtraTargets() {
        val engine = game(35)
        val battle = engine.special!!
        for (row in 0..4) {
            val vase = battle.vases.first { it.row == row && it.marked }
            engine.tapCell(row, vase.col)
            engine.unlockAndPick(battle.cards.first())
            assertTrue(engine.tapCell(row, 0).startsWith("已种下"))
        }
        battle.vases.toList().forEach { engine.tapCell(it.row, it.col) }
        engine.runFor(40_000)
        assertTrue(battle.hits >= 4)
        assertNull(battle.practiceRow)
        assertTrue(engine.won)
    }

    // Use only visible cards and legal placements. No injected damage or removed threats.
    private fun playTimedLevel(id: Int, difficulty: DefenseDifficulty, seed: Int, withMistakes: Boolean): DefenseEngine {
        val level = DefenseCampaign.level(id)!!
        val engine = DefenseEngine(Random(seed), level.battlefield, level).apply { start() }
        val battle = engine.special!!
        var nextAnswer = 0L
        var attempts = 0
        while (!engine.finished && engine.elapsedMs < 240_000) {
            engine.step(100, difficulty)
            if (engine.finished || engine.elapsedMs < nextAnswer || engine.elapsedMs >= 150_000) continue
            val card = battle.cards.firstOrNull { !it.unlocked } ?: continue
            nextAnswer = engine.elapsedMs + 9_000
            engine.tapSupply(card, GameSettings())
            val value = checkNotNull(engine.question).problem.answer
            engine.runFor(4000, difficulty)
            if (engine.finished) break
            if (++attempts % 5 == 0 && withMistakes) {
                assertFalse(engine.answer(value.toDouble() + 1, difficulty))
                if (difficulty == DefenseDifficulty.NIGHTMARE) continue
                engine.runFor(4000, difficulty)
                if (engine.finished) break
            }
            assertTrue(engine.answer(value.toDouble(), difficulty))
            engine.tapSupply(card, GameSettings())
            val front = engine.zombies.filter { it.totalHealth > 0 }.minByOrNull { it.x }
            val rows = level.activeRows.sortedBy { row ->
                engine.plants.count { it.row == row && it.stackLayer > 0 && it.type.damage > 0 } * 2 -
                    if (row == front?.row) 1 else 0
            }
            val col = when (card.plant) {
                DefensePlant.WALL, DefensePlant.MINE, DefensePlant.PUFF -> 4
                DefensePlant.CHERRY, DefensePlant.SQUASH -> front?.x?.toInt() ?: 3
                else -> 0
            }
            val order = if (col != 0 || card.plant == DefensePlant.JALAPENO)
                rows.sortedBy { it != front?.row } else rows
            place@ for (row in order) for (column in (0..8).sortedBy { kotlin.math.abs(it - col) }) {
                if (engine.tapCell(row, column).startsWith("已种下")) break@place
            }
        }
        return engine
    }

    @Test fun timedConveyorsSupportAnAnswerEveryNineBattleSeconds() {
        for (id in listOf(10, 20, 25, 30, 40, 45)) {
            for (difficulty in DefenseDifficulty.entries) {
                val engine = playTimedLevel(id, difficulty, id, false)
                val result = "level=$id $difficulty answers=${engine.answeredCorrectly} " +
                    "time=${engine.elapsedMs} lives=${engine.lives} win=${engine.won}"
                println(result)
                assertTrue(result, engine.answeredCorrectly in 10..17)
                assertTrue(result, engine.finished)
                if (difficulty == DefenseDifficulty.RELAXED) assertTrue(result, engine.won)
            }
        }
    }

    @Test fun replayVariedSpawnsAndWrongAnswersWithoutStalling() {
        for (id in listOf(10, 20, 25, 30, 40, 45)) {
            for (difficulty in DefenseDifficulty.entries) for (mistakes in listOf(false, true)) {
                val runs = (1..12).map { seed -> playTimedLevel(id, difficulty, seed, mistakes) }
                val wins = runs.count { it.won }
                val message = "level=$id $difficulty mistakes=$mistakes wins=$wins/12 " +
                    "lives=${runs.sumOf { it.lives }} answers=${runs.sumOf { it.answeredCorrectly }} " +
                    "maxMs=${runs.maxOf { it.elapsedMs }}"
                println(message)
                runs.forEachIndexed { index, game ->
                    assertTrue("$message seed=${index + 1} remaining=${game.zombies}", game.finished)
                }
                assertTrue(message, runs.all { !it.won || (it.answeredCorrectly >= 10 && it.elapsedMs >= 150_000) })
                assertTrue(message, wins > 0)
            }
        }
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
                assertNull(battle.picked)
                assertNull(game.selected)
                game.tapSupply(card, GameSettings())
                assertNull(game.question)
                if (counter != null) {
                    if (mech.health == 0) {
                        // In a running quiz, an airborne melon can finish the boss before the answer.
                        assertNotEquals(DefenseDifficulty.RELAXED, difficulty)
                        assertFalse(mech.active)
                        assertTrue(card in battle.cards && card.unlocked)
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
