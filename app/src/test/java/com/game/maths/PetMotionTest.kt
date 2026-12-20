package com.game.maths

import androidx.compose.ui.geometry.Offset
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class PetMotionTest {
    @Test fun restingPetsSettleWithoutSimulatingAnAttackOrLiftingTheirFeet() {
        for (pet in PetRoster.all) {
            val neutral = PetPose()
            var playerBlink = false
            var enemyBlink = false
            var first = false
            var tail = false
            for (enemy in listOf(false, true)) {
                assertEquals(neutral, petRestPose(pet, 0f, enemy))
                assertEquals(neutral, petRestPose(pet, PET_REST_SECONDS, enemy))
            }
            for (i in 0..140) {
                val t = i / 30f
                val player = petRestPose(pet, t, false)
                val opponent = petRestPose(pet, t, true)
                playerBlink = playerBlink || player.blink
                enemyBlink = enemyBlink || opponent.blink
                assertFalse(player.blink && opponent.blink)
                for (pose in listOf(player, opponent)) {
                    first = first || pose.breath > .6f
                    tail = tail || kotlin.math.abs(pose.flick) > .55f
                    assertTrue(pose.breath in 0f..1.2f)
                    assertTrue(kotlin.math.abs(pose.look) <= 5.01f)
                    assertEquals(0f, PetRig(pet, 1, pose).lift, 0f)
                    assertEquals(neutral.foot, pose.foot)
                    assertEquals(0f, pose.reach + pose.brace + pose.recoil + pose.cheer, 0f)
                    assertFalse(pose.hurt)
                }
            }
            assertTrue(playerBlink && enemyBlink && first && tail)
        }
    }

    private fun PetGame.snapshot(): PetGame {
        val bytes = ByteArrayOutputStream().also { save(BattleWriter(it)) }
        return PetGame.load(stage, BattleReader(ByteArrayInputStream(bytes.toByteArray())))
    }

    @Test fun forecastsSoundAndRecoilMeetOnTheSameFramesAcrossTheStory() {
        val gifts = mutableSetOf<PetGift>()
        val intents = mutableSetOf<PetIntent>()
        var guards = 0
        var silenced = 0
        for (stage in 1..PetTrail.story.size) {
            for (id in 0..5) {
                val profile = PetJournal.read("")
                if (!profile.knows(id)) profile.befriend(id)
                profile.lead(id)
                for (action in listOf(PetAction.POKE, PetAction.PARRY, PetAction.GIFT)) {
                    val g = PetGame(stage, 8, profile.encode())
                    g.enter(PetStop.SWORD)
                    // Later chapters survive an opening poke, exposing the other
                    // two intents in the resident's cycle and real healing.
                    if (stage >= 9 && stage % 4 in 1..2) {
                        g.earn()
                        g.move(PetAction.POKE)
                        repeat(PetGame.FRAMES) { g.advance() }
                        g.cues.take()
                    }
                    val originalHits = g.impactCount
                    repeat(2) { g.earn() }
                    val hp = g.hp
                    val targetHp = g.targetHp
                    val forecast = g.forecast(action)
                    val gift = g.active.gift.takeIf { action == PetAction.GIFT }
                    if (gift != null) gifts.add(gift)
                    intents.add(g.intent)
                    val turn = PetTurn(action, gift, g.intent, forecast, targetHp)
                    g.move(action)
                    assertNotNull(g.cues.take())
                    assertEquals(forecast, g.forecast(action))
                    for (i in 1 until PetGame.FRAMES) {
                        g.advance()
                        assertEquals(hp, g.hp)
                        assertEquals(targetHp, g.targetHp)
                        val cue = g.cues.take()
                        when {
                            i == 5 -> assertEquals(GameCue.petHit(g.active.type), cue)
                            i == 12 && forecast.taken > 0 -> assertEquals(GameCue.petHit(g.target.type), cue)
                            i == 12 && !forecast.stun && forecast.hit < targetHp -> {
                                assertTrue(turn.guarded)
                                assertEquals(GameCue.PET_GUARD, cue)
                                guards++
                            }
                            else -> {
                                assertNull(cue)
                                if (i == 12) silenced++
                            }
                        }
                        assertEquals(i == 5 || i == 6, turn.pose(i.toFloat(), true).hurt)
                        assertEquals(forecast.taken > 0 && i >= 12, turn.pose(i.toFloat(), false).hurt)
                        if (i < 5) assertEquals(targetHp, turn.targetHealth(i))
                        else if (i < 12) assertEquals(targetHp - forecast.hit, turn.targetHealth(i))
                    }
                    assertEquals(if (forecast.taken > 0) 2 else 1, g.impactCount - originalHits)
                    g.advance()
                    assertFalse(g.running)
                    assertEquals(turn.playerHealth(hp, 13), g.hp)
                    assertEquals(turn.targetHealth(13), g.targetHp)
                }
            }
        }
        assertEquals(PetGift.entries.toSet(), gifts)
        assertEquals(PetIntent.entries.toSet(), intents)
        assertTrue(guards > 0 && silenced > 0)
    }

    @Test fun anInviteIsNeverADamageOrShieldEventEvenAfterResume() {
        val g = PetGame(1, 8, "")
        g.enter(PetStop.SWORD)
        repeat(3) { g.earn() }
        g.move(PetAction.GIFT)
        repeat(PetGame.FRAMES) { g.advance() }
        assertTrue(g.canInvite)
        g.cues.take()
        g.move(PetAction.INVITE)
        repeat(4) { g.advance() }
        val copy = g.snapshot()
        for (i in 5 until PetGame.FRAMES) {
            copy.advance()
            assertNull(copy.cues.take())
            assertEquals(0, copy.impactCount)
            assertFalse(copy.captured)
        }
        copy.advance()
        assertEquals(GameCue.FRIEND, copy.cues.take())
        assertTrue(copy.captured)
        assertEquals(1, copy.joined)
        copy.advance()
        assertNull(copy.cues.take())
    }

    @Test fun eachAnatomyCastsFromItsOwnJointAndReactsOnlyAfterContact() {
        val turn = PetTurn(PetAction.PARRY, null, PetIntent.CRASH, PetForecast(6, 0), 19)
        for (enemy in listOf(false, true)) {
            val launch = if (enemy) PET_RESPONSE else PET_LAUNCH
            val origin = Offset(if (enemy) 180f else 50f, 55f)
            val target = Offset(if (enemy) 92f else 153f, 63f)
            val loaded = turn.pose(launch - 1.3f, enemy)
            val release = turn.pose(launch, enemy)
            assertTrue(loaded.load > .9f && loaded.foot.y < release.foot.y)
            assertTrue(release.wrist.x > loaded.wrist.x + 20f)
            assertEquals(1f, release.reach, .001f)
            for (pet in PetRoster.all) for (form in 0..2) {
                val rig = PetRig(pet, form, release)
                val source = rig.origin(origin, 100f, enemy)
                assertEquals(enemy, source.x < origin.x)
                assertTrue(rig.emitter.x > 22f)
                assertTrue((rig.emitter - rig.head).getDistance() > 16f)
                assertEquals(source, petFlight(source, target, 0f, 13f))
                assertEquals(target.x, petFlight(source, target, 1f, 13f).x, .0001f)
                assertEquals(target.y, petFlight(source, target, 1f, 13f).y, .0001f)
            }
        }
        assertEquals(0f, turn.pose(4.99f, true).recoil, 0f)
        assertTrue(turn.pose(5.7f, true).recoil > .95f)
        assertFalse(turn.pose(PET_RESPONSE, true).hurt)
        assertTrue(turn.pose(12f, false).brace > .99f)
        assertFalse(turn.pose(12.5f, false).hurt)
        assertEquals(0f, turn.pose(14f, false).brace, 0f)
    }

    @Test fun crestAndFeetStaySynchronizedDuringPromotion() {
        val before = petRewardPose(0f, true, true)
        val rising = petRewardPose(.42f, true, true)
        val landed = petRewardPose(.78f, true, true)
        val finished = petRewardPose(1f, true, true)
        assertEquals(0f, before.growth, 0f)
        assertTrue(rising.growth > 0f && rising.growth < 1f)
        assertTrue(rising.lift > 4f)
        assertTrue(landed.load > .5f)
        assertEquals(0f, landed.lift, 0f)
        assertEquals(1f, finished.growth, 0f)
        assertEquals(0f, finished.load, 0f)
        val figures = PetRoster.all.distinctBy { it.shape }
        val heads = figures.map { PetRig(it, 0, PetPose()).head }
        assertEquals(PetFigure.entries.size, heads.distinct().size)
        for (pet in PetRoster.all) for (rank in 1..2) {
            val original = PetRig(pet, rank - 1, PetPose())
            val growing = PetRig(pet, rank, before)
            val grown = PetRig(pet, rank, finished)
            assertEquals(original.head, growing.head)
            assertEquals(original.scale, growing.scale, .00001f)
            assertNotEquals(original.head, grown.head)
        }
    }
}
