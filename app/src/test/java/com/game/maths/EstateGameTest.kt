package com.game.maths

import com.game.maths.EstateGoal.*
import com.game.maths.EstatePhase.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.abs

class EstateGameTest {
    private fun EstateGame.bytes(): ByteArray {
        val stream = ByteArrayOutputStream()
        save(BattleWriter(stream))
        return stream.toByteArray()
    }

    private fun EstateGame.resume(): EstateGame {
        val data = bytes()
        val input = BattleReader(ByteArrayInputStream(data))
        return EstateGame.load(stage, input).also {
            assertEquals(0, input.available())
            assertArrayEquals(data, it.bytes())
        }
    }

    private fun EstateGame.roll(step: EstateMove) {
        assertTrue(step in plans())
        select(step.first)
        if (step.second != 0) select(step.second)
        if (step.minus) switchOperator()
        assertEquals(step, move)
        depart()
        assertEquals(WALK, phase)
        repeat(50) { if (phase == WALK) advance() }
        assertTrue(phase == OFFER || phase == REVIEW)
    }

    private fun EstateGame.placeBefore(index: Int) {
        current.position = (index + ESTATE_STOPS - hand.first()) % ESTATE_STOPS
    }

    @Test fun allBoardsHaveExactlyOneContinuousClockwiseRingAndFourCompleteShopSets() {
        assertEquals(18, estateRing.distinct().size)
        for ((i, a) in estateRing.withIndex()) {
            val b = estateRing[(i + 1) % ESTATE_STOPS]
            assertTrue(a.x in 0 until ESTATE_COLS && a.y in 0 until ESTATE_ROWS)
            assertEquals(1, abs(a.x - b.x) + abs(a.y - b.y))
        }
        for (trip in EstateTrips.all) {
            assertEquals(ESTATE_STOPS, trip.tiles.size)
            for (tile in EstateTile.entries) assertEquals(if (tile.shop) 3 else 1, trip.tiles.count { it == tile })
        }
        assertEquals(16, EstateWorld.stages.count { !it.bonus })
    }

    @Test fun onlyTheCorrectAnswerOpensTheHandAndLateTapsCannotPayTwice() {
        val g = EstateGame(1, 9)
        val s = OrbitSession(g, BattleRandom(11))
        assertFalse(g.running)
        g.depart()
        g.select(1)
        repeat(50) { g.advance() }
        assertEquals(WAIT, g.phase)
        assertEquals(100, g.current.cash)
        assertTrue(s.open(GameSettings(), 50))
        val q = s.pending!!
        assertEquals(AttemptOutcome.RETRY, s.answer(q, -100.0, 60))
        s.defer(70)
        assertTrue(s.open(GameSettings(), 80))
        assertSame(q, s.pending)
        assertEquals(AttemptOutcome.CORRECT_AFTER_RETRY, s.answer(q, q.problem.answer.toDouble(), 90))
        assertEquals(AttemptOutcome.IGNORED, s.answer(q, q.problem.answer.toDouble(), 91))
        g.earn()
        assertEquals(110, g.current.cash)
        assertNull(g.reward)
        assertEquals(listOf(1, 2, 4), g.hand)
        assertEquals(CHOOSE, g.phase)
    }

    @Test fun cardTogglesInspectionAndBackKeepTheSameHandAndDoNotCommit() {
        val g = EstateGame(1, 7)
        g.earn()
        g.select(4)
        g.select(1)
        g.switchOperator()
        assertEquals(3, g.move.steps)
        assertEquals(EstateTile.MARKET, g.preview().tile)
        g.select(2)
        assertEquals(2, g.move.steps)
        g.inspect(7)
        g.select(4)
        g.depart()
        assertEquals(CHOOSE, g.phase)
        assertEquals(7, g.resume().inspection)
        assertTrue(g.cancel())
        assertEquals(2, g.move.steps)
        g.select(4)
        assertEquals(EstateMove(2), g.move)
        assertTrue(g.cancel())
        assertFalse(g.cancel())
        g.select(9)
        g.depart()
        assertEquals(110, g.current.cash)
        assertEquals(0, g.current.position)
        assertEquals(9, g.plans().size)
    }

