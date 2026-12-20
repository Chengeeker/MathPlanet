package com.game.maths

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class PetGameTest {
    private fun petHealthRoom(width: Int): Float {
        val inside = width - 10f
        val scene = inside - petPanelWidth(inside) - 6f
        val text = (scene - 12f - 6f) / 2f - 16f
        return text / (10 * orbitLabelScale(width, 320, 2f))
    }

    @Test fun shortWindowsReserveTwoMapColumnsHealthAndFourReachableActions() {
        for (width in 320..568) {
            val inside = width - 10f
            val panel = petPanelWidth(inside)
            val scene = inside - panel - 6f
            assertTrue("map at $width", (scene - 12f) / 2 >= 70f)
            assertTrue("HP at $width", petHealthRoom(width) >= 4.75f)
            assertTrue("skill at $width", (panel - 18f - 5f) / 2 >= 48f)
        }
        assertEquals(224f, petPanelWidth(385f), .01f)
        assertEquals(338.2f, petPanelWidth(890f), .01f)
        assertEquals(380f, petPanelWidth(1120f), .01f)
    }

    @Test fun recoveryAndCooldownKeepTheSameCommandSpaceEvenAtLargeFontScale() {
        fun room(w: Int) = ((petPanelWidth(w - 10f) - 18f - 5f) / 2 - 4f) /
            (10 * orbitLabelScale(w, 320, 2f))
        for (w in listOf(320, 325, 340)) {
            assertEquals(2, petHintRows(room(w), PetAction.GIFT, 0))
            for (action in listOf(PetAction.POKE, PetAction.PARRY)) {
                assertEquals(1, petHintRows(room(w), action, 0))
                assertEquals(2, petHintRows(room(w), action, 1))
            }
        }
        for (w in listOf(360, 395, 568)) assertEquals(1, petHintRows(room(w), PetAction.GIFT, 1))
    }

    @Test fun healthReadoutKeepsEachFormAndItsExactHealthOnAShortSplitScreen() {
        val narrow = petHealthRoom(360)
        val phone = 139f / (10 * orbitLabelScale(568, 320, 2f))
        for (pet in PetRoster.all) for (stage in 0..2) for (hp in listOf(30, 9, 0)) {
            val name = pet.name(stage)
            val type = pet.type.title
            val lines = petHealthLines("我方", name, type, hp, 30, narrow)
            assertEquals(name, lines.first)
            assertEquals("$type $hp/30", lines.second)
            assertTrue(name.length <= narrow)
            val single = petHealthLines("对手", name, type, hp, 30, phone)
            assertNull(single.second)
            assertTrue(single.first.endsWith("$name·$type  $hp/30"))
        }
        assertEquals("我方  芽角鹿 · 木  27/30", petHealthLines("我方", "芽角鹿", "木", 27, 30, 16f).first)
    }

    private fun PetGame.bytes(): ByteArray = ByteArrayOutputStream().also { save(BattleWriter(it)) }.toByteArray()

    private fun PetGame.resume(): PetGame {
        val saved = bytes()
        val input = BattleReader(ByteArrayInputStream(saved))
        return PetGame.load(stage, input).also { restored ->
            assertEquals(0, input.available())
            assertArrayEquals(saved, restored.bytes())
            assertEquals(trail, restored.trail)
        }
    }

    private fun PetGame.charge(cost: Int): Int {
        var questions = 0
        while (energy < cost) {
            assertNotNull(reward)
            earn()
            check(++questions <= 5)
        }
        return questions
    }

    private fun PetGame.turn(action: PetAction) {
        assertTrue(available(action))
        val before = hp
        val opponent = targetHp
        val stock = energy
        val preview = forecast(action)
        move(action)
        assertTrue(running)
        assertNull(reward)
        repeat(PetGame.FRAMES) { advance() }
        assertFalse(running)
        assertEquals(stock - action.cost - preview.steal + preview.refund, energy)
        assertEquals((before + preview.heal - preview.taken).coerceAtLeast(0), hp)
        assertEquals(opponent - preview.hit + preview.enemyHeal, targetHp)
        assertTrue(energy in 0..PetGame.LIMIT)
    }

    /** No injected stats, free energy or hidden state. Our only decisions are choosing
     * a starter, protecting against a warned crash and alternating attacks. */
    private fun PetGame.climb(path: List<PetStop>, collect: Boolean): Int {
        var answers = 0
        for (stop in path) {
            focus(stop)
            assertNull(lock(stop))
            val leader = if (target.type == PetType.TIDE) 0 else 1
            inspect(leader)
            choose(leader)
            enter(stop)
            assertEquals(PetScene.DUEL, scene)
            while (scene == PetScene.DUEL) {
                assertTrue("stage $stage, $stop, ${targetName}, $hp : $targetHp", turns < 15)
                val action = when {
                    collect && canInvite -> PetAction.INVITE
                    intent == PetIntent.CRASH -> PetAction.PARRY
                    cooling -> PetAction.POKE
                    else -> PetAction.GIFT
                }
                answers += charge(action.cost)
                turn(action)
                assertNotEquals("stage $stage, $stop, $turns", OrbitResult.LOST, result)
            }
            assertEquals(PetScene.REWARD, scene)
            assertTrue(done(stop))
            if (collect && canInvite) {
                answers += charge(PetAction.INVITE.cost)
                invite()
                assertTrue(captured)
            }
            if (collect) assertTrue(journal.knows(target.id))
            leave()
            if (confirming) confirmLeave()
        }
        assertEquals(OrbitResult.WON, result)
        assertEquals(path.size - 2, score)
        assertEquals("已通关", idleLabel)
        assertTrue(status.endsWith("第 $turns 回合"))
        assertNull(reward)
        return answers
    }

    @Test fun allTrailsAreWinnableFromScratchAndAllSpeciesCanJoinOverOneCampaign() {
        assertEquals(24, PetTrail.story.size)
        assertEquals(36, PetRoster.all.size)
        assertEquals(108, PetRoster.all.flatMap { listOf(it.baby, it.grown, it.elder) }.distinct().size)
        assertEquals(PetRoster.all.map { it.id }.toSet(), PetTrail.story.flatMap { it.residents }.toSet())
        var profile = ""
        val sample = mutableListOf<String>()
        var carriedTotal = 0
        var freshTotal = 0
        for (stage in 1..24) {
            val run = PetGame(stage, 9L, profile)
            assertEquals(0, run.energy)
            assertEquals(0, run.stamps)
            assertTrue(run.resident(PetStop.DEN).rare)
            val collectAnswers = run.climb(PetStop.entries, true)
            assertTrue(collectAnswers in 5..45)
            profile = run.profile()
            val fresh = PetGame(stage, 8L, "")
            val freshAnswers = fresh.climb(PetStop.entries, false)
            assertTrue(freshAnswers in 5..40)
            carriedTotal += collectAnswers
            freshTotal += freshAnswers
            sample += "$stage=$collectAnswers/$freshAnswers"
        }
        val journal = PetJournal.read(profile)
        assertEquals(36, journal.count)
        assertEquals(2, journal.form(1))
        // Same forty-eight runs as the previous build. Avoid paying for the
        // parry adjustment with more practice prompts on a tactical route.
        assertTrue(carriedTotal <= 330)
        assertTrue(freshTotal <= 355)
        println("PET 24/24 five-stop wins, campaign collection / fresh starter answers: " + sample.joinToString(" "))
    }

    @Test fun randomRouteResumesExactlyAndOffersDifferentPaths() {
        val maps = (1L..64L).map { seed ->
            val run = PetGame(PetTrail.RANDOM, seed, "").resume()
            assertEquals(5, run.trail.residents.distinct().size)
            run.climb(PetStop.entries, false)
            run.trail
        }
        assertEquals(PetRoute.entries.toSet(), maps.map { it.route }.toSet())
        assertTrue(maps.distinct().size >= 40)
    }

    @Test fun recommendedMovesKeepFirstCompanionAliveAcrossAllFiveStops() {
        var profile = ""
        val counts = mutableListOf<Int>()
        for (stage in 1..24) {
            val game = PetGame(stage, 9L, profile)
            var answers = 0
            with(game) {
                for (stop in PetStop.entries) {
                    focus(stop)
                    enter(stop)
                    while (scene == PetScene.DUEL) {
                        assertTrue(turns < 15)
                        val choice = checkNotNull(suggestion) { "$stage $stop turn $turns" }
                        answers += charge(choice.cost)
                        assertEquals(choice, suggestion)
                        val f = forecast(choice)
                        assertTrue(hp + f.heal > f.taken)
                        turn(choice)
                        assertEquals(OrbitResult.PLAYING, result)
                    }
                    if (canInvite) {
                        answers += charge(PetAction.INVITE.cost)
                        invite()
                    }
                    leave()
                }
                assertEquals(3, score)
                assertEquals(0, active.id)
            }
            counts += answers
            profile = game.profile()
        }
        assertEquals(36, PetJournal.read(profile).count)
        assertTrue(counts.sum() <= 330)
        println("PET 24/24 suggested starter routes including all invitations: " + counts.joinToString(" "))
    }

    @Test fun mindlessParryNoLongerWinsTheFinalRegionButHeavyBlowsAreWorthBlocking() {
        val veteran = PetJournal.read("").apply { repeat(8) { train(0) } }.encode()
        for (profile in listOf("", veteran)) for (stage in 17..24) {
            val game = PetGame(stage, 9L, profile)
            with(game) {
                for (stop in PetStop.entries) {
                    focus(stop)
                    enter(stop)
                    while (scene == PetScene.DUEL && result == OrbitResult.PLAYING) {
                        assertTrue(turns < 20)
                        assertEquals(if (intent == PetIntent.CRASH) 10 else 2, parryBlock)
                        charge(2)
                        turn(PetAction.PARRY)
                    }
                    if (result == OrbitResult.LOST) break
                    leave()
                    if (confirming) confirmLeave()
                }
                assertEquals("stage $stage", OrbitResult.LOST, result)
                if (stage == 24 && profile.isEmpty()) {
                    assertEquals(PetStop.SWORD, selected)
                    assertEquals(8, turns)
                }
            }
        }
    }

    @Test fun aLethalPokeIsNeverHighlightedOverAWinningGiftAtTheCrystalShell() {
        val veteran = PetJournal.read("").apply { repeat(8) { train(0) } }
        with(PetGame(17, 0L, veteran.encode())) {
            val sequence = listOf(PetAction.POKE, PetAction.POKE, PetAction.PARRY, PetAction.POKE)
            for (stop in listOf(PetStop.SWORD, PetStop.GATE, PetStop.PEAK)) {
                focus(stop)
                enter(stop)
                for (move in sequence) {
                    if (scene != PetScene.DUEL) break
                    charge(move.cost)
                    turn(move)
                }
                if (stop != PetStop.PEAK) {
                    assertEquals(PetScene.REWARD, scene)
                    leave()
                    if (confirming) confirmLeave()
                }
            }
            assertEquals(5, hp)
            assertEquals(11, targetHp)
            assertTrue(forecast(PetAction.POKE).taken >= hp)
            assertEquals(PetAction.GIFT, suggestion)
            charge(4)
            turn(PetAction.GIFT)
            assertEquals(PetScene.REWARD, scene)
        }
    }

    @Test fun alreadyPaidVersionOneParryKeepsItsQuotedHitAcrossTwoRestores() {
        val game = PetGame(1, 0L, "")
        game.enter(PetStop.SWORD)
        game.charge(2)
        game.move(PetAction.PARRY)
        val checkpoint = game.bytes().also { it[0] = 1 }
        val old = PetGame.load(1, BattleReader(ByteArrayInputStream(checkpoint))).resume()
        assertEquals(4, old.forecast(PetAction.PARRY).hit)
        assertEquals(0, old.forecast(PetAction.PARRY).taken)
        repeat(PetGame.FRAMES) { old.advance() }
        assertEquals(30, old.hp)
        assertEquals(2, old.parryBlock)
        assertEquals(2, old.bytes().first().toInt())
    }

    @Test fun cannotSkipAGuardianOrSpendOnMisdirectedInput() {
        val g = PetGame(2, 0L, "")
        g.focus(PetStop.GATE)
        g.enter(PetStop.GATE)
        assertEquals(PetScene.TRAIL, g.scene)
        g.focus(PetStop.SWORD)
        g.enter(PetStop.GUARD)
        assertEquals(PetScene.TRAIL, g.scene)
        g.inspect(35)
        g.choose(35)
        assertEquals(0, g.active.id)
        assertEquals(35, g.resume().book)
        assertTrue(g.cancel())
        g.enter(PetStop.SWORD)
        val blank = g.bytes()
        for (a in PetAction.entries) g.move(a)
        assertArrayEquals(blank, g.bytes())
        repeat(6) { g.earn() }
        assertEquals(12, g.energy)
        assertNull(g.reward)
        g.turn(PetAction.GIFT)
        assertTrue(g.cooling)
        val current = g.hp
        g.inspect(2)
        g.choose(2)
        assertEquals(current, g.hp)
        assertTrue(g.cooling)
        g.move(PetAction.GIFT)
        assertFalse(g.running)
        g.leave()
        assertTrue(g.confirming)
        assertTrue(g.cancel())
        assertEquals(PetScene.DUEL, g.scene)
        g.leave()
        val restored = g.resume()
        restored.confirmLeave()
        assertEquals(PetScene.TRAIL, restored.scene)
        assertEquals(0, restored.stamps)
        assertEquals(g.energy, restored.energy)
        assertEquals(0, restored.journal.xp(0))
    }

    @Test fun pendingMoveIsStableAfterEveryFrameAndInviteCannotBeDoubled() {
        var g = PetGame(1, 0L, "")
        g.charge(12)
        g.enter(PetStop.SWORD)
        g.move(PetAction.GIFT)
        repeat(PetGame.FRAMES) {
            g = g.resume()
            val saved = g.bytes()
            g.earn()
            g.move(PetAction.POKE)
            g.inspect(2)
            g.leave()
            assertArrayEquals(saved, g.bytes())
            g.advance()
        }
        assertEquals(8, g.energy)
        assertEquals(8, g.targetHp)
        assertTrue(g.canInvite)
        g.turn(PetAction.INVITE)
        g = g.resume()
        val gained = g.profile()
        g.invite()
        g.advance()
        g.earn()
        assertEquals(gained, g.profile())
        assertEquals(5, g.energy)
        assertEquals(1, g.journal.xp(0))
        assertEquals(4, g.journal.count)
        g.leave()
        g.focus(PetStop.SWORD)
        g.enter(PetStop.SWORD)
        assertEquals(PetScene.TRAIL, g.scene)
        assertEquals(1, g.stamps)
        val next = PetGame(2, 123L, gained)
        assertTrue(next.journal.knows(3))
        assertEquals(0, next.energy)
        assertEquals(0, next.stamps)
    }

    @Test fun optionalStopsCanBeSkippedAndRetriedWithoutTouchingRareInvitations() {
        val g = PetGame(1, 0L, "")
        val minimum = listOf(PetStop.SWORD, PetStop.GATE, PetStop.PEAK)
        assertTrue(g.climb(minimum, false) >= 3)
        assertFalse(g.done(PetStop.DEN))
        assertEquals(3, g.journal.count)
        val done = g.bytes()
        g.earn()
        g.confirmLeave()
        g.leave()
        g.move(PetAction.GIFT)
        assertArrayEquals(done, g.bytes())
    }

    @Test fun ignoringStrengthAndHeavyWarningsCanLoseButCannotEraseFriends() {
        val g = PetGame(24, 0L, "")
        g.inspect(2)
        g.choose(2)
        val before = g.profile()
        g.enter(PetStop.SWORD)
        repeat(4) {
            g.charge(2)
            g.turn(PetAction.POKE)
        }
        assertEquals(OrbitResult.LOST, g.result)
        assertEquals(before, g.profile())
        assertNull(g.reward)
        assertEquals(0, g.score)
        assertEquals(0, g.hp)
        assertEquals(4, g.turns)
        assertTrue(g.status.endsWith("第 4 回合"))
        assertEquals("体力耗尽", g.idleLabel)
        val settled = g.bytes()
        g.earn()
        g.move(PetAction.GIFT)
        g.leave()
        g.advance()
        assertArrayEquals(settled, g.bytes())
    }

    @Test fun damagedJournalCannotReplaceTheStarterOrResurrectUnknownPets() {
        val p = PetJournal.read("").encode()
        assertTrue(runCatching { PetJournal.read(p.dropLast(5)) }.isFailure)
        assertTrue(runCatching { PetJournal.read("!not-a-journal!") }.isFailure)
    }

    @Test fun adviceOnlyNamesAnAvailableCompanionWhoImprovesTheMatchup() {
        val game = PetGame(1, 0L, "")
        game.inspect(2)
        game.choose(2)
        game.enter(PetStop.SWORD)
        assertEquals(PetType.BREEZE, game.target.type)
        assertEquals(-1, game.strength)
        val neutral = checkNotNull(game.alternative)
        assertTrue(game.journal.knows(neutral.id))
        assertEquals(0, neutral.type.against(game.target.type))
        game.inspect(neutral.id)
        game.choose(neutral.id)
        assertNull(game.alternative)

        val journal = PetJournal.read(game.profile())
        journal.befriend(5)
        journal.befriend(8)
        repeat(3) { journal.train(8) }
        val richer = PetGame(1, 0L, journal.encode())
        richer.enter(PetStop.SWORD)
        assertEquals(8, richer.alternative?.id)
        richer.inspect(8)
        richer.choose(8)
        assertEquals(1, richer.strength)
        assertNull(richer.resume().alternative)
    }

    @Test fun aCrystalAndAnArmouredOpeningOnlyBlockFiveAndCanBeBrokenOnce() {
        val journal = PetJournal.read("").apply { befriend(4) }
        val g = PetGame(13, 5L, journal.encode())
        g.focus(PetStop.GUARD)
        g.enter(PetStop.GUARD)
        assertEquals(PetIntent.SHELL, g.intent)
        assertEquals(1, Regex("挡 5").findAll("${g.weatherText} ${g.intentText}").count())
        assertEquals(3, g.forecast(PetAction.POKE).hit)
        g.inspect(4)
        g.choose(4)
        g.charge(4)
        assertEquals(22, g.forecast(PetAction.GIFT).hit) // 12 + strength 3 + armour break 7
        g.turn(PetAction.GIFT)
        assertEquals(2, g.targetHp)
    }

    @Test fun displayedHealingIsLimitedByMissingHealthBeforeTheReturnHit() {
        val full = PetGame(1, 0L, "")
        full.enter(PetStop.SWORD)
        full.charge(4)
        assertEquals(0, full.forecast(PetAction.GIFT).heal)
        assertFalse(full.skillHint(PetAction.GIFT, false).contains("回"))
        full.turn(PetAction.GIFT)
        assertEquals(28, full.hp)
        assertFalse(full.feedback.contains("恢复"))

        val g = PetGame(16, 0L, "")
        g.enter(PetStop.SWORD)
        g.charge(6)
        g.turn(PetAction.POKE)
        assertEquals(27, g.hp)
        assertEquals(21, g.targetHp)
        assertEquals("打10回3受3", g.skillHint(PetAction.GIFT, false))
        assertEquals("打10\n回3受3", g.skillHint(PetAction.GIFT, true, 2))
        assertEquals(g.skillHint(PetAction.GIFT, false), g.resume().skillHint(PetAction.GIFT, true))
        g.turn(PetAction.GIFT)
        assertEquals(27, g.hp)
        assertEquals(11, g.targetHp)
        assertEquals("休息 1 回合", g.skillHint(PetAction.GIFT, false))
        assertEquals("休息 1 回合", g.skillHint(PetAction.GIFT, true, 2))
    }

    @Test fun invitingAfterSwitchingOnlyEvolvesThePetThatActuallyBattled() {
        val journal = PetJournal.read("").apply { repeat(2) { train(0) } }
        var g = PetGame(1, 7L, journal.encode())
        g.enter(PetStop.SWORD)
        g.charge(9)
        g.turn(PetAction.GIFT)
        assertEquals(8, g.targetHp)
        g.inspect(2)
        g.choose(2)
        g.move(PetAction.INVITE)
        repeat(5) { g.advance() }
        g = g.resume()
        repeat(PetGame.FRAMES - 5) { g.advance() }
        assertEquals(PetScene.REWARD, g.scene)
        assertTrue(g.feedback.contains("苔枝鹿"))
        assertTrue(g.captured)
        assertEquals(2, g.active.id)
        assertEquals(3, g.journal.xp(0))
        assertEquals(0, g.journal.xp(2))
        assertEquals(0, g.journal.xp(3))
        assertEquals(2, g.energy)
        val snapshot = g.bytes()
        g.invite()
        g.move(PetAction.INVITE)
        g.advance()
        assertArrayEquals(snapshot, g.bytes())
    }

    @Test fun changingLeaderNeverRefreshesSkillOrHealsAndOnlyParticipantsEvolve() {
        var g = PetGame(24, 44L, "")
        g.enter(PetStop.SWORD)
        g.charge(12)
        g.turn(PetAction.GIFT)
        val hp = g.hp
        val previous = g.targetHp
        val stock = g.energy
        repeat(30) { step ->
            g.inspect(step % 3)
            if (step % 4 == 0) g = g.resume()
            g.choose(step % 3)
            assertEquals(step % 3, g.active.id)
            assertEquals(hp, g.hp)
            assertEquals(previous, g.targetHp)
            assertEquals(stock, g.energy)
            assertTrue(g.cooling)
            g.move(PetAction.GIFT)
            assertFalse(g.running)
        }
        g.inspect(1)
        g.choose(1)
        while (g.scene == PetScene.DUEL && g.turns < 8) {
            val action = if (g.cooling) PetAction.POKE else PetAction.GIFT
            g.charge(action.cost)
            g.turn(action)
        }
        assertEquals(PetScene.REWARD, g.scene)
        assertEquals(1, g.journal.xp(0))
        assertEquals(1, g.journal.xp(1))
        assertEquals(0, g.journal.xp(2))
        g.leave()
        assertTrue(g.confirming)
        g = g.resume()
        assertTrue(g.cancel())
        g.charge(3)
        g.invite()
        assertTrue(g.captured)
        val later = PetGame(1, 46L, g.profile())
        assertEquals(1, later.active.id)
        assertTrue(later.journal.knows(g.target.id))
    }

    @Test fun everyGiftWeatherAndOpponentPreviewSurvivesMidTurnRestore() {
        // A full-collection fixture exercises every suit, distinct from the campaign test above.
        val collection = PetJournal.read("")
        PetRoster.all.filterNot { collection.knows(it.id) }.forEach { collection.befriend(it.id) }
        for (stage in listOf(2, 6, 10, 14, 18, 22)) for (pet in PetRoster.all) {
            var game = PetGame(stage, 417L, collection.encode())
            game.inspect(pet.id)
            game.choose(pet.id)
            game.enter(PetStop.SWORD)
            repeat(3) { i ->
                if (game.scene == PetScene.DUEL && game.result == OrbitResult.PLAYING) {
                    val action = if (i == 1) PetAction.GIFT else PetAction.PARRY
                    game.charge(action.cost)
                    val before = game.forecast(action)
                    val answers = game.energy
                    val hp = game.hp
                    val opponent = game.targetHp
                    game.move(action)
                    repeat(8) { game.advance() }
                    game = game.resume()
                    assertEquals(before, game.forecast(action))
                    repeat(PetGame.FRAMES - 8) { game.advance() }
                    assertFalse(game.running)
                    assertEquals(opponent - before.hit + before.enemyHeal, game.targetHp)
                    assertEquals((hp + before.heal - before.taken).coerceAtLeast(0), game.hp)
                    assertEquals(answers - action.cost + before.refund - before.steal, game.energy)
                }
            }
        }
    }
}
