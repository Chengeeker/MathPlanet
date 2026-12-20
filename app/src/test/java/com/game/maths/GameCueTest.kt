package com.game.maths

import org.junit.Assert.*
import org.junit.Test

/** Exercise the game-side audio contract without SoundPool or device-specific resource IDs. */
class GameCueTest {
    private fun OrbitSession.solve() {
        val now = answered * 1000L
        assertTrue(open(GameSettings(), now))
        val prompt = checkNotNull(pending)
        assertEquals(AttemptOutcome.CORRECT, answer(prompt, prompt.problem.answer.toDouble(), now + 200))
    }

    // Save *before* the frame's consumer runs. Taking its event must neither
    // change checkpoint bytes nor cause a phantom action after resuming.
    private fun resume(kind: OrbitKind, session: OrbitSession, expected: GameCue): OrbitGame {
        val book = OrbitBook(kind)
        val data = book.capture(session, 5000L).encode()
        val cues = checkNotNull(session.game.cues)
        assertEquals(kind, expected.kind)
        assertEquals(expected, cues.take())
        assertNull(cues.take())
        assertArrayEquals(data, book.capture(session, 5000L).encode())
        val saved = OrbitBook.decode(kind, data).resume(session.game.stage)
        assertEquals(session.answered, saved.answered)
        assertNull(checkNotNull(saved.game.cues).take())
        return saved.game
    }

    @Test fun eachWorldHasExactlyOneRewardAndTheAnswerDoesNotAlsoEnqueueIt() {
        val rewards = mapOf(
            OrbitKind.CHESS to GameCue.COIN, OrbitKind.PET to GameCue.CHIRP,
            OrbitKind.TRIBE to GameCue.HARVEST, OrbitKind.SIEGE to GameCue.DROP,
            OrbitKind.ESTATE to GameCue.DEAL, OrbitKind.BEACON to GameCue.CRYSTAL
        )
        assertEquals(OrbitKind.entries.toSet(), rewards.keys)
        for ((kind, reward) in rewards) {
            assertEquals(listOf(reward), GameCue.entries.filter { it.kind == kind && it.role == CueRole.REWARD })
            assertSame(reward, GameCue.reward(kind))
            val run = OrbitSession(kind.world.start(1, 17L, ""), BattleRandom(12))
            val cues = checkNotNull(run.game.cues)
            assertTrue(run.open(GameSettings(), 0))
            val q = checkNotNull(run.pending)
            val value = q.problem.answer.toDouble()
            assertEquals(AttemptOutcome.RETRY, run.answer(q, value + 1, 100))
            assertNull(cues.take())
            assertEquals(AttemptOutcome.CORRECT_AFTER_RETRY, run.answer(q, value, 200))
            assertEquals(AttemptOutcome.IGNORED, run.answer(q, value, 300))
            assertEquals(1, run.answered)
            // AudioDirector handles the answer immediately, outside the simulation queue.
            assertNull(cues.take())
        }
    }

    @Test fun sixElementsHaveTheirOwnImpactAndOnlyPercussionVariesInPitch() {
        val hits = PetType.entries.map { GameCue.petHit(it) }
        assertEquals(6, hits.toSet().size)
        assertTrue(hits.all { it.kind == OrbitKind.PET && it.role == CueRole.RHYTHM })
        val gate = GameCueGate()
        for (cue in GameCue.entries) {
            val rates = List(10) { gate.rate(cue) }
            assertTrue(rates.all { it in .95f..1.05f })
            assertEquals(1f, rates.first(), .0001f)
            if (cue.role == CueRole.RHYTHM) assertTrue(rates.zipWithNext().none { it.first == it.second })
            else assertTrue(rates.all { it == 1f })
        }
    }

    @Test fun mutedBackgroundAndNarratedEventsNeverReserveATimeSlot() {
        for (cue in GameCue.entries) {
            val gate = GameCueGate()
            assertFalse(gate.accept(cue, 5, enabled = false, foreground = true, speaking = false))
            assertFalse(gate.accept(cue, 6, enabled = true, foreground = false, speaking = false))
            assertFalse(gate.accept(cue, 7, enabled = true, foreground = true, speaking = true))
            assertTrue(gate.accept(cue, 8, enabled = true, foreground = true, speaking = false))
        }
    }