    @Test fun crossingTheStationIsPaidOnceBeforeTheOfferEvenAfterRestoringMidWalk() {
        var g = EstateGame(1, 7)
        g.earn()
        g.current.position = 17
        g.current.cash = 0
        g.inspect(1)
        val inspected = g.resume().details(1)
        assertTrue(inspected.contains("过站 +25"))
        assertFalse(inspected.contains("差"))
        assertTrue(g.cancel())
        g.select(2)
        val q = g.preview()
        assertTrue(q.affordable)
        assertEquals(25, q.passIncome)
        assertTrue(inspected.endsWith(q.preview))
        assertEquals(q.preview, g.details(1))
        g.depart()
        repeat(g.travelTicks) { g.advance() }
        assertEquals(0, g.current.position)
        assertEquals(25, g.current.cash)
        g = g.resume()
        g.depart()
        repeat(g.travelTicks) { g.advance() }
        assertEquals(OFFER, g.phase)
        g = g.resume()
        g.invest()
        g.invest()
        g.finishTurn(OFFER)
        assertEquals(REVIEW, g.phase)
        assertEquals(1, g.current.laps)
        assertEquals(5, g.current.cash)
        assertEquals(1, g.lots[1].level)
        assertEquals(30, g.wealth(0))
        g.finishTurn(REVIEW)
        assertEquals(THINK, g.phase)
        val before = g.resume()
        g.skipComputer(g.active, g.round)
        while (before.running) before.advance()
        assertArrayEquals(g.bytes(), before.bytes())
        assertEquals(WAIT, g.phase)
    }

    @Test fun checkingTheBoardDoesNotDealCardsAndUsesOnlyMoneyAvailableOnLanding() {
        val g = EstateGame(1, 7)
        g.current.cash = 4
        g.inspect(1)
        val before = g.bytes()
        assertTrue(g.details(1).contains("差 6 元"))
        assertFalse(g.details(1).contains("差 16 元"))
        assertEquals("本轮走不到这里", g.details(12))
        assertArrayEquals(before, g.bytes())
        g.earn()
        assertArrayEquals(before, g.bytes())
        assertTrue(g.cancel())
        g.earn()
        assertEquals(14, g.current.cash)
        assertEquals("本轮走不到这里", g.details(7))
        val offered = g.details(1)
        assertTrue(offered.contains("差 6 元"))
        g.roll(EstateMove(1))
        assertTrue(offered.endsWith(g.details(1)))
        g.invest()
        assertEquals(14, g.current.cash)
        assertEquals(OFFER, g.phase)
    }

    @Test fun identicalShopChainRentIsCappedByCashAndNeverCreatedFromNothing() {
        for (pass in listOf(false, true)) {
            val g = EstateGame(1, 2)
            g.earn()
            g.current.pass = pass
            g.current.cash = 7
            for (index in listOf(1, 7)) {
                g.lots[index].owner = 1
                g.lots[index].level = 2
            }
            assertEquals(21, g.rent(1))
            g.roll(EstateMove(1))
            assertEquals(REVIEW, g.phase)
            assertFalse(g.current.pass)
            assertEquals(if (pass) 7 else 0, g.current.cash)
            assertEquals(107, g.players.sumOf { it.cash })
            repeat(15) { g.advance() }
            assertEquals(107, g.players.sumOf { it.cash })
        }
    }

