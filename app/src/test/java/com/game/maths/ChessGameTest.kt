package com.game.maths

import com.game.maths.ChessBeast.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class ChessGameTest {
    private fun ChessGame.bytes(): ByteArray = ByteArrayOutputStream().let {
        save(BattleWriter(it))
        it.toByteArray()
    }

    private fun copy(game: ChessGame): ChessGame {
        val raw = game.bytes()
        val input = BattleReader(ByteArrayInputStream(raw))
        return ChessGame.load(game.stage, input).also {
            assertEquals(0, input.available())
            assertArrayEquals(raw, it.bytes())
        }
    }

    private fun ChessGame.finishWave() {
        var steps = 0
        while (running && steps++ < 500) advance()
        assertFalse("non-terminating combat in $stage/$wave", running)
    }

    @Test fun mirroredDisplayUsesFrontSlotsAtTheRiver() {
        val indices = (0..2).flatMap { row ->
            (0..3).map { col ->
                chessIndex(row, col).also {
                    assertEquals(row, chessRow(it))
                    assertEquals(col in 1..2, chessFront(it))
                    assertEquals(col < 2, it < 6)
                }
            }
        }
        assertEquals((0..11).toList(), indices.sorted())
    }

    @Test fun recruitmentAndSwapDoNotChargeForMisplacedTaps() {
        val game = ChessGame(1, 12)
        assertFalse(game.ready)
        game.select(0)
        game.tap(0)
        assertEquals(0, game.deployed)
        assertEquals(0, game.coins)
        assertEquals(BEAR, game.selected)
        game.earn()
        assertTrue(game.canPlace(0))
        game.tap(8)
        assertEquals(3, game.coins)
        game.select(0)
        game.tap(4)
        assertEquals(3, game.coins)
        game.select(0)
        game.tap(3)
        assertEquals(1, game.coins)
        assertEquals(ChessPiece(BEAR), game.party[3])
        game.earn()
        game.select(1)
        game.tap(3)
        assertEquals(4, game.coins)
        assertEquals(SQUIRREL, game.selected)
        game.tap(2)
        assertEquals(2, game.coins)
        assertEquals(setOf(ChessClan.GROVE), chessBonds(game.party))
        game.tap(2)
        game.tap(3)
        assertEquals(SQUIRREL, game.party[3]?.beast)
        assertEquals(BEAR, game.party[2]?.beast)
        game.tap(3)
        game.tap(4)
        assertNull(game.party[3])
        assertEquals(SQUIRREL, game.party[4]?.beast)
        assertEquals(2, game.coins)
        game.tap(4)
        assertTrue(game.cancel())
        assertFalse(game.cancel())
        assertEquals(2, game.coins)
    }

    @Test fun promotionWorksAtCapacityOnlyOnTheChosenCopy() {
        val game = ChessGame(1, 35)
        repeat(7) { game.earn() }
        assertEquals(9, game.coins)
        assertEquals(3, game.earned)
        assertNull(game.reward)
        for (slot in listOf(0, 5)) {
            game.select(0)
            game.tap(slot)
        }
        assertTrue(chessBonds(game.party).isEmpty())
        game.select(1)
        game.tap(1)
        assertEquals(game.capacity, game.deployed)
        game.select(0)
        assertEquals(2, game.promotion(BEAR))
        assertTrue(game.canPlace(0))
        assertTrue(game.canPlace(5))
        game.tap(1)
        assertEquals(3, game.coins)
        game.tap(3)
        assertEquals(3, game.coins)
        game.tap(5)
        assertEquals(1, game.coins)
        assertEquals(ChessPiece(BEAR, 2), game.party[5])
        assertEquals(2, game.deployed)
        assertNull(game.party[0])
        assertEquals(2, game.rank(BEAR))
        game.tap(5)
        game.sell(1)
        assertEquals(1, game.coins)
        game.sell(5)
        assertEquals(4, game.coins)
        game.sell(5)
        assertEquals(4, game.coins)
        assertEquals(2, game.rank(BEAR))
    }

    @Test fun finalCoinCannotBeLostOnAnEmptyBoard() {
        val game = ChessGame(1, 2026)
        repeat(3) { game.earn() }
        repeat(25) { game.refresh() }
        assertEquals(3, game.coins)
        assertFalse(game.canRefresh)
        val slot = game.shelves.indexOfFirst { it.cost == 2 }
        assertTrue(slot >= 0)
        game.select(slot)
        game.tap(3)
        assertEquals(1, game.coins)
        game.refresh()
        game.tap(3)
        assertFalse(game.canSell)
        game.sell(3)
        assertEquals(1, game.deployed)
        assertTrue(game.cancel())
        assertTrue(game.ready)
    }

    @Test fun rosterMergesAcrossIndependentlySavedStagesAndNeverPowersUpANewRun() {
        val left = ChessGame(1, 32)
        left.earn()
        left.select(0)
        left.tap(1)
        var book = OrbitBook(OrbitKind.CHESS).capture(OrbitSession(left), 0)
        val right = ChessGame(19, 42, book.profile)
        right.earn()
        val other = right.shelves.indexOfFirst { it != BEAR }
        val kind = right.shelves[other]
        right.select(other)
        right.tap(3)
        book = book.capture(OrbitSession(right), 1)
        val back = OrbitBook.decode(OrbitKind.CHESS, book.encode()).resume(1).game as ChessGame
        assertEquals(1, back.rank(BEAR))
        assertEquals(1, back.rank(kind))
        assertEquals(left.party, back.party)
        assertEquals(left.coins, back.coins)
        val replay = ChessGame(1, 32, back.profile())
        assertEquals(0, replay.coins)
        assertEquals(0, replay.deployed)
        assertEquals(1, replay.rank(kind))
    }

    @Test fun snapshotRestoresSelectedShopFightingFramesRandomStreamAndPrize() {
        val game = ChessGame(1, 174)
        game.earn()
        game.select(0)
        val planned = copy(game)
        assertEquals(BEAR, planned.selected)
        planned.tap(3)
        planned.deploy()
        planned.toggleSpeed()
        repeat(7) { planned.advance() }
        assertTrue(planned.running)
        assertNull(planned.reward)
        val replay = copy(planned)
        planned.earn()
        planned.tap(3)
        planned.refresh()
        assertArrayEquals(replay.bytes(), planned.bytes())
        replay.finishWave()
        planned.finishWave()
        assertArrayEquals(planned.bytes(), replay.bytes())
        assertTrue(replay.choosing)
        assertFalse(replay.ready)
        assertEquals(2, replay.wave)
        val next = copy(replay)
        val picked = next.prizes.first()
        next.equip(picked)
        next.equip(picked)
        assertEquals(setOf(picked), next.charms)
        next.deploy()
        assertFalse(next.running)
        next.earn()
        next.deploy()
        assertTrue(next.running)
    }

    private fun arena(
        allies: Map<Int, ChessBeast>, enemies: Map<Int, ChessBeast>,
        ground: ChessGround = ChessGround.MEADOW, gear: Set<ChessCharm> = emptySet()
    ): ChessFight = ChessFight(List(12) { i ->
        (if (i < 6) allies[i] else enemies[i - 6])?.let { ChessPiece(it) }
    }, ground, gear)

    @Test fun bothSidesActAtOnceAndPlacementControlsTargeting() {
        val normal = arena(mapOf(1 to SQUIRREL), mapOf(0 to FOX, 1 to BEAR))
        val first = normal.rounds.first().strikes.single { it.from == 1 }
        assertEquals(7, first.to)
        assertEquals(8, first.amount)
        val dives = arena(mapOf(1 to KITE), mapOf(0 to FOX, 1 to BEAR))
        assertEquals(6, dives.rounds.first().strikes.single { it.from == 1 }.to)
        val draw = arena(mapOf(3 to BEAR), mapOf(3 to BEAR))
        assertTrue(draw.won)
        assertEquals(0, draw.rounds.last().after.sum())
        val mirror = arena(mapOf(3 to CRAB), mapOf(3 to CRAB))
        assertEquals(4, mirror.rounds.first().strikes.size)
        assertEquals(40, mirror.rounds.first().after[3])
    }

    @Test fun bondsEquipmentHealingAndSpecialFieldsAffectActualDamage() {
        val bonded = arena(mapOf(1 to BEAR, 3 to DEER), mapOf(0 to GOLEM))
        assertEquals(75, bonded.health[1])
        assertTrue(bonded.rounds[1].strikes.any { it.healing && it.from == 3 && it.to == 1 })
        val dark = arena(mapOf(1 to BEAR, 3 to DEER), mapOf(0 to GOLEM), ChessGround.ECLIPSE)
        assertTrue(dark.rounds.none { beat -> beat.strikes.any { it.healing } })
        val power = arena(mapOf(2 to BOAR, 3 to FOX), mapOf(3 to GOLEM),
            ChessGround.EMBERS, setOf(ChessCharm.SABRE))
        assertEquals(20, power.attacks[2])
        val winds = arena(mapOf(0 to KITE), mapOf(0 to GOLEM), ChessGround.RIDGE)
        assertEquals(24, winds.rounds[0].strikes.first().amount)
        assertEquals(14, winds.rounds[1].strikes.first().amount)
        val clocks = arena(mapOf(0 to BEAR, 1 to BEAR), mapOf(1 to GOLEM), ChessGround.BELL)
        assertEquals(2, clocks.rounds[2].strikes.count { it.from == 7 })
        val survival = arena(mapOf(0 to CRAB, 1 to SEAL), mapOf(0 to CRAB, 1 to SEAL), ChessGround.BROOK)
        assertTrue(survival.rounds.size <= 23)
    }

    @Test fun badPartyAndWrongStageCannotBeLoaded() {
        val state = ChessGame(1, 9).bytes()
        assertThrows(IllegalArgumentException::class.java) {
            ChessGame.load(2, BattleReader(ByteArrayInputStream(state)))
        }
        assertThrows(IllegalArgumentException::class.java) { ChessPiece(BEAR, 4) }
        assertThrows(IllegalArgumentException::class.java) { ChessPiece(GOLEM, 2) }
    }

    @Test fun everyRouteCanBeClearedUsingOnlyPublicPlayerActions() {
        assertEquals(20, ChessWorld.stages.size)
        assertEquals(2, ChessWorld.stages.count { it.bonus })
        for (stage in 1..ChessWorld.stages.size) {
            val outcomes = (1L..16L).map { seed -> play(stage, seed) }
            val wins = outcomes.count { it.first.result == OrbitResult.WON }
            println("chess stage $stage: $wins/16 clear, " +
                "${outcomes.count { it.first.rescued }} used shield, answers=${outcomes.sumOf { it.second } / 16.0}")
            assertTrue("No public path for stage $stage", wins > 0)
        }
    }

    /** Modest shop policy with no look-ahead or injected combat state. Every change
     * uses the same action guards and the same answer budget as a child playing. */
    private fun play(stage: Int, seed: Long): Pair<ChessGame, Int> {
        val game = ChessGame(stage, seed)
        var attempts = 0
        var answered = 0
        while (game.result == OrbitResult.PLAYING && attempts++ < 12) {
            if (game.choosing) {
                val priorities = listOf(ChessCharm.SABRE, ChessCharm.APRON, ChessCharm.BUCKLER, ChessCharm.LANCE)
                game.equip(priorities.firstOrNull { it in game.prizes } ?: game.prizes.first())
            }
            repeat(if (seed % 2 == 0L) 3 else 2) {
                game.earn()
                answered++
            }
            var decisions = 0
            while (game.coins > 0 && decisions++ < 16) {
                val party = game.party.filterNotNull().map { it.beast }
                val viable = game.shelves.indices.filter { i ->
                    val kind = game.shelves[i]
                    kind.cost <= game.coins && (game.deployed < game.capacity || game.promotion(kind) > 1)
                }
                if (viable.isEmpty()) {
                    if (!game.canRefresh || game.coins < 4 || party.distinct().size == party.size) break
                    game.refresh()
                    continue
                }
                val best = viable.maxBy { i ->
                    val kind = game.shelves[i]
                    game.promotion(kind) * 100 + when {
                        game.matches(kind).size == 1 -> 40
                        kind !in party && party.any { it.clan == kind.clan } -> 23
                        kind == BEAR -> 18
                        else -> kind.attack
                    }
                }
                val hero = game.shelves[best]
                game.select(best)
                val expectedFront = hero.hp >= 45
                val target = game.party.indices.filter { game.canPlace(it) }.maxBy { j ->
                    (if (chessFront(j) == expectedFront) 3 else 0) +
                        (if (game.enemy[j] != null) 1 else 0)
                }
                game.tap(target)
            }
            assertTrue("Cannot deploy $stage/$seed/${game.wave} ${game.hint}", game.ready)
            game.deploy()
            assertTrue(game.running)
            game.finishWave()
        }
        assertNotEquals(OrbitResult.PLAYING, game.result)
        if (game.result == OrbitResult.WON) assertTrue(game.score >= game.route.waves.size * 100)
        return game to answered
    }

    @Test fun fuzzedPlanningCannotProduceOrphanedSelectionOrOverspend() {
        val random = Random(8206)
        for (stage in 1..20) {
            val game = ChessGame(stage, random.nextLong())
            repeat(150) {
                when (random.nextInt(8)) {
                    0 -> game.earn()
                    1 -> game.select(random.nextInt(-1, 5))
                    2 -> game.cancel()
                    3 -> game.refresh()
                    4 -> game.sell(game.origin)
                    else -> game.tap(random.nextInt(-2, 12))
                }
                assertTrue(game.coins in 0..9)
                assertTrue(game.earned in 0..3)
                assertTrue(game.deployed in 0..game.capacity)
                assertTrue(game.stock < 0 || game.origin < 0)
                assertTrue(game.origin < 0 || game.focused != null)
                assertTrue(game.deployed > 0 || game.reward != null || game.shelves.any { it.cost <= game.coins })
            }
            copy(game)
        }
    }
}