    @Test fun automaticSoundsRespectQuietWindowsButManualActionsAndRewardsHavePriority() {
        fun GameCueGate.play(cue: GameCue, ms: Long) =
            accept(cue, ms, enabled = true, foreground = true, speaking = false)
        for ((first, gap) in listOf(GameCue.STEP to 120L, GameCue.BOLT to 170L,
            GameCue.TOWER to 190L, GameCue.LAMP to 310L, GameCue.CRYSTAL to 310L)) {
            val gate = GameCueGate()
            val beat = if (first == GameCue.STEP) first else GameCue.BOLT
            assertTrue(gate.play(first, 0))
            assertFalse(gate.play(beat, gap - 1))
            assertTrue(gate.play(beat, gap))
        }
        val gate = GameCueGate()
        assertTrue(gate.play(GameCue.BOLT, 0))
        assertTrue(gate.play(GameCue.TOWER, 1))
        assertFalse(gate.play(GameCue.UPGRADE, 68))
        assertTrue(gate.play(GameCue.UPGRADE, 69))
        assertTrue(gate.play(GameCue.CRYSTAL, 70))
        assertFalse(gate.play(GameCue.BOLT, 379))
        assertTrue(gate.play(GameCue.BOLT, 380))
    }

    @Test fun aFastSwingDoesNotMaskContactAndAStepDoesNotMaskTheLanding() {
        fun GameCueGate.hear(cue: GameCue, time: Long) =
            accept(cue, time, enabled = true, foreground = true, speaking = false)
        val gate = GameCueGate()
        assertTrue(gate.hear(GameCue.SWING, 0))
        assertFalse(gate.hear(GameCue.SWING, 40))
        assertTrue(gate.hear(GameCue.CLASH, 125))
        assertTrue(gate.hear(GameCue.KNOCKOUT, 225))
        assertTrue(gate.hear(GameCue.SWING, 435))
        val market = GameCueGate()
        assertTrue(market.hear(GameCue.DEPART, 0))
        assertTrue(market.hear(GameCue.STEP, 150))
        assertTrue(market.hear(GameCue.LAND, 300))
    }

    @Test fun fastChessKeepsTheSwingAndImpactEvenWhenTheAudioConsumerIsLate() {
        for (delay in listOf(100L, 150L, 200L)) {
            val game = ChessGame(1, 8)
            game.earn()
            game.select(0)
            game.tap(3)
            game.cues.take()
            game.deploy()
            game.toggleSpeed()
            val clock = OrbitFrameClock(OrbitKind.CHESS)
            val gate = GameCueGate()
            var now = 0L
            fun frame(ms: Long, expected: GameCue) {
                now += ms
                // Delay draining the cue while several simulation ticks pass.
                repeat((ms / 50L).toInt()) {
                    assertEquals(1, clock.advance(OrbitFrameClock.STEP_NS))
                    game.advance()
                }
                assertEquals(expected, game.cues.take())
                assertTrue(gate.accept(expected, now, true, true, false))
            }
            frame(delay, GameCue.SWING)
            frame(250L - delay, GameCue.CLASH)
            assertEquals(ChessFight.IMPACT, game.ticks)
            assertFalse(gate.accept(GameCue.CLASH, 280, true, true, false))
        }
    }

    @Test fun catchUpNeverReplacesAnImpactWithALaterLaunchOrABreachWithALesserKill() {
        for ((winner, other) in listOf(
            GameCue.STEEL to GameCue.CANNON, GameCue.STEEL to GameCue.BOW,
            GameCue.CLASH to GameCue.SWING, GameCue.SPLASH to GameCue.VOLLEY,
            GameCue.LAND to GameCue.STEP, GameCue.WALL to GameCue.ROUT,
            GameCue.LAMP to GameCue.CLEAR, GameCue.KNOCKOUT to GameCue.CLASH,
            GameCue.EVOLVE to GameCue.FRIEND
        )) {
            val q = GameCues()
            q.emit(winner)
            q.emit(other)
            assertEquals(winner, q.take())
            q.emit(other)
            q.emit(winner)
            assertEquals(winner, q.take())
            assertNull(q.take())
        }
    }