    @Test fun aBlockedSpecialtyCanBePurchasedButNormalRentStillPrecedesTheBuyout() {
        var g = EstateGame(10, 9)
        g.earn()
        val stop = g.tiles.indexOfLast { it == EstateTile.TOYS }
        for (i in g.tiles.indices.filter { g.tiles[it] == EstateTile.TOYS }) {
            g.lots[i].owner = 1
            g.lots[i].level = 2
        }
        g.current.coupon = true
        val price = g.storeValue(stop) + 10
        val rent = g.rent(stop)
        g.current.cash = price + rent
        g.placeBefore(stop)
        val move = EstateMove(g.hand.first())
        assertTrue(g.preview(move).buyout)
        assertTrue(g.preview(move).affordable)
        g.roll(move)
        assertEquals(price, g.current.cash)
        g = g.resume()
        g.invest()
        assertTrue(g.current.coupon)
        assertEquals(0, g.current.cash)
        assertEquals(100 + price + rent, g.players[1].cash)
        assertEquals(0, g.lots[stop].owner)
        assertEquals(2, g.lots[stop].level)
        assertEquals(EstateTile.TOYS.rent * 2, g.rent(stop))
    }

    @Test fun discountsApplyOnlyOnSuccessfulInvestmentAndStackWithTheSkyPromotion() {
        val g = EstateGame(13, 99)
        g.earn()
        val index = g.tiles.indexOfLast { it == g.hot }
        g.current.coupon = true
        g.current.cash = 0
        g.placeBefore(index)
        val step = EstateMove(g.hand.first())
        assertEquals(0, g.preview(step).price)
        g.roll(step)
        assertTrue(g.current.coupon)
        g.invest()
        assertFalse(g.current.coupon)
        assertEquals(0, g.current.cash)
        assertEquals(1, g.lots[index].level)

        val broke = EstateGame(1, 5)
        broke.earn()
        broke.current.cash = 0
        broke.current.coupon = true
        broke.roll(EstateMove(1))
        broke.invest()
        assertEquals(OFFER, broke.phase)
        assertEquals(0, broke.lots[1].level)
        broke.finishTurn(OFFER)
        assertTrue(broke.players[0].coupon)
    }

    @Test fun previewsUseThePostStationCashAndCappedShopsDoNotConsumeDiscounts() {
        val g = EstateGame(12, 12)
        g.earn()
        val bank = g.tiles.indexOf(EstateTile.FUND)
        val move = g.plans().maxBy { it.steps }
        // Start from a route where reaching the bank crosses the station.
        val approach = (bank + ESTATE_STOPS - move.steps) % ESTATE_STOPS
        g.current.position = approach
        val q = g.preview(move)
        assertEquals(25, q.passIncome)
        val balance = g.current.cash + q.passIncome
        val interest = (balance / 10).coerceIn(5, 25)
        assertEquals("储蓄 +$interest 元", q.message)
        g.roll(move)
        assertEquals(balance + interest, g.current.cash)

        val capped = EstateGame(1, 3)
        capped.earn()
        capped.current.coupon = true
        capped.lots[1].apply { owner = 0; level = 3 }
        capped.roll(EstateMove(1))
        assertEquals(REVIEW, capped.phase)
        assertEquals(125, capped.current.cash)
        assertTrue(capped.current.coupon)
        assertEquals(3, capped.lots[1].level)
    }

    @Test fun familyPlayersHaveIndividualBudgetsAndPayOnlyTheActualRent() {
        val g = EstateGame(17, 41)
        g.begin()
        g.earn()
        val plan = g.plans().first { g.preview(it).tile.shop }
        val price = g.preview(plan).tile.price
        g.roll(plan)
        g.invest()
        g.finishTurn(REVIEW)
        assertEquals(1, g.active)
        assertEquals(WAIT, g.phase)
        assertEquals(100, g.current.cash)
        val pending = g.resume()
        assertTrue(pending.hand.isNotEmpty())
        val handover = pending.bytes()
        pending.select(plan.first)
        pending.depart()
        pending.invest()
        pending.finishTurn(WAIT)
        assertArrayEquals(handover, pending.bytes())
        g.depart()
        assertEquals(WAIT, g.phase)
        g.earn()
        val fee = g.preview(plan).tile.rent
        g.roll(plan)
        assertEquals(REVIEW, g.phase)
        assertEquals(110 - price + fee, g.players[0].cash)
        assertEquals(110 - fee, g.players[1].cash)
        g.finishTurn(REVIEW)
        assertEquals(0, g.active)
        assertEquals(2, g.round)
        assertTrue(g.hand.isEmpty())
    }

