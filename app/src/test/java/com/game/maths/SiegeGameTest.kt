package com.game.maths

import androidx.compose.ui.unit.dp
import com.game.maths.SiegeCard.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class SiegeGameTest {
    @Test fun stackedHandFitsBothRowsWithoutReducingTheTwoLanesOrHidingTheBottomCards() {
        val scale = orbitLabelScale(395, 320, 2f)
        val board = 320.dp - 52.dp
        val bars = 18.dp * scale * 1.2f * 2
        val space = board - bars - 10.dp // padding and four row gaps
        val row = siegeStackedRowHeight(space, board * .22f)
        assertEquals(55.dp, row)
        assertTrue(space - row * 2 >= 100.dp)
        assertEquals(48.dp, siegeStackedRowHeight(196.dp, 56.dp))
        assertEquals(48.dp, siegeStackedRowHeight(170.dp, 56.dp))
        assertEquals(72.dp, siegeStackedRowHeight(280.dp, 72.dp))
    }

    private fun SiegeGame.bytes(): ByteArray {
        val buffer = ByteArrayOutputStream()
        save(BattleWriter(buffer))
        return buffer.toByteArray()
    }

    private fun copy(game: SiegeGame): SiegeGame {
        val state = game.bytes()
        val reader = BattleReader(ByteArrayInputStream(state))
        return SiegeGame.load(game.stage, reader).also {
            assertArrayEquals(state, it.bytes())
            assertEquals(0, reader.available())
        }
    }

    private fun SiegeGame.use(card: SiegeCard, lane: Int, column: Int = 2) {
        if (active != card) select(deck.indexOf(card))
        assertEquals(card, active)
        val before = energy
        assertTrue("Cannot deploy ${card.title} in ${stage}/${battle.ticks}: $hint", highlight(lane, column))
        play(lane, column)
        assertEquals(before - card.energy, energy)
        assertNull(active)
    }

    @Test fun unopenedBattleIsFrozenAndOneAnswerCoversTheFirstDeployment() {
        assertEquals(20, SiegeWorld.stages.size)
        assertEquals(2, SiegeWorld.stages.count { it.bonus })
        for (stage in 1..SiegeWorld.stages.size) {
            val game = SiegeGame(stage, 88)
            assertNull(game.deckError(game.deck))
            game.play(0, 2)
            val first = game.deck.first { !it.spell && it.energy <= 4 }
            game.select(game.deck.indexOf(first))
            game.play(0, 2)
            repeat(80) { game.advance() }
            assertFalse(game.started)
            assertEquals(0, game.battle.ticks)
            assertEquals(3, game.charges)
            assertTrue(game.battle.units.isEmpty())
            game.earn()
            assertEquals(first, game.active)
            game.use(first, 0)
            assertTrue(game.running)
            assertEquals(2, game.charges)
            assertEquals(first.amount, game.battle.units.size)
        }
    }

    @Test fun emptyTargetCooldownCancelAndStaleSelectionSpendNothing() {
        val game = SiegeGame(1, 8)
        repeat(10) { game.earn() }
        assertEquals(12, game.energy)
        assertEquals(0, game.charges)
        assertNull(game.reward)
        game.select(4)
        game.play(0, 1)
        assertFalse(game.running)
        assertEquals(12, game.energy)
        game.select(0)
        game.play(-1, 0)
        game.play(0, 3)
        game.play(0, -1)
        game.play(0, 1, METEOR)
        assertEquals(HOUND, game.active)
        assertEquals(12, game.energy)
        game.use(HOUND, 0)
        game.play(0, 1, HOUND)
        game.select(0)
        game.play(0, 0)
        assertTrue(game.cancel())
        assertFalse(game.cancel())
        game.select(4)
        game.play(1, 5)
        assertEquals(METEOR, game.active)
        assertEquals(10, game.energy)
        assertEquals(0, game.cooling(METEOR))
        val spawn = game.next
        repeat(spawn.at) { game.advance() }
        assertEquals(HOUND, game.battle.units.single { it.foe }.card)
        game.use(METEOR, spawn.lane, spawn.x / 200)
        assertEquals(6, game.energy)
        assertEquals(HOUND.hp - METEOR.power, game.battle.units.single { it.foe }.hp)
        assertEquals(METEOR.cooldown, game.cooling(METEOR))
    }

    @Test fun reservesRefillOnlyOnTheGameClockAndNeverOverflow() {
        // This check needs four full supply periods before either tower falls.
        // Use the high-HP, fast-refill field instead of the short tutorial duel.
        // Legacy checkpoints continue to use manual withdrawals exclusively.
        val game = SiegeGame(17, 110, version = 2)
        repeat(3) { game.earn() }
        game.use(GUARD, 1, 0)
        val period = game.route.answerPeriod
        repeat(period - 1) { game.advance() }
        assertEquals(0, game.charges)
        game.openAlbum()
        val frozen = game.bytes()
        repeat(period) { game.advance() }
        game.earn()
        game.play(0, 0)
        game.select(1)
        assertArrayEquals(frozen, game.bytes())
        assertTrue(game.cancel())
        game.advance()
        assertEquals(1, game.charges)
        assertEquals(9, game.energy)
        assertNull(game.reward)
        game.use(BOW, 0)
        assertNotNull(game.reward)
        assertTrue(copy(game).supply.contains("手动"))
        game.earn()
        assertEquals(10, game.energy)
        assertEquals(0, game.charges)
        repeat(3 * period) { game.advance() }
        assertEquals(4 * period, game.battle.ticks)
        assertTrue(game.running)
        assertEquals(3, game.charges)
        game.earn()
        assertEquals(10, game.energy)
        assertEquals(3, game.charges)
        repeat(period) { game.advance() }
        assertEquals(5 * period, game.battle.ticks)
        assertEquals(3, game.charges)
    }

    @Test fun aSingleOpeningAnswerNeverGrantsAutomaticEnergyEvenWhenSupplyRefills() {
        val g = SiegeGame(17, 9)
        val practice = TacticsPractice(g, 9)
        practice.solve()
        g.use(MORTAR, 1)
        repeat(g.route.answerPeriod * 2) { g.advance() }
        assertTrue(g.running)
        assertEquals(1, practice.answered)
        assertEquals(0, g.automaticLeft)
        assertEquals(0, g.energy)
        assertEquals(3, g.charges)
        val saved = copy(g)
        assertNotNull(saved.reward)
        assertTrue(saved.supply.contains("再答2题"))
        assertEquals(0, saved.energy)
    }

    @Test fun automaticEnergyWaitsForBothCapacityAndSupplyAndNeverChargesAMiss() {
        val g = SiegeGame(17, 110)
        val period = g.route.answerPeriod
        repeat(3) { g.earn() }
        assertEquals(2, g.automaticLeft)
        assertTrue(g.supply.contains("开战后"))
        repeat(2 * period) { g.advance() }
        assertFalse(g.started)
        assertEquals(0, g.charges)
        g.use(GUARD, 1, 0)
        repeat(period) { g.advance() }
        assertEquals(9, g.energy)
        assertEquals(1, g.charges)
        assertEquals(2, g.automaticLeft)
        g.select(g.deck.indexOf(BOW))
        g.play(0, 5)
        assertEquals(9, g.energy)
        assertEquals(1, g.charges)
        assertEquals(0, g.cooling(BOW))
        g.use(BOW, 0)
        assertEquals(6, g.energy)
        assertNull(g.reward)
        g.earn()
        assertEquals(6, g.energy)
        g.openAlbum()
        val held = copy(g)
        val frozen = held.bytes()
        repeat(period) { held.advance() }
        assertArrayEquals(frozen, held.bytes())
        assertTrue(held.cancel())
        held.advance()
        assertEquals(10, held.energy)
        assertEquals(0, held.charges)
        assertEquals(1, held.automaticLeft)
        assertTrue(held.supply.contains("自动 +4"))
        held.use(MORTAR, 1)
        repeat(period - 2) { held.advance() }
        assertEquals(period * 2 - 1, held.battle.ticks)
        assertEquals(6, held.energy)
        assertEquals(0, held.charges)
        val resumed = copy(held)
        resumed.advance()
        assertEquals(0, resumed.automaticLeft)
        assertEquals(10, resumed.energy)
        assertEquals(0, resumed.charges)
        resumed.use(BOW, 0)
        repeat(period) { resumed.advance() }
        assertEquals(7, resumed.energy)
        assertEquals(1, resumed.charges)
        assertNotNull(resumed.reward)
        resumed.earn()
        assertEquals(11, resumed.energy)
        assertEquals(0, resumed.charges)
    }

    @Test fun thirdAnswerDoesNotStackWithAutomaticWithdrawalsOrCreditPhantomPractice() {
        val g = SiegeGame(17, 41)
        val run = OrbitSession(g, BattleRandom(14))
        val settings = GameSettings()
        var now = 0L
        fun solve() {
            assertTrue(run.open(settings, now))
            val task = checkNotNull(run.pending)
            now += 2000
            assertEquals(AttemptOutcome.CORRECT, run.answer(task, task.problem.answer.toDouble(), now))
            assertEquals(AttemptOutcome.IGNORED, run.answer(task, task.problem.answer.toDouble(), now))
        }
        // Spend exactly four each time and let the reserve return to three.
        repeat(2) {
            solve()
            g.use(MORTAR, 0)
            repeat(g.route.answerPeriod) { g.advance() }
            assertEquals(3, g.charges)
            assertEquals(0, g.energy)
        }
        solve()
        assertEquals(2, g.automaticLeft)
        assertEquals(2, g.charges)
        assertEquals(4, g.energy)
        assertFalse(run.open(settings, now))
        val book = OrbitBook(OrbitKind.SIEGE).capture(run, now)
        val restored = OrbitBook.decode(OrbitKind.SIEGE, book.encode()).resume(17)
        val resumed = restored.game as SiegeGame
        repeat(2) { i ->
            val old = resumed.energy
            assertNull(resumed.reward)
            assertFalse(restored.open(settings, now))
            repeat(SiegeGame.RECEIPT_TICKS - 1) {
                resumed.earn()
                resumed.advance()
                assertEquals(old, resumed.energy)
            }
            resumed.advance()
            assertEquals(old + 4, resumed.energy)
            assertEquals(1 - i, resumed.charges)
            assertEquals(1 - i, resumed.automaticLeft)
            assertTrue(resumed.automaticReceipt)
            assertEquals(3, restored.answered)
            assertEquals(3, restored.firstTry)
            copy(resumed)
        }
        assertEquals(12, resumed.energy)
        repeat(resumed.route.answerPeriod) { resumed.advance() }
        assertFalse(resumed.automaticReceipt)
        assertEquals(1, resumed.charges)
        resumed.use(GUARD, 1)
        resumed.use(BOW, 1)
        assertEquals(6, resumed.energy)
        assertNotNull(resumed.reward)
        assertEquals(3, restored.answered)
    }

    @Test fun aFinalImpactOnTheRefillTickCannotSpendAnotherSupply() {
        val g = SiegeGame(17, 11)
        repeat(3) { g.earn() }
        g.use(MORTAR, 1)
        val end = g.route.answerPeriod
        repeat(end - 1) { g.advance() }
        repeat(7) { g.battle.shots += SiegeShot(RAM, true, 0, 80, 0, 0, 99, end - 1, end) }
        g.advance()
        assertEquals(OrbitResult.LOST, g.result)
        assertEquals(8, g.energy)
        assertEquals(2, g.automaticLeft)
        assertFalse(g.automaticReceipt)
        assertTrue(g.hint.contains("我方防御塔被攻破"))
        assertFalse(g.supply.contains("补给"))
        assertFalse(g.supply.contains("自动"))
    }

    @Test fun spellAndCapacityWarningsFollowTheCurrentBoardEvenBeforeTheNoticeTimeout() {
        val game = SiegeGame(1, 5)
        repeat(3) { game.earn() }
        game.use(GUARD, 1)
        game.select(game.deck.indexOf(METEOR))
        repeat(game.next.at - 1) { game.advance() }
        game.play(1, 0)
        assertFalse(game.ready(METEOR))
        assertTrue(game.hint.contains("等对手"))
        assertEquals(9, game.energy)
        val order = game.next
        val restored = copy(game)
        restored.advance()
        assertTrue(restored.ready(METEOR))
        assertTrue(restored.highlight(order.lane, order.x / 200))
        assertTrue(restored.hint.contains("亮格"))
        assertFalse(restored.hint.contains("没有对手"))
        restored.play(1, 0)
        assertEquals(9, restored.energy)
        assertEquals(0, restored.cooling(METEOR))
        val beforeImpact = restored.impactCount
        restored.use(METEOR, order.lane, order.x / 200)
        assertEquals(beforeImpact + 1, restored.impactCount)
        val receipt = restored.hint
        restored.play(order.lane, order.x / 200)
        assertEquals(receipt, restored.hint)
        assertFalse(restored.ready(METEOR))
        assertEquals(6, siegeSeconds(restored.cooling(METEOR)))
        assertEquals(5, restored.energy)

        val group = SiegeGame(1, 4)
        repeat(3) { group.earn() }
        group.use(HOUND, 0)
        repeat(SiegeBattle.SIDE_CAP - 1) { assertTrue(group.battle.place(HOUND, 0, 0)) }
        group.select(group.deck.indexOf(GUARD))
        group.play(0, 0)
        assertFalse(group.ready(GUARD))
        assertTrue(group.hint.contains("已满"))
        group.battle.units.last().hp = 0
        group.advance()
        assertTrue(group.ready(GUARD))
        assertFalse(group.hint.contains("已满"))
    }

    @Test fun v1SavesKeepTheSameWavePlanAndClockIncludingASecondResume() {
        for (stage in listOf(1, 2, 3, 4, 5, 6, 7, 10, 19, 20)) {
            val old = SiegeGame(stage, 29, version = 1)
            val fresh = SiegeGame(stage, 29)
            assertFalse(old.assisted)
            assertTrue(fresh.assisted)
            assertNotEquals(old.route, fresh.route)
            assertEquals(old.deck, fresh.deck)
            assertEquals(old.route.answerPeriod, fresh.route.answerPeriod)
            assertEquals(old.route.seconds, fresh.route.seconds)
            if (stage == 1) assertEquals(260, old.route.integrity)
            if (stage == 19) assertEquals(90, old.route.interval)
            repeat(3) { old.earn() }
            old.use(old.deck.first { !it.spell }, 0)
            repeat(70) { old.advance() }
            val saved = copy(old)
            repeat(350) { saved.advance(); old.advance() }
            assertEquals(old.route, saved.route)
            assertArrayEquals(old.bytes(), saved.bytes())
            assertEquals(old.next, copy(saved).next)
        }
    }

    @Test fun twoAnswersAndAnUnattendedOpeningNoLongerClearTheTutorial() {
        for (seed in 0L..7L) {
            fun rush(version: Int): SiegeGame {
                val game = SiegeGame(1, seed, version = version)
                repeat(2) { game.earn() }
                game.use(PACK, 0)
                repeat(40) { game.advance() }
                game.use(HOUND, 0)
                repeat(40) { game.advance() }
                game.use(PACK, 0)
                assertEquals(0, game.energy)
                repeat(game.route.seconds * 20) { game.advance() }
                return game
            }
            assertEquals(OrbitResult.WON, rush(1).result)
            assertNotEquals(OrbitResult.WON, rush(2).result)
            assertNotEquals(OrbitResult.WON, rush(3).result)
        }
    }

    @Test fun albumReflowAndStaleEditsCannotReplaceAnotherSlotOrOverwriteTheFavourite() {
        val game = SiegeGame(3, 9L)
        val guard = OrbitTapGuard()
        game.openAlbum()
        val original = game.deck
        assertEquals(listOf(HOUND, GUARD, BOW, MORTAR, METEOR), original)
        assertTrue(game.rememberDeck(original))
        val firstSlot = game.albumTouchPage(0, PACK)
        assertFalse(guard.block(firstSlot, 100L, 100f, 100f))
        assertTrue(guard.block(game.albumTouchPage(1, PACK), 140L, 100f, 100f))
        assertTrue(guard.block(game.albumTouchPage(0, GUARD), 150L, 100f, 100f))
        val replaceHound = original.toMutableList().apply { this[0] = PACK }
        val replaceGuard = original.toMutableList().apply { this[1] = PACK }
        assertNull(game.deckError(replaceGuard))
        assertTrue(game.applyDeck(replaceHound, original))
        assertTrue(guard.block(game.albumTouchPage(0, PACK), 160L, 100f, 100f))
        val saved = game.bytes()
        assertFalse(game.applyDeck(replaceGuard, original))
        assertFalse(game.rememberDeck(original))
        assertFalse(game.useFavourite(original))
        assertArrayEquals(saved, game.bytes())
        val restored = copy(game)
        assertEquals(replaceHound, restored.deck)
        assertTrue(restored.useFavourite(replaceHound))
        assertEquals(original, restored.deck)
    }

    @Test fun lineupRulesProtectAntiAirAndCurrentBattleAndFavouriteSurvivesOlderSaves() {
        val early = SiegeGame(1, 4)
        early.openAlbum()
        assertFalse(early.applyDeck(listOf(HOUND, GUARD, BOW, PACK, RAM)))
        assertTrue(early.cancel())
        var book = OrbitBook(OrbitKind.SIEGE).capture(OrbitSession(early), 0)
        val late = SiegeGame(20, 1)
        late.openAlbum()
        assertFalse(late.applyDeck(listOf(HOUND, HOUND, PACK, BOW, RAM)))
        assertFalse(late.applyDeck(listOf(HOUND, GUARD, PACK, BLADE, RAM)))
        assertFalse(late.applyDeck(listOf(HOUND, GUARD, BOW, PACK, BARGE)))
        assertFalse(late.applyDeck(listOf(BOW, PACK, GUST, METEOR, WARD)))
        val custom = listOf(BOW, GUARD, RAM, FROST, WARD)
        assertTrue(late.applyDeck(custom))
        late.rememberDeck()
        late.cancel()
        late.earn()
        late.use(FROST, 1)
        late.openAlbum()
        assertFalse(late.applyDeck(late.route.suggested))
        late.cancel()
        assertEquals(custom, late.deck)
        book = book.capture(OrbitSession(late), 10)
        val old = book.resume(1).game as SiegeGame
        assertTrue(old.discovered(FROST))
        assertFalse(old.favouriteReady)
        assertTrue(old.battle.units.isEmpty())
        val again = SiegeGame(20, 8, old.profile())
        again.openAlbum()
        assertTrue(again.useFavourite())
        assertEquals(custom, again.deck)
    }

    @Test fun reloadingDuringAnAttackPreservesProjectilesSelectionAndOpponentPlan() {
        for (stage in listOf(1, 6, 13, 18, 20)) {
            val game = SiegeGame(stage, 2026)
            repeat(3) { game.earn() }
            game.use(GUARD, 0)
            game.use(BOW, 0, 1)
            while (game.battle.shots.isEmpty() && game.running && game.battle.ticks < 200) game.advance()
            assertTrue(game.battle.shots.isNotEmpty())
            game.select(2)
            val restored = copy(game)
            repeat(700) {
                game.advance()
                restored.advance()
            }
            assertArrayEquals(game.bytes(), restored.bytes())
            copy(restored)
        }
    }

    @Test fun chargesCanNotRollOverAndOneDispatchCannotWinByWaiting() {
        for (stage in 1..20) {
            val game = SiegeGame(stage, 2)
            game.earn()
            val card = game.deck.first { !it.spell && it.energy <= 4 }
            game.use(card, 1, 2)
            repeat(game.route.seconds * 20) { game.advance() }
            assertNotEquals("Idle win on stage $stage", OrbitResult.WON, game.result)
            assertFalse(game.running)
            val settled = game.bytes()
            game.earn()
            game.advance()
            game.select(1)
            game.play(0, 2)
            assertArrayEquals(settled, game.bytes())
        }
    }

    @Test fun meleeIgnoresAircraftButArrowsLandAndSpellsRespectBothSideAndLane() {
        val battle = SiegeBattle(SiegeRoutes.all[12], 33)
        val enemy = battle.next
        repeat(enemy.at) { battle.step() }
        assertEquals(GLIDER, battle.units.single().card)
        assertTrue(battle.place(GUARD, enemy.lane, 2))
        repeat(55) { battle.step() }
        assertTrue(battle.shots.none { it.card == GUARD })
        assertEquals(GLIDER.hp, battle.units.first { it.foe }.hp)
        assertTrue(battle.place(BOW, 0, 2))
        repeat(15) { battle.step() }
        val glider = battle.units.first { it.foe }
        assertTrue(glider.hp < GLIDER.hp)
        assertFalse(battle.place(METEOR, 1, 2))
        val oldX = glider.x
        assertTrue(battle.place(GUST, 0, glider.x / 200))
        assertTrue(glider.x > oldX)
        val frozen = glider.x
        repeat(6) { battle.step() }
        assertEquals(frozen, glider.x)
    }

    @Test fun wardAppliesOnceToNearbyAlliesAndAFighterSlotDoesNotDuplicate() {
        val battle = SiegeBattle(SiegeRoutes.all[10], 70)
        assertFalse(battle.place(WARD, 0, 1))
        assertTrue(battle.place(PACK, 0, 1))
        assertTrue(battle.place(GUARD, 1, 1))
        assertTrue(battle.place(WARD, 0, 1))
        assertFalse(battle.place(WARD, 0, 1))
        assertEquals(3, battle.units.count { it.ward > 0 })
        repeat(20) { battle.place(PACK, 0, 0) }
        assertTrue(battle.units.size <= SiegeBattle.SIDE_CAP)
        assertEquals(battle.units.size, battle.units.map { it.id }.toSet().size)
    }

    @Test fun firstThreatInEachLaneIsAnnouncedBeforeItSpawns() {
        for (stage in 1..20) {
            val battle = SiegeBattle(SiegeRoutes.all[stage - 1], 0)
            repeat(2) { lane ->
                val order = battle.next
                assertEquals(lane, order.lane)
                val delta = order.at - battle.ticks
                assertTrue(delta >= 40)
                repeat(delta - 1) { battle.step() }
                assertTrue(battle.units.none { it.foe && it.lane == lane })
                battle.step()
                assertTrue(battle.units.any { it.foe && it.lane == order.lane && it.card == order.card })
            }
        }
    }

    @Test fun everyImpactOnTheLastTickCountsBeforeCheckingTheWinningSide() {
        val route = SiegeRoutes.all.first().copy(seconds = 1, integrity = 17)
        for (firstFoe in listOf(false, true)) {
            val duel = SiegeBattle(route, 9)
            repeat(18) { duel.step() }
            for (foe in listOf(firstFoe, !firstFoe)) {
                duel.shots += SiegeShot(RAM, foe, 0, if (foe) 80 else 1120,
                    if (foe) 0 else 1200, 0, RAM.power, 18, 20)
            }
            duel.step()
            assertEquals(OrbitResult.PLAYING, duel.result)
            duel.step()
            assertEquals(OrbitResult.DRAW, duel.result)
            assertEquals(0, duel.home)
            assertEquals(0, duel.rival)
            assertEquals(2, duel.impactCount)
            duel.step()
            assertEquals(20, duel.ticks)
        }
        val timer = SiegeBattle(route, 8)
        repeat(20) { timer.step() }
        assertEquals(OrbitResult.DRAW, timer.result)
        assertEquals(route.integrity, timer.home)
    }

    @Test fun eachMapSupportsAWinWithAVisibleFiveCardDeck() {
        var previous = 0.0
        for (stage in 1..20) {
            val outcomes = (0L..7L).map { simulate(stage, it) }
            val wins = outcomes.count { it.won }
            println("siege stage $stage: $wins/8 clear, answers=${outcomes.sumOf { it.answers } / 8.0}, " +
                "seconds=${outcomes.sumOf { it.seconds } / 8.0}")
            assertTrue("No tested route on stage $stage", wins > 0)
            val duration = outcomes.map { it.seconds }.average()
            if (stage <= 7) {
                assertTrue("Unexpected opening rush at $stage", duration >= 16)
                if (stage >= 2) assertTrue("Abrupt jump at $stage", kotlin.math.abs(duration - previous) < 20)
            }
            previous = duration
        }
    }

    @Test fun slowerPlayersCanPauseToSolveAndStillClearWithTheRecommendedDeck() {
        for (stage in 1..20) {
            // Time spent answering is frozen. These four seconds are for reading and placing
            // a card, including before the second placement (no double spawn on tick zero).
            val attempts = (0L..7L).map { simulate(stage, it, cadence = 80, firstDecision = 80) }
            val wins = attempts.count { it.won }
            val floor = if (stage <= 7) 7 else if (stage <= 18) 4 else 2
            assertTrue("4s decisions, stage $stage: $wins/8", wins >= floor)
            println("siege 4s stage $stage: $wins/8, answers=${attempts.sumOf { it.answers } / 8.0}, " +
                "seconds=${attempts.sumOf { it.seconds } / 8.0}")
        }
    }

    @Test fun changingSupplyReducesPromptsWithoutChangingTheSamePlayersDeployments() {
        for (stage in listOf(1, 11, 17, 19, 20)) for (gap in listOf(19, 80)) {
            val start = if (gap == 19) 0 else gap
            var saved = 0
            for (seed in 0L..7L) {
                val manual = simulate(stage, seed, gap, start, version = 2)
                val automatic = simulate(stage, seed, gap, start)
                assertEquals("stage $stage, seed $seed, gap $gap",
                    manual.copy(answers = automatic.answers), automatic)
                saved += manual.answers - automatic.answers
            }
            assertTrue("No prompts saved on stage $stage", saved > 0)
        }
    }

    private data class Deployment(val tick: Int, val card: SiegeCard, val lane: Int, val column: Int)
    private data class Simulation(
        val won: Boolean, val answers: Int, val ticks: Int, val home: Int, val rival: Int,
        val deployments: List<Deployment>
    ) {
        val seconds get() = ticks / 20
    }

    private fun simulate(stage: Int, seed: Long, cadence: Int = 19, firstDecision: Int = 0, version: Int = 3): Simulation {
        val game = SiegeGame(stage, seed, version = version)
        val practice = TacticsPractice(game, seed)
        val deck = game.deck
        val battle = game.battle
        fun charge() {
            if (game.reward != null) {
                val balance = game.energy
                val supplies = game.charges
                val frozen = battle.ticks
                practice.solve()
                assertEquals(balance + 4, game.energy)
                assertEquals(supplies - 1, game.charges)
                assertEquals(frozen, battle.ticks)
            }
        }
        repeat(3) { charge() }
        val launchLane = if (seed % 2 == 0L) 0 else 1
        val opening = listOf(GUARD, BLADE, PACK, HOUND).firstOrNull { it in deck } ?: deck.first()
        val deployments = mutableListOf(Deployment(0, opening, launchLane, 2))
        var automatic = 0
        game.use(opening, launchLane)
        while (game.running) {
            if (battle.ticks >= firstDecision && (battle.ticks - firstDecision) % cadence == 0) {
                charge()
                val enemies = battle.units.filter { it.foe }
                val close = enemies.minByOrNull { it.x }
                val lane = if (close != null && close.x < 530) close.lane else launchLane
                val rangedFirst = close?.card?.flying == true || battle.units.any { !it.foe && it.lane == lane }
                val priority = if (rangedFirst) listOf(BOW, MORTAR, GLIDER, FROST, RAM, GUARD, BLADE, PACK, HOUND)
                    else listOf(GUARD, BLADE, RAM, PACK, BOW, HOUND, MORTAR, GLIDER, FROST)
                val next = priority.firstOrNull {
                    it in deck && game.energy >= it.energy && game.cooling(it) == 0 && battle.room(it)
                }
                if (next != null) {
                    val column = if (next.antiair && close != null && close.x < 580) 1 else 2
                    game.use(next, lane, column)
                    deployments.add(Deployment(battle.ticks, next, lane, column))
                }
            }
            val before = game.energy
            game.advance()
            if (before != game.energy) {
                assertEquals(before + 4, game.energy)
                assertTrue(game.automaticReceipt)
                automatic++
            }
            assertTrue(game.energy in 0..12 && game.charges in 0..3)
            assertTrue(battle.ticks <= game.route.seconds * 20)
            assertTrue(battle.units.all { it.hp in 1..it.card.hp && it.x in 0..1200 })
        }
        assertEquals(if (game.assisted) practice.answered / 3 * 2 else 0, automatic + game.automaticLeft)
        val withdrawals = practice.answered + automatic
        assertEquals(4 * withdrawals, game.energy + deployments.sumOf { it.card.energy })
        assertTrue(withdrawals <= 3 + battle.ticks / game.route.answerPeriod)
        return Simulation(game.result == OrbitResult.WON, practice.answered, battle.ticks,
            battle.home, battle.rival, deployments)
    }
}