    @Test fun originalLaunchWindowsStillPreventRepeatsButAllowTheirRealContact() {
        for ((launch, contact, gap) in listOf(
            Triple(GameCue.BOW, GameCue.STEEL, 100L),
            Triple(GameCue.CANNON, GameCue.STEEL, 50L),
            Triple(GameCue.VOLLEY, GameCue.SPLASH, 150L),
            Triple(GameCue.WAVE, GameCue.BOLT, 50L),
            Triple(GameCue.WAVE, GameCue.CLEAR, 50L),
            Triple(GameCue.PET_MAGIC, GameCue.PET_FIRE, 250L),
            Triple(GameCue.STEP, GameCue.LAND, 70L)
        )) {
            val gate = GameCueGate()
            assertTrue(gate.accept(launch, 0, true, true, false))
            assertFalse(gate.accept(launch, 30, true, true, false))
            assertTrue(gate.accept(contact, gap, true, true, false))
            assertFalse(gate.accept(contact, gap + 10, true, true, false))
        }
        val siege = GameCueGate()
        assertTrue(siege.accept(GameCue.ROUT, 0, true, true, false))
        assertTrue(siege.accept(GameCue.WALL, 50, true, true, false))
        assertFalse(siege.accept(GameCue.WALL, 150, true, true, false))
        assertFalse(siege.accept(GameCue.STEEL, 160, true, true, false))
        for (cue in listOf(GameCue.ROUT, GameCue.LAMP, GameCue.CLEAR, GameCue.KNOCKOUT)) {
            val gate = GameCueGate()
            assertTrue(gate.accept(cue, 0, true, true, false))
            assertFalse(gate.accept(cue, 154, true, true, false))
            assertTrue(gate.accept(cue, 155, true, true, false))
        }
    }

    @Test fun theShopImmediatelyAfterTheStationStillHasALanding() {
        val g = EstateGame(1, 14)
        g.earn()
        g.current.position = ESTATE_STOPS - 1
        g.select(2)
        g.depart()
        val gate = GameCueGate()
        assertEquals(GameCue.DEPART, g.cues.take())
        assertTrue(gate.accept(GameCue.DEPART, 0, true, true, false))
        repeat(g.travelTicks) { g.advance() }
        assertEquals(GameCue.TILL, g.cues.take())
        assertTrue(gate.accept(GameCue.TILL, 200, true, true, false))
        repeat(g.travelTicks) { g.advance() }
        assertEquals(EstatePhase.OFFER, g.phase)
        assertEquals(GameCue.LAND, g.cues.take())
        assertTrue(gate.accept(GameCue.LAND, 400, true, true, false))
        assertFalse(gate.accept(GameCue.LAND, 450, true, true, false))

        // The computer travels in three ticks. A four-tick catch-up frame
        // can include a station at tick 1 and the actual arrival at tick 4.
        for (arrival in listOf(GameCue.LAND, GameCue.STORE, GameCue.RENT)) {
            val q = GameCues()
            q.emit(GameCue.STEP)
            q.emit(GameCue.TILL)
            q.emit(arrival)
            assertEquals(arrival, q.take())
            assertNull(q.take())
        }
    }

    @Test fun silenceReachesTheOldLongClipWhenTheShortMiddleClipAlreadyEnded() {
        val live = mutableSetOf<Int>()
        val muted = mutableListOf<Int>()
        val streams = GameCueStreams({ live.remove(it) }, { muted.add(it) })
        val gate = GameCueGate()
        fun start(cue: GameCue, ms: Long, id: Int) {
            assertTrue(gate.accept(cue, ms, true, true, false) {
                live.add(id)
                streams.started(cue, id)
            })
        }
        start(GameCue.DEAL, 0, 11) // 273 ms
        start(GameCue.CARD, 80, 12) // 103 ms
        live.remove(12)
        start(GameCue.DEPART, 205, 13)
        assertEquals(setOf(11, 13), live)
        streams.silence()
        gate.silence()
        assertTrue(live.isEmpty())
        start(GameCue.TILL, 210, 14)
        start(GameCue.LAND, 360, 15)
        assertEquals(listOf(14), muted)
        start(GameCue.LAND, 530, 16)
        assertEquals(setOf(14, 16), live)
        assertEquals(listOf(14), muted)
        streams.silence()
        assertTrue(live.isEmpty())
    }

    @Test fun aReusedStreamIdIsNeverMistakenForAnOldPrecursor() {
        val stopped = mutableListOf<Int>()
        val softened = mutableListOf<Int>()
        val streams = GameCueStreams({ stopped.add(it) }, { softened.add(it) })
        assertTrue(streams.started(GameCue.BOW, 15))
        assertFalse(streams.started(GameCue.CANNON, 0))
        assertTrue(streams.started(GameCue.STEEL, 15))
        assertTrue(stopped.isEmpty())
        assertTrue(softened.isEmpty())
        streams.silence()
        streams.silence()
        assertEquals(listOf(15), stopped)
    }