    @Test fun familyHandsRotateWithoutAnExtraMoveAndTiesAreShared() {
        assertFalse(EstateGame(1, 91).sharedPractice)
        var g = EstateGame(17, 91)
        g.configure(4, 6, EstateRegion.ALPINE)
        g = g.resume()
        assertTrue(g.sharedPractice)
        assertEquals(4, g.players.size)
        assertNull(g.reward)
        g.begin()
        repeat(6) { round ->
            var expected = emptyList<Int>()
            repeat(4) { seat ->
                assertEquals(round + 1, g.round)
                assertEquals(seat, g.active)
                assertEquals(WAIT, g.phase)
                assertFalse(g.running)
                g.earn()
                if (seat == 0) expected = g.hand
                assertEquals(expected, g.hand)
                g.roll(EstateMove(g.hand.first()))
                g = g.resume()
                val phase = g.phase
                g.finishTurn(phase)
                g.finishTurn(phase)
            }
        }
        assertEquals(FINISH, g.phase)
        assertNull(g.reward)
        assertEquals(OrbitResult.WON, g.result)
        assertEquals(listOf(0, 1, 2, 3), g.leaders())
        assertEquals(g.leaders(), g.resume().crowned)
        assertTrue(g.summary.contains("并列"))
        assertEquals(6, g.round)
        assertEquals(g.status, g.resume().status)
        assertFalse(g.status.contains("4 号"))
    }

    @Test fun everyFreshBoardNeedsAnAnswerAndNeverStartsWithLastGamesProgress() {
        for (stage in 1..EstateTrips.all.size) {
            val g = EstateGame(stage, 14).resume()
            if (g.family) g.begin()
            assertEquals(WAIT, g.phase)
            val start = g.bytes()
            g.finishTurn(WAIT)
            g.select(1)
            g.depart()
            repeat(60) { g.advance() }
            g.invest()
            g.finishTurn(OFFER)
            assertArrayEquals(start, g.bytes())
            assertEquals(OrbitResult.PLAYING, g.result)
            assertTrue(g.hand.isEmpty())
            assertTrue(g.players.all { it.cash == 100 && it.position == 0 && it.laps == 0 })
            assertTrue(g.lots.all { it.owner == -1 && it.level == 0 })
            assertNotNull(g.reward)
        }
    }

    @Test fun dualGoalsKeepRealTotalsWithoutShowingMoreThanTheRequiredDenominator() {
        val ranking = EstateGame(8, 1)
        ranking.tiles.indices.filter { ranking.tiles[it].shop }.take(4).forEach {
            ranking.lots[it].apply { owner = 0; level = 1 }
        }
        assertEquals(4, ranking.progress)
        assertFalse(ranking.progressText.contains("4/3"))
        assertFalse(ranking.canClaim)

        val race = EstateGame(4, 1)
        race.current.laps = 4
        assertFalse(race.progressText.contains("4/3"))
        assertFalse(race.canClaim)
        race.tiles.indices.filter { race.tiles[it].shop }.take(3).forEach {
            race.lots[it].apply { owner = 0; level = 1 }
        }
        assertFalse(race.progressText.contains("3/2"))
        assertTrue(race.canClaim)
    }

