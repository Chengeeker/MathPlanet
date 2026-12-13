package com.game.maths

import com.game.maths.DefensePlant.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class DefenseFeedbackTest {
    private fun mini(number: Int): DefenseEngine {
        val level = checkNotNull(GardenLevels.get("MINI_$number"))
        return DefenseEngine(Random(91), level.field, gardenLevel = level).apply { start() }
    }

    private fun campaign(number: Int): DefenseEngine {
        val level = checkNotNull(DefenseCampaign.level(number))
        return DefenseEngine(Random(91), level.battlefield, level).apply { start() }
    }

    private fun DefenseEngine.advance(ms: Long) {
        var left = ms
        while (left > 0) {
            val dt = minOf(left, 100L)
            step(dt, DefenseDifficulty.RELAXED)
            left -= dt
        }
    }

    private fun DefenseEngine.walker(bud: DefensePlant, row: Int = 1) =
        specialEnemy(ZombieKind.DRIFTER, row, 8.85f).apply { graft = GraftAttack(bud) }

    @Test fun walkersChargeIndependentlyAndFireFromTheLeftSide() {
        val game = mini(1)
        val first = game.walker(PEA)
        game.advance(400)
        val second = game.walker(PEA, 2)
        game.advance(1_099)
        assertTrue(game.graftPeas.isEmpty())
        assertTrue(first.graft!!.charge > .9f)
        assertEquals(0f, second.graft!!.charge, 0f)
        val x = first.x
        game.advance(1)
        val pea = game.graftPeas.single()
        assertEquals(first.row, pea.row)
        assertEquals(x, pea.origin, .001f)
        assertTrue(pea.launchX < pea.origin)
        assertEquals(1f, first.graft!!.recoil, 0f)
        game.advance(399)
        assertEquals(1, game.graftPeas.size)
        assertTrue(pea.x < pea.launchX)
        assertEquals(0f, first.graft!!.recoil, 0f)
        game.advance(1)
        assertEquals(listOf(1, 2), game.graftPeas.map { it.row })
    }

    @Test fun liveWavePreviewsNameTheActualGraftAndSuccessiveWalkersFireOffBeat() {
        val game = mini(1)
        val run = game.garden!!
        game.advance(15_900)
        assertTrue(run.warning(game)!!.contains("豌豆僵尸"))
        game.advance(10_600)
        val second = game.zombies.last()
        assertEquals(PEA, second.bud)
        game.advance(1_500)
        assertTrue(game.graftPeas.none { it.row == second.row })
        game.advance(350)
        assertTrue(game.graftPeas.any { it.row == second.row })
        game.advance(8_500)
        assertTrue(run.warning(game)!!.contains("坚果僵尸"))
        game.advance(150)
        assertEquals(WALL, game.zombies.last().bud)
    }

    @Test fun doubleGraftFiresAt180msGapWithoutDelayingTheNextBurst() {
        val game = mini(17)
        game.walker(DOUBLE)
        game.walker(WALL, 4)
        game.advance(1_500)
        assertEquals(1, game.graftPeas.size)
        game.advance(179)
        assertEquals(1, game.graftPeas.size)
        game.advance(1)
        assertEquals(2, game.graftPeas.size)
        game.advance(1_319)
        assertEquals(2, game.graftPeas.size)
        game.advance(1)
        assertEquals(listOf(1, 1, 1), game.graftPeas.map { it.row })
        game.reset()
        game.start()
        game.advance(200)
        assertTrue(game.graftPeas.isEmpty())
        assertTrue(game.zombies.isEmpty())
    }

    @Test fun bitingCancelsTheSecondShotAndRequiresAFreshCharge() {
        val game = mini(1)
        val actor = game.walker(DOUBLE)
        game.advance(1_500)
        assertEquals(1, game.graftPeas.size)
        game.graftPeas.clear()
        val wall = DefensePlantUnit(WALL, actor.row, actor.x.toInt())
        game.plants += wall
        game.advance(1_800)
        assertTrue(wall.health < WALL.health)
        assertTrue(game.graftPeas.isEmpty())
        game.plants.remove(wall)
        game.advance(1_499)
        assertTrue(game.graftPeas.isEmpty())
        game.advance(1)
        assertEquals(1, game.graftPeas.size)
    }

    @Test fun stunPausesChargeAndChillHalvesItsSpeed() {
        val game = mini(1)
        val actor = game.walker(PEA)
        actor.stunnedMs = 501L
        game.advance(500)
        actor.stunnedMs = 0
        actor.slowedMs = 3_001L
        game.advance(2_900)
        assertTrue(game.graftPeas.isEmpty())
        game.advance(100)
        assertEquals(1, game.graftPeas.size)
    }

    @Test fun newlyPlacedOuterShieldInterceptsBeforeInnerPlantOrDistantTarget() {
        val game = mini(1)
        val distant = DefensePlantUnit(WALL, 1, 3)
        game.plants += distant
        val pea = GraftPea(1, 8.85f)
        assertFalse(pea.step(game, 100))
        val shield = DefensePlantUnit(PUMPKIN, 1, 6, health = 20)
        val inner = DefensePlantUnit(PEA, 1, 6)
        val buried = DefensePlantUnit(MINE, 1, 7)
        val otherLane = DefensePlantUnit(WALL, 2, 7)
        game.plants.addAll(listOf(inner, shield, buried, otherLane))
        assertTrue(pea.step(game, 1_500))
        assertFalse(shield in game.plants)
        assertTrue(shield.hurtMs > 0)
        for (plant in game.plants) assertEquals(plant.type.health, plant.health)
        assertTrue(GraftPea(1, 8.85f).step(game, 1_500))
        assertEquals(PEA.health - 20, inner.health)
        assertEquals(WALL.health, distant.health)
    }

    @Test fun pepperSignalsBeforeClearingOnlyItsLaneAboveTheBase() {
        val game = mini(17)
        val pepper = game.walker(JALAPENO, 2)
        val base = game.plants.first { it.row == 2 && it.col == 1 }
        val sameLane = DefensePlantUnit(WALL, 2, 1)
        val safe = DefensePlantUnit(WALL, 1, 1)
        game.plants.addAll(listOf(sameLane, safe))
        game.advance(1_500)
        assertEquals(0f, pepper.graft!!.charge, 0f)
        pepper.x = 5.4f
        game.advance(1_000)
        assertTrue(pepper.graft!!.charge > .9f)
        assertTrue(sameLane in game.plants)
        game.advance(100)
        assertFalse(sameLane in game.plants)
        assertTrue(base in game.plants && safe in game.plants)
        assertEquals(0, pepper.totalHealth)
        assertTrue(game.explosions.any { it.kind == DefenseEffectKind.FLAME_ROW && it.row == 2 })
    }

    @Test fun miniatureAndArmoredArrivalsUseTheirActualStartingHealth() {
        for (game in listOf(campaign(25), mini(10))) {
            repeat(450) { if (game.zombies.isEmpty()) game.advance(100) }
            assertTrue(game.zombies.isNotEmpty())
            for (tiny in game.zombies) {
                assertTrue(tiny.spawnHealth < tiny.type.health + tiny.type.armor)
                assertEquals(tiny.totalHealth, tiny.spawnHealth)
                assertEquals(1f, tiny.healthFraction, 0f)
                tiny.health -= 10
                assertEquals(1f - 10f / tiny.spawnHealth, tiny.healthFraction, .0001f)
            }
        }
        val pool = mini(17)
        pool.advance(27_000)
        val armored = pool.zombies.single { it.bud == WALL }
        assertEquals(armored.type.health + armored.type.armor + 280, armored.spawnHealth)
        assertEquals(1f, armored.healthFraction, 0f)
        armored.armor -= 20
        assertEquals(1f - 20f / armored.spawnHealth, armored.healthFraction, .0001f)
    }

    @Test fun repeaterAndGatlingDelayEachPeaWithoutChangingBurstDamage() {
        for ((plant, count) in listOf(DOUBLE to 2, GATLING to 4)) {
            val game = mini(1)
            game.plants += DefensePlantUnit(plant, 1, 3, elapsedMs = plant.intervalMs)
            game.specialEnemy(ZombieKind.DRIFTER, 1, 8.5f)
            game.advance(1)
            val shots = game.shots.sortedBy { it.burstIndex }
            assertEquals(count, shots.size)
            assertEquals(plant.damage, shots.sumOf { it.damage })
            assertTrue(shots.first().x > shots.first().launchX)
            shots.drop(1).forEach {
                assertTrue(it.delayMs > 0)
                assertEquals(it.launchX, it.x, 0f)
            }
            game.advance(500)
            assertTrue(shots.all { it.delayMs == 0L && it.x > it.launchX })
            assertTrue(shots.zipWithNext().all { (a, b) -> a.x > b.x })
        }
    }

    @Test fun splitPeaFiresOneForwardAndTwoStaggeredShotsBackward() {
        val game = mini(1)
        game.plants += DefensePlantUnit(SPLITPEA, 1, 4, elapsedMs = SPLITPEA.intervalMs)
        game.specialEnemy(ZombieKind.DRIFTER, 1, 1.5f)
        game.specialEnemy(ZombieKind.DRIFTER, 1, 8.5f)
        game.advance(1)
        val front = game.shots.single { it.direction > 0 }
        val back = game.shots.filter { it.direction < 0 }.sortedBy { it.burstIndex }
        assertEquals(2, back.size)
        assertTrue(front.launchX > 4.5f && front.x > front.launchX)
        assertTrue(back.all { it.launchX < 4.5f && it.sourceCol == 4 && it.sourceRow == 1 })
        assertTrue(back.first().x < back.first().launchX)
        assertTrue(back.last().delayMs > 0)
        game.advance(90)
        assertEquals(back.last().launchX, back.last().x, 0f)
        game.advance(130)
        assertTrue(back.first().x < back.last().x && back.last().x < back.last().launchX)
    }

    @Test fun bothFinalesShowTheCorrectDamageStageTrailAndLastOnePercent() {
        for ((game, maximum) in listOf(campaign(50) to 6_400, mini(20) to 7_600)) {
            val boss = game.special!!.mech!!
            assertEquals(maximum, boss.maxHealth)
            game.advance(11_900)
            assertFalse(boss.hit(100))
            game.advance(100)
            assertEquals(game.elapsedMs, boss.castStartedAtMs)
            assertTrue(boss.vulnerable && boss.active)
            val quarter = maximum / 4
            assertTrue(boss.hit(quarter - 1))
            assertEquals(1, boss.phase)
            assertTrue(boss.hit(1))
            assertEquals(2, boss.phase)
            assertEquals(75, boss.remainingPercent)
            assertEquals(.75f, boss.remainingFraction, 0f)
            assertTrue(boss.hitMs > 0)
            game.advance(300)
            assertEquals(0L, boss.hitMs)
            assertEquals(1f, boss.damageTrail, 0f)
            game.advance(200)
            assertTrue(boss.damageTrail > .75f && boss.damageTrail < 1f)
            game.advance(1_200)
            assertEquals(.75f, boss.damageTrail, 0f)
            assertTrue(boss.hit(quarter))
            assertEquals(3, boss.phase)
            assertTrue(boss.hit(quarter))
            assertEquals(4, boss.phase)
            assertTrue(boss.hit(quarter - 1))
            assertEquals(1, boss.remainingPercent)
            assertTrue(boss.hit(100))
            assertEquals(0, boss.remainingPercent)
            assertFalse(boss.active || boss.vulnerable)
            game.reset()
            game.start()
            val fresh = game.special!!.mech!!
            assertEquals(1, fresh.phase)
            assertEquals(100, fresh.remainingPercent)
            assertEquals(1f, fresh.damageTrail, 0f)
            assertFalse(fresh.active || fresh.vulnerable)
        }
    }

    @Test fun counterClearsTheOrbAndExtendsTheSameVulnerabilityWindow() {
        for (game in listOf(campaign(50), mini(20))) {
            val boss = game.special!!.mech!!
            game.advance(17_000)
            assertNotNull(boss.ballX)
            val start = boss.castStartedAtMs
            val remaining = boss.exposedMs
            boss.counter(game)
            assertNull(boss.ballX)
            assertFalse(boss.active)
            assertEquals(start, boss.castStartedAtMs)
            assertEquals(remaining + 3_000L, boss.exposedMs)
            game.advance(boss.exposedMs - 1)
            assertTrue(boss.hit(20))
            game.advance(1)
            assertFalse(boss.hit(20))
        }
    }
}