    @Test fun neitherAnUnavailableSampleNorAnOldPausedWindowCanSwallowTheNextHit() {
        val gate = GameCueGate()
        var starts = 0
        fun play(ms: Long, enabled: Boolean = true, foreground: Boolean = true, speaking: Boolean = false) =
            gate.accept(GameCue.BOLT, ms, enabled, foreground, speaking) { ++starts > 1 }
        assertFalse(play(0, enabled = false))
        assertFalse(play(1, foreground = false))
        assertFalse(play(2, speaking = true))
        assertEquals(0, starts)
        assertFalse(play(3)) // Sample could not start.
        assertTrue(play(4))
        assertFalse(play(5))
        gate.silence()
        assertTrue(play(6))
        assertEquals(3, starts)
    }

    @Test fun catchUpFramePlaysOnlyTheHighestPriorityEventOnce() {
        val q = GameCues()
        q.emit(GameCue.BOLT)
        q.emit(GameCue.LAMP)
        q.emit(GameCue.TOWER)
        q.emit(GameCue.ICE)
        assertEquals(GameCue.LAMP, q.take())
        assertNull(q.take())
        q.emit(GameCue.CLASH)
        q.emit(GameCue.PLACE)
        q.emit(GameCue.PROMOTE)
        q.emit(GameCue.COIN)
        q.emit(GameCue.CLASH)
        assertEquals(GameCue.COIN, q.take())
        assertNull(q.take())
    }

    @Test fun chessRequiresPaymentAndOnlyTheThirdMatchingPurchasePromotes() {
        val g = ChessGame(1, 8)
        val run = OrbitSession(g, BattleRandom(42))
        g.refresh()
        g.select(0)
        g.tap(0)
        assertEquals(0, g.deployed)
        assertNull(g.cues.take())
        run.solve()
        g.tap(0)
        assertEquals(GameCue.PLACE, g.cues.take())
        run.solve()
        g.select(0)
        g.tap(1)
        assertEquals(GameCue.PLACE, g.cues.take())
        g.select(0)
        g.tap(2) // The merged piece must replace one of the matching bears.
        assertNull(g.cues.take())
        g.tap(0)
        val saved = resume(OrbitKind.CHESS, run, GameCue.PROMOTE) as ChessGame
        assertEquals(2, saved.party[0]?.stars)
        assertEquals(1, saved.deployed)
    }

    @Test fun petResumeKeepsTheQueuedMoveButOnlyPlaysItsFutureImpact() {
        for ((move, cue) in listOf(PetAction.POKE to GameCue.SWIPE, PetAction.PARRY to GameCue.PARRY,
            PetAction.GIFT to GameCue.PET_MAGIC)) {
            val g = PetGame(1, 8, "")
            val run = OrbitSession(g, BattleRandom(43))
            g.enter(PetStop.SWORD)
            g.move(move)
            assertNull(g.cues.take())
            repeat(2) { run.solve() }
            g.move(move)
            val saved = resume(OrbitKind.PET, run, cue) as PetGame
            saved.move(move) // A second command cannot interrupt the paid move.
            repeat(4) { saved.advance() }
            assertNull(saved.cues.take())
            saved.advance()
            assertEquals(GameCue.petHit(saved.active.type), saved.cues.take())
            assertNull(saved.cues.take())
        }
    }

    @Test fun tribeOnlyAnnouncesBuiltSitesAndCommittedSquads() {
        val g = TribeGame(1, 8, "")
        val run = OrbitSession(g, BattleRandom(44))
        g.pick(0)
        g.preview(TribeBuilding.TOWER)
        g.construct(TribeBuilding.TOWER)
        assertNull(g.cues.take())
        run.solve()
        g.construct(TribeBuilding.TOWER)
        val saved = resume(OrbitKind.TRIBE, run, GameCue.BUILD) as TribeGame
        saved.show(TribePage.PLAN)
        saved.launch()
        assertNull(saved.cues.take())
        saved.add(0, checkNotNull(saved.enemy(0)).counter)
        assertEquals(GameCue.MARCH, saved.cues.take())
        saved.launch()
        assertEquals(GameCue.SAIL, saved.cues.take())
        repeat(TribeGame.SHOT_FRAMES + TRIBE_RELEASE - 1) { saved.advance() }
        assertNull(saved.cues.take())
        saved.advance()
        assertEquals(GameCue.VOLLEY, saved.cues.take())
        repeat(TRIBE_CONTACT - TRIBE_RELEASE - 1) { saved.advance() }
        assertNull(saved.cues.take())
        saved.advance()
        assertEquals(GameCue.SPLASH, saved.cues.take())
    }