    @Test fun skippingTheLastComputerInARankingMatchSettlesExactlyOnce() {
        val g = EstateGame(8, 5)
        repeat(g.turns) { round ->
            assertEquals(round + 1, g.round)
            g.earn()
            g.roll(EstateMove(g.hand.first()))
            g.finishTurn(g.phase) // Pass even when a shop can be purchased.
            assertTrue(g.running)
            if (round + 1 == g.turns) {
                val animated = g.resume()
                while (animated.running) animated.advance()
                g.skipComputer(g.active, g.round)
                assertArrayEquals(animated.bytes(), g.bytes())
            } else g.skipComputer(g.active, g.round)
        }
        assertEquals(FINISH, g.phase)
        assertEquals(OrbitResult.LOST, g.result)
        assertTrue(g.crowned.isEmpty())
        assertEquals(g.turns, g.round)
        assertFalse(g.status.contains(g.name(g.active)))
        assertTrue(g.status.contains(g.wealth(0).toString()))
        val done = g.resume().bytes()
        g.advance()
        g.finishTurn(FINISH)
        g.earn()
        g.skipComputer(g.active, g.round)
        assertArrayEquals(done, g.bytes())
    }

    /** Uses only the visible hand, prices and goals. No RNG peeking or direct state changes. */
    private fun EstateGame.choose(): EstateMove = plans().maxBy { plan ->
        val q = preview(plan)
        val vacant = q.affordable && q.level == 0
        val matching = types(0).count { it == q.tile }
        val bonus = when (trip.goal) {
            SHOPS -> if (vacant) 120 else 0
            STARS -> if (q.affordable) 110 else 0
            LAPS -> (if (vacant && shops(0) < 2) 100 else 0) + plan.steps * 15
            VARIETY -> if (q.affordable && matching == 0) 170 else 0
            CHAIN -> if (vacant || q.buyout && q.affordable) 80 + 80 * matching else 0
            LEVEL -> if (q.affordable) 50 + q.level * 150 else 0
            LEAD -> if (vacant && shops(0) < trip.target) 50 else 0
            FAMILY -> 0
        }
        val value = when {
            q.affordable -> 10 + q.tile.price - q.price
            q.tile == EstateTile.MARKET -> 10 + types(0).distinct().size * 5
            q.tile == EstateTile.FUND -> ((current.cash + q.passIncome) / 10).coerceIn(5, 25)
            q.tile == EstateTile.PARADE -> 10 + round % 3 * 5
            q.tile == EstateTile.START -> 10
            q.owner == 0 && q.level == 3 -> 15
            q.owner > 0 && !current.pass -> -q.rent
            else -> 0
        }
        bonus + value + plan.steps * 3 + q.passIncome
    }

    @Test fun twoShopsSettleOnTurnTwoButRankingsStillUseTheWholeMatch() {
        var g = EstateGame(1, 9)
        g.earn()
        g.roll(EstateMove(1))
        // Departing a second time is never permission to buy.
        g.depart()
        assertEquals(110, g.current.cash)
        assertEquals(OFFER, g.phase)
        g.invest()
        g.finishTurn(REVIEW)
        while (g.running) g.advance()
        assertEquals(2, g.round)
        g.earn()
        g.roll(g.plans().first { g.preview(it).let { q -> q.owner == -1 && q.affordable } })
        g.invest()
        assertTrue(g.canClaim)
        g = g.resume()
        g.finishTurn(OFFER)
        assertEquals(REVIEW, g.phase)
        g.finishTurn(REVIEW)
        assertEquals(OrbitResult.WON, g.result)
        assertEquals(2, g.round)
        assertEquals(listOf(0), g.crowned)
        assertNull(g.reward)

        val race = EstateGame(8, 1)
        race.tiles.indices.filter { race.tiles[it].shop }.take(race.trip.target).forEach {
            race.lots[it].apply { owner = 0; level = 1 }
        }
        assertTrue(race.fulfilled)
        assertFalse(race.canClaim)
        race.finishTurn(WAIT)
        assertEquals(OrbitResult.PLAYING, race.result)
        assertNotNull(race.reward)

        // An older save could be on a later turn with an already locked win.
        val old = EstateGame(1, 0)
        for (i in listOf(1, 2)) old.lots[i].apply { owner = 0; level = 1 }
        val resumed = old.resume()
        assertTrue(resumed.canClaim)
        assertTrue(resumed.tiles.indices.all { resumed.details(it).contains("可以结算") })
        assertNull(resumed.reward)
        resumed.finishTurn(WAIT)
        assertEquals(OrbitResult.WON, resumed.result)
    }

