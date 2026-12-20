package com.game.maths

import androidx.compose.ui.geometry.Size
import com.game.maths.ChessBeast.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

/** Both tactics campaigns use the app's actual planner and answer evaluator. Their
 * battle clocks are kept still while a question is on screen, just like OrbitPlay. */
internal class TacticsPractice(private val game: OrbitGame, seed: Long) {
    private val session = OrbitSession(game, BattleRandom(seed + 43L * game.stage))
    private val settings = GameSettings(
        maxNumber = 30,
        terms = if (seed % 3 == 0L) 3 else 2,
        operations = Operation.entries.toSet(),
        answerMode = if (seed % 2 == 0L) AnswerMode.NUMERIC_INPUT else AnswerMode.MULTIPLE_CHOICE
    )
    val answered get() = session.answered
    private var now = 0L

    private fun snapshot() = ByteArrayOutputStream().let {
        game.save(BattleWriter(it))
        it.toByteArray()
    }

    fun solve() {
        val before = answered
        assertTrue(session.open(settings, now))
        val prompt = checkNotNull(session.pending)
        val task = prompt.problem
        val solution = MathEngine.evaluate(task.start, task.steps)
        assertTrue(solution in task.choices)
        fun submit(value: Int): AttemptOutcome {
            val reply = when (settings.answerMode) {
                AnswerMode.NUMERIC_INPUT -> {
                    prompt.draft = value.toString()
                    checkNotNull(AnswerExpression.evaluate(prompt.draft))
                }
                AnswerMode.MULTIPLE_CHOICE -> task.choices.single { it == value }.toDouble()
            }
            now += 2_000
            return session.answer(prompt, reply, now)
        }

        if (before == 0) {
            val unopened = snapshot()
            assertEquals(AttemptOutcome.RETRY, submit(task.choices.first { it != solution }))
            assertEquals("", prompt.draft)
            assertEquals(1, prompt.mistakes)
            session.defer(now)
            assertFalse(session.asking)
            assertEquals(AttemptOutcome.IGNORED, session.answer(prompt, solution.toDouble(), now))
            assertTrue(session.open(settings, now))
            assertSame(prompt, session.pending)
            assertArrayEquals(unopened, snapshot())
        }

        val expected = if (before == 0) AttemptOutcome.CORRECT_AFTER_RETRY else AttemptOutcome.CORRECT
        assertEquals(expected, submit(solution))
        assertEquals(before + 1, answered)
        assertEquals(before, session.firstTry)
        assertEquals(AttemptOutcome.IGNORED, session.answer(prompt, solution.toDouble(), now))
        assertNull(session.pending)
    }
}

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

    @Test fun oldShopHintUsesTheNewNameWithoutRewritingTheCheckpoint() {
        val game = ChessGame(1, 0)
        game.tap(0)
        val raw = game.bytes()
        val current = "动物".toByteArray()
        val old = "星兽".toByteArray()
        // Both names have the same modified UTF-8 length in BattleWriter.writeUTF.
        val offset = (0..raw.size - current.size).first { start ->
            current.indices.all { raw[start + it] == current[it] }
        }
        old.copyInto(raw, offset)
        val resumed = ChessGame.load(1, BattleReader(ByteArrayInputStream(raw)))
        assertTrue(resumed.hint.contains("动物"))
        assertArrayEquals(raw, resumed.bytes())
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

    @Test fun bridgesAreOutsideBothHitRegionsOnPhonesAndTablets() {
        for ((width, height) in listOf(400 to 144, 479 to 153, 609 to 241, 999 to 610, 2047 to 1339)) {
            val grid = ChessGrid(Size(width.toFloat(), height.toFloat()))
            val bounds = (0..11).map(grid::bounds)
            fun at(x: Int, y: Int) = bounds.indices.filter { i ->
                val r = bounds[i]
                x in r.left until r.right && y in r.top until r.bottom
            }
            for (row in 0..2) {
                val center = (row * 2 + 1) * height / 6
                val left = chessIndex(row, 1)
                val right = chessIndex(row, 2)
                val water = bounds[left].right until bounds[right].left
                assertTrue(width / 2 in water)
                assertTrue(water.all { at(it, center).isEmpty() })
                assertEquals(listOf(left), at(water.first - 1, center))
                assertEquals(listOf(right), at(water.last + 1, center))
                for (col in 0..3) {
                    val slot = chessIndex(row, col)
                    val cell = bounds[slot]
                    assertTrue(cell.width >= 48 && cell.height >= 48)
                    assertEquals(listOf(slot), at(grid.at(slot).x.toInt(), center))
                }
            }
        }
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

    @Test fun fullArmyDistinguishesAMissingSlotFromCoinsAndShowsTheOfferedRank() {
        val game = ChessGame(1, 17)
        repeat(2) { game.earn() }
        for ((slot, shelf) in listOf(0, 0, 1).withIndex()) {
            game.select(shelf)
            game.tap(slot)
        }
        assertEquals(game.capacity, game.deployed)
        assertEquals(0, game.coins)
        game.select(1)
        assertEquals(SQUIRREL, game.selected)
        assertFalse(game.hint.contains("答题"))
        assertTrue(game.hint.contains("满员"))
        assertTrue(game.hint.contains(BEAR.label))
        val party = game.party
        repeat(4) { game.tap(3) }
        val restored = copy(game)
        assertEquals(party, restored.party)
        assertEquals(game.hint, restored.hint)
        assertEquals(0, restored.coins)
        restored.select(0)
        val offer = restored.offer(BEAR)
        assertEquals(ChessPiece(BEAR, 2), offer)
        assertTrue(restored.hint.contains("答题"))
        restored.earn()
        assertEquals(listOf(0, 1), restored.party.indices.filter(restored::canPlace))
        restored.tap(1)
        assertEquals(offer, restored.party[1])
        assertEquals(1, restored.coins)
        assertEquals(2, restored.deployed)
    }

    @Test fun oneCoinAfterPromotionDoesNotOfferAnotherPurchaseOrQuestionAtQuota() {
        val game = ChessGame(1, 17)
        repeat(3) { game.earn() }
        for ((slot, shelf) in listOf(0, 0, 1, 0).withIndex()) {
            game.select(shelf)
            game.tap(if (slot == 3) 1 else slot)
        }
        assertEquals(2, game.deployed)
        assertEquals(1, game.coins)
        assertTrue(game.ready)
        assertNull(game.reward)
        game.tap(1)
        assertTrue(game.cancel())
        for (action in listOf(-1, 0, 1, 2)) {
            if (action < 0) game.tap(4) else game.select(action)
            assertTrue(game.hint, game.hint.contains("出战"))
            assertFalse(game.hint, listOf("便宜", "招募", "答题", "上阵").any { it in game.hint })
            assertEquals(game.hint, copy(game).hint)
            game.cancel()
        }
        assertTrue(game.hint.contains("出战"))
        assertFalse(game.hint.contains("招募"))
    }

    @Test fun aFullPartyOfThreeDifferentAnimalsCannotPromoteAfterTheLastRefresh() {
        val game = ChessGame(1, 17)
        repeat(3) { game.earn() }
        for (slot in 0..2) {
            game.select(slot)
            game.tap(slot)
        }
        assertEquals(2, game.coins)
        repeat(2) { game.refresh() }
        assertEquals(0, game.coins)
        assertNull(game.reward)
        assertTrue(game.ready)
        assertTrue(game.hint.contains("出战"))
        assertFalse(game.hint.contains("升星"))
        game.tap(4)
        assertFalse(game.hint.contains("合成"))
        game.select(0)
        game.cancel()
        assertFalse(game.hint.contains("升星"))
        assertTrue(copy(game).hint.contains("出战"))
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

    @Test fun ninePurchasesMergeIntoOneThreeStarLeaderWithoutGhostCopies() {
        val game = ChessGame(5, 16)
        val practice = TacticsPractice(game, 16)
        var bought = 0
        var lastTarget = -1
        repeat(3) {
            if (game.choosing) game.equip(game.prizes.first())
            repeat(ChessGame.QUOTA) { practice.solve() }
            while (bought < 9 && game.coins >= BEAR.cost) {
                if (BEAR !in game.shelves) {
                    if (game.coins < BEAR.cost + game.rollCost) break
                    assertTrue(game.canRefresh)
                    game.refresh()
                    assertTrue(BEAR in game.shelves)
                }
                game.select(game.shelves.indexOf(BEAR))
                lastTarget = listOf(3, 1, 5, 2, 0, 4).first { game.canPlace(it) }
                game.tap(lastTarget)
                bought++
                assertEquals(bought % 3, game.matches(BEAR).size)
                assertEquals((bought / 3) % 3, game.matches(BEAR, 2).size)
                if (bought == 3) break
            }
            if (bought == 9) {
                assertEquals(1, game.deployed)
                assertEquals(ChessPiece(BEAR, 3), game.party[lastTarget])
                assertEquals(3, copy(game).rank(BEAR))
                return
            }
            game.deploy()
            assertTrue(game.running)
            game.finishWave()
        }
        fail("Insufficient chances to recruit a three-star bear")
    }

    @Test fun aSingleRescueKeepsTheArmyAndRestartsTheAnswerBudgetForThatWave() {
        val game = ChessGame(2, 33)
        game.earn()
        game.select(1)
        game.tap(3)
        val original = game.party
        val wave = game.enemy
        game.deploy()
        game.finishWave()
        assertTrue(game.rescued)
        assertEquals(original, game.party)
        assertEquals(wave, game.enemy)
        assertEquals(0, game.earned)
        val rescued = copy(game)
        rescued.deploy()
        assertFalse(rescued.running)
        rescued.earn()
        rescued.deploy()
        rescued.finishWave()
        assertEquals(OrbitResult.LOST, rescued.result)
        assertEquals(1, rescued.wave)
        assertEquals("本局结束", rescued.idleLabel)
        assertFalse(rescued.choosing)
        assertNull(rescued.reward)
        val settled = rescued.bytes()
        rescued.earn()
        rescued.deploy()
        rescued.refresh()
        rescued.advance()
        assertArrayEquals(settled, rescued.bytes())
    }

    @Test fun partialDefeatExplainsThatBothPartiesRestartAtFullHealth() {
        val game = ChessGame(2, 2)
        game.earn()
        game.select(0)
        game.tap(5)
        game.deploy()
        val first = checkNotNull(game.fight)
        assertEquals(1, first.outstanding)
        game.finishWave()
        assertTrue(game.hint.contains("双方回满"))
        assertFalse(game.hint.contains("还差"))
        val saved = copy(game)
        saved.earn()
        saved.deploy()
        assertArrayEquals(first.health, checkNotNull(saved.fight).rounds.first().before)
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
        assertTrue(replay.hint.contains("守住第 1 轮"))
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

    @Test fun fullHealthAndOverlappingHealsCannotShieldTheNextHit() {
        val fight = arena(mapOf(0 to DEER, 1 to BEAR, 2 to DEER), mapOf(1 to SQUIRREL),
            ChessGround.BROOK, setOf(ChessCharm.DEW))
        val first = fight.rounds.first()
        assertTrue(first.strikes.none { it.healing })
        assertEquals(fight.health[1] - 8, first.after[1])
        // Two healers, the brook and the flask all see the same 8 HP deficit.
        // The squirrel's two new hits (12-4 and 6-4) must still land.
        val second = fight.rounds[1]
        assertEquals(8, second.strikes.filter { it.healing && it.to == 1 }.sumOf { it.amount })
        assertEquals(fight.health[1] - 10, second.after[1])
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

    @Test fun eclipseBlocksOnlyHealingAndReplacesUnusablePendingRewardsInOldSaves() {
        val team = listOf(ChessPiece(SEAL), ChessPiece(CRAB), ChessPiece(DEER), ChessPiece(BEAR))
        assertEquals(setOf(ChessClan.GROVE, ChessClan.TIDE), chessBonds(team))
        assertEquals(setOf(ChessClan.GROVE), chessBonds(team, ChessGround.ECLIPSE))
        assertEquals(setOf(DEER, BAT), ChessBeast.entries.filter { it.healingBlocked(ChessGround.ECLIPSE) }.toSet())
        val oldOptions = listOf(ChessCharm.DEW, ChessCharm.SABRE)
        assertEquals(oldOptions, ChessGame(1, 1).usablePrizes(oldOptions))
        for (stage in listOf(10, 16)) {
            val data = ByteArrayOutputStream()
            with(BattleWriter(data)) {
                writeInt(1)
                writeInt(stage)
                writeLong(77)
                writeInt(2)
                writeInt(0)
                writeInt(1)
                writeBoolean(false)
                items(team + listOf(null, null)) { p -> optional(p) { enum(it.beast); writeInt(it.stars) } }
                items(listOf(SEAL, CRAB, DEER)) { enum(it) }
                writeInt(-1)
                writeInt(-1)
                items(emptyList<ChessCharm>()) { enum(it) }
                items(oldOptions) { enum(it) }
                writeBoolean(false)
                writeUTF("")
                writeUTF("")
                writeBoolean(false)
                writeInt(0)
                writeBoolean(false)
                enum(OrbitResult.PLAYING)
            }
            val game = ChessGame.load(stage, BattleReader(ByteArrayInputStream(data.toByteArray())))
            assertEquals(2, game.prizes.distinct().size)
            assertEquals(ChessCharm.SABRE, game.prizes.last())
            assertFalse(ChessCharm.DEW in game.prizes)
            assertTrue(game.tideBlocked)
            assertEquals(setOf(ChessClan.GROVE), game.bonds)
            game.equip(ChessCharm.DEW)
            assertTrue(game.choosing)
            copy(game).apply {
                equip(prizes.first())
                earn()
                deploy()
                assertTrue(checkNotNull(fight).rounds.none { turn -> turn.strikes.any { it.healing } })
            }
        }
    }

    @Test fun everyRouteCanBeClearedUsingOnlyPublicPlayerActions() {
        assertEquals(20, ChessWorld.stages.size)
        assertEquals(2, ChessWorld.stages.count { it.bonus })
        for (stage in 1..ChessWorld.stages.size) {
            val outcomes = (1L..16L).map { seed -> play(stage, seed) }
            val wins = outcomes.count { it.first.result == OrbitResult.WON }
            for ((game, _) in outcomes) {
                assertTrue(game.wave in 1..game.route.waves.size)
                if (game.result == OrbitResult.WON) assertEquals(game.route.waves.size, game.wave)
                assertEquals("本局结束", game.idleLabel)
                assertFalse(game.choosing)
                assertNull(game.reward)
            }
            println("chess stage $stage: $wins/16 clear, " +
                "${outcomes.count { it.first.rescued }} used shield, answers=${outcomes.sumOf { it.second } / 16.0}")
            assertTrue("No public path for stage $stage", wins > 0)
        }
    }

    /** Modest shop policy with no look-ahead or injected combat state. Every change
     * uses the same action guards and the same answer budget as a child playing. */
    private fun play(stage: Int, seed: Long): Pair<ChessGame, Int> {
        val game = ChessGame(stage, seed)
        val practice = TacticsPractice(game, seed)
        var attempts = 0
        while (game.result == OrbitResult.PLAYING && attempts++ < 12) {
            if (game.choosing) {
                if (game.ground == ChessGround.ECLIPSE) assertFalse(ChessCharm.DEW in game.prizes)
                val priorities = listOf(ChessCharm.SABRE, ChessCharm.APRON, ChessCharm.BUCKLER, ChessCharm.LANCE)
                game.equip(priorities.firstOrNull { it in game.prizes } ?: game.prizes.first())
            }
            val budget = if (seed % 2 == 0L) 3 else 2
            repeat(budget) { index ->
                val balance = game.coins
                practice.solve()
                assertEquals(balance + 3, game.coins)
                assertEquals(index + 1, game.earned)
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
        return game to practice.answered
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