    @Test fun siegeNeedsFundsAValidCellAndALiveSpellTarget() {
        val g = SiegeGame(1, 8)
        val run = OrbitSession(g, BattleRandom(45))
        g.select(g.deck.indexOf(SiegeCard.HOUND))
        g.play(0, 2)
        assertNull(g.cues.take())
        repeat(2) { run.solve() }
        g.play(0, 3)
        assertNull(g.cues.take())
        g.play(0, 2)
        val saved = resume(OrbitKind.SIEGE, run, GameCue.DEPLOY) as SiegeGame
        saved.select(saved.deck.indexOf(SiegeCard.HOUND))
        saved.play(0, 0) // Still cooling.
        saved.select(saved.deck.indexOf(SiegeCard.METEOR))
        saved.play(1, 5)
        assertNull(saved.cues.take())
        val spawn = saved.next
        repeat(spawn.at) { saved.advance() }
        saved.play(spawn.lane, spawn.x / 200)
        assertEquals(GameCue.SPELL, saved.cues.take())
    }

    @Test fun estateCardMovementAndPurchaseAreSeparateEventsAndCashBeatsAStep() {
        val g = EstateGame(1, 8)
        val run = OrbitSession(g, BattleRandom(46))
        run.solve()
        g.select(6) // The first hand is 1, 2, 4.
        assertNull(g.cues.take())
        g.select(1)
        assertEquals(GameCue.CARD, g.cues.take())
        g.depart()
        assertEquals(GameCue.DEPART, g.cues.take())
        g.depart()
        g.invest()
        assertNull(g.cues.take())
        repeat(g.travelTicks) { g.advance() }
        assertEquals(GameCue.LAND, g.cues.take())
        g.invest()
        val saved = resume(OrbitKind.ESTATE, run, GameCue.STORE) as EstateGame
        saved.invest()
        assertNull(saved.cues.take())
        assertEquals(1, saved.shops(0))

        val market = EstateGame(1, 8)
        OrbitSession(market, BattleRandom(47)).solve()
        market.select(1)
        market.select(2)
        assertEquals(GameCue.CARD, market.cues.take())
        market.depart()
        assertEquals(GameCue.DEPART, market.cues.take())
        repeat(2) {
            repeat(market.travelTicks) { market.advance() }
            assertEquals(GameCue.STEP, market.cues.take())
        }
        repeat(market.travelTicks) { market.advance() }
        assertEquals(EstateTile.MARKET, market.tiles[market.current.position])
        assertEquals(GameCue.TILL, market.cues.take())
        assertNull(market.cues.take())
    }

    @Test fun beaconPreviewsAndFailedUpgradesAreSilentAndBeamsDoNotReplay() {
        for ((kind, hit) in listOf(BeaconKind.ARROW to GameCue.BOLT, BeaconKind.ICE to GameCue.ICE)) {
            val g = BeaconGame(1, 8)
            val run = OrbitSession(g, BattleRandom(48))
            g.choose(kind)
            g.tap(0)
            assertEquals(0, g.preview)
            assertNull(g.cues.take())
            run.solve()
            g.tap(0)
            assertEquals(GameCue.TOWER, g.cues.take())
            g.tap(0)
            g.upgrade(0, 1)
            assertNull(g.cues.take())
            run.solve()
            g.upgrade(0, 1)
            assertEquals(GameCue.UPGRADE, g.cues.take())
            g.upgrade(0, 1)
            assertNull(g.cues.take())
            g.launch()
            assertEquals(GameCue.WAVE, g.cues.take())
            g.advance() // The gate at A2 is in range of the paid tower at A1.
            val saved = resume(OrbitKind.BEACON, run, hit) as BeaconGame
            assertTrue(saved.battle.beams.isNotEmpty())
            saved.advance()
            assertNull(saved.cues.take())
        }
    }
}