    @Test fun finishingALapNeverAdvertisesAnUnavailablePurchaseButStillPaysLandingEvents() {
        for (stage in listOf(4, 11)) for ((seller, stars) in listOf(-1 to 0, 0 to 1, 0 to 3, 1 to 1)) {
            var g = EstateGame(stage, 0)
            g.earn()
            val step = g.plans().maxBy { it.steps }
            val stop = 1
            g.current.position = ESTATE_STOPS + stop - step.steps
            g.current.laps = g.trip.target - 1
            g.lots[stop].apply { owner = seller; level = stars }
            g.tiles.indices.filter { it != stop && g.tiles[it].shop }.take(2).forEach {
                g.lots[it].apply { this.owner = 0; this.level = 1 }
            }
            val bonus = g.passing(0)
            val preview = g.preview(step)
            val offerSkipped = seller != 1 && stars < 3
            assertEquals(offerSkipped, preview.settles)
            assertFalse(preview.hasOffer)
            assertTrue(g.details(stop).endsWith(preview.preview))
            val change = when {
                seller == 1 -> -g.rent(stop)
                stars == 3 -> 15
                else -> 0
            }
            val expected = g.current.cash + bonus + change
            g.roll(step)
            assertTrue(g.canClaim)
            assertEquals(if (offerSkipped) OFFER else REVIEW, g.phase)
            g.inspect(stop)
            g = g.resume()
            val detail = g.details(stop)
            assertTrue(detail.contains("过站 +$bonus"))
            assertFalse(detail.contains("升级") || detail.contains("买店"))
            assertTrue(g.details(0).contains("可以结算"))
            assertTrue(g.cancel())
            g.invest()
            assertEquals(expected, g.current.cash)
            g.finishTurn(g.phase)
            assertEquals(OrbitResult.WON, g.result)
        }
    }

    @Test fun crossingTheFinishWithOneShopCanStillOfferTheRequiredSecondOne() {
        val g = EstateGame(4, 0)
        g.earn()
        val step = g.plans().maxBy { it.steps }
        g.current.position = ESTATE_STOPS + 1 - step.steps
        g.current.laps = g.trip.target - 1
        g.lots[2].apply { owner = 0; level = 1 }
        assertTrue(g.preview(step).affordable)
        g.roll(step)
        assertFalse(g.canClaim)
        assertTrue(g.details(1).contains("买店"))
        g.invest()
        assertTrue(g.canClaim)
        assertEquals("本次 · ${g.receipt}", g.details(1))
    }

    @Test fun currentStopDetailsDescribeTheActualReceiptAndNotTheNextVisit() {
        for (kind in listOf(EstateTile.COUPON, EstateTile.PASS, EstateTile.FUND)) {
            val g = EstateGame(1, 3)
            g.earn()
            val i = g.tiles.indexOf(kind)
            g.placeBefore(i)
            g.roll(EstateMove(g.hand.first()))
            assertEquals(REVIEW, g.phase)
            g.inspect(i)
            val restored = g.resume()
            assertEquals("本次 · ${g.receipt}", restored.details(i))
            assertFalse(restored.details(i).contains("已有券"))
            assertNotEquals(restored.quote(i).message, restored.receipt)
        }
    }

    @Test fun buyoutPreviewSubtractsTheRentBeforeShowingTheShortfall() {
        val g = EstateGame(3, 6)
        for (step in listOf(2, 4, 5)) {
            g.earn()
            g.roll(EstateMove(step))
            g.invest()
            g.finishTurn(REVIEW)
            while (g.running) g.advance()
        }
        g.earn()
        assertEquals(45, g.current.cash)
        val q = g.preview(EstateMove(1))
        assertTrue(q.buyout)
        assertFalse(q.affordable)
        assertEquals(14, q.rent)
        assertTrue(q.message.contains("付租金 14 元"))
        assertTrue(q.message.contains("差 19 元"))
        assertFalse(q.message.contains("可收购"))
        g.roll(EstateMove(1))
        assertEquals(31, g.current.cash)
        assertTrue(g.receipt.contains("已付租金 14 元"))
        assertFalse(g.details(q.index).contains("付租金"))
        assertTrue(g.details(q.index).contains("差 19 元"))
        g.invest()
        assertEquals(31, g.current.cash)
        assertEquals(1, g.lots[q.index].owner)
    }

    @Test fun everyRaceHasAPlayableRouteIncludingBothFormerlyImpossibleDeals() {
        for (stage in listOf(4, 11)) {
            val seeds = (0L..63L).toList() + listOf(208L, 2951355L, Long.MIN_VALUE, Long.MAX_VALUE)
            for (seed in seeds) {
                var g = EstateGame(stage, seed).resume()
                var answers = 0
                while (g.result == OrbitResult.PLAYING) {
                    assertTrue(++answers <= g.trip.turns)
                    g.earn()
                    if (seed == 208L || seed == 2951355L) g = g.resume()
                    val plans = g.plans()
                    val longest = plans.maxBy { it.steps }
                    val shop = plans.filter { g.preview(it).let { q -> q.affordable && q.level == 0 } }
                        .maxByOrNull { it.steps }
                    val chooseShop = shop != null && g.shops(0) < 2 && shop.steps >= longest.steps - 1
                    g.roll(if (chooseShop) requireNotNull(shop) else longest)
                    if (g.phase == OFFER) g.invest()
                    g.finishTurn(g.phase)
                    while (g.running) g.skipComputer(g.active, g.round)
                }
                assertEquals("stage $stage seed $seed", OrbitResult.WON, g.result)
                assertEquals(0, g.distanceLeft)
                assertTrue(g.shops(0) >= 2)
            }
            println("Estate race $stage: ${seeds.size} legal finishes with both shops")
        }
    }

    @Test fun playEverySoloTripUsingOnlyPublicTurnActions() {
        for (stage in EstateTrips.all.indices.map { it + 1 }.filter { it != 17 }) {
            var wins = 0
            var answers = 0
            for (seed in 0L..15L) {
                var g = EstateGame(stage, seed)
                var questions = 0
                while (g.phase != FINISH) {
                    assertEquals(WAIT, g.phase)
                    assertEquals(0, g.active)
                    g.earn()
                    questions++
                    g.roll(g.choose())
                    if (g.phase == OFFER) g.invest()
                    g.finishTurn(g.phase)
                    if (seed == 0L) g = g.resume()
                    var ticks = 0
                    while (g.running) {
                        if (seed == 0L && ticks % 13 == 0) g = g.resume()
                        g.advance()
                        assertTrue(++ticks < 300)
                    }
                    assertTrue(g.players.all { it.cash >= 0 })
                    assertTrue(questions <= g.turns)
                }
                if (g.trip.goal == LEAD || g.result == OrbitResult.LOST) assertEquals(g.turns, questions)
                else assertEquals(g.round, questions)
                answers += questions
                if (g.result == OrbitResult.WON) wins++
            }
            println("Estate $stage: $wins/16 clears, ${answers / 16.0} answers per match")
            assertTrue("Stage $stage was never cleared", wins > 0)
            if (stage <= 4) assertEquals(16, wins)
        }
    }
}
