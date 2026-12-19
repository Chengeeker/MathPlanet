package com.game.maths

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OrbitSessionTest {
    @get:Rule val folder = TemporaryFolder()

    private class Bank(override val stage: Int = 1) : OrbitGame {
        override var result = OrbitResult.PLAYING
        override val status = "整备"
        var coins = 0
        override val reward get() = if (coins < 1000) "答题 +1 币" else null
        override fun earn() { coins++ }
        override val summary = ""
        override var score = 12
        override fun save(out: BattleWriter) { out.writeInt(coins) }
    }

    @Test fun wrongAnswersDeferralsStaleTapsAndTimeAwayCannotPayOrExtendPracticeTime() {
        val game = Bank()
        val run = OrbitSession(game, BattleRandom(33))
        val settings = GameSettings()
        assertTrue(run.open(settings, 100))
        val first = run.pending!!
        val answer = first.problem.answer.toDouble()
        assertFalse(run.open(settings, 200))
        assertEquals(AttemptOutcome.RETRY, run.answer(first, answer + 1, 220))
        assertEquals(0, game.coins)
        first.draft = "1+2"
        run.defer(500)
        assertEquals(AttemptOutcome.IGNORED, run.answer(first, answer, 3000))
        assertTrue(run.open(settings.copy(voiceEnabled = false), 4000))
        assertSame(first, run.pending)
        assertEquals("1+2", run.pending!!.draft)
        assertEquals(AttemptOutcome.CORRECT_AFTER_RETRY, run.answer(first, answer, 4600))
        assertEquals(1000L, first.elapsed)
        assertEquals(1, game.coins)
        assertEquals(1, run.answered)
        assertEquals(0, run.firstTry)
        assertEquals(AttemptOutcome.IGNORED, run.answer(first, answer, 4700))
        assertTrue(run.open(settings, 5000))
        assertEquals(AttemptOutcome.IGNORED, run.answer(first, answer, 5100))
        assertEquals(1, game.coins)
        val next = run.pending!!
        assertEquals(AttemptOutcome.IGNORED, run.answer(next, Double.NaN, 5500))
        assertEquals(0, next.mistakes)
        assertEquals(AttemptOutcome.CORRECT, run.answer(next, next.problem.answer.toDouble(), 6000))
        assertEquals(1, run.firstTry)
        assertEquals(2, game.coins)
    }

    @Test fun changingScopeReplacesAnOldDraftAndImpossibleSettingsDoNotInventQuestions() {
        val game = Bank()
        val run = OrbitSession(game, BattleRandom(73))
        assertTrue(run.open(GameSettings(), 1))
        run.pending!!.draft = "87"
        run.defer(2)
        val s = GameSettings(maxNumber = 5, operations = setOf(Operation.MULTIPLY))
        assertTrue(run.open(s, 3))
        assertEquals("", run.pending!!.draft)
        assertEquals(Operation.MULTIPLY, run.pending!!.problem.steps.single().operator)
        run.defer(4)
        assertFalse(run.open(GameSettings(maxNumber = 3, terms = 5, operations = setOf(Operation.ADD)), 5))
        assertNull(run.pending)
        assertFalse(run.asking)
        game.coins = 1000
        assertFalse(run.open(s, 6))
        game.coins = 0
        game.result = OrbitResult.WON
        assertFalse(run.open(s, 7))
    }

    @Test fun everyOperatorIsPlayableAndRecordedQuestionsCanBeReplayed() {
        for (terms in 2..5) {
            val run = OrbitSession(Bank(), BattleRandom(terms.toLong()))
            val settings = GameSettings(maxNumber = 50, terms = terms,
                operations = Operation.entries.toSet(), roundLength = 12)
            val used = mutableListOf<Operation>()
            repeat(12) {
                assertTrue(run.open(settings, 0))
                val q = run.pending!!.problem
                used += q.steps.first().operator
                assertEquals(terms - 1, q.steps.size)
                assertEquals(4, q.choices.distinct().size)
                assertTrue(q.choices.all { it in 0..50 })
                assertTrue(q.steps.all { it.operand in 0..50 })
                val key = RoundProblemPlanner.learningKey(q)
                val review = parseRecordedQuestion(key)!!
                assertEquals(key, review.learningKey)
                assertEquals(q.answer, review.answer)
                assertEquals(AttemptOutcome.CORRECT, run.answer(run.pending!!, q.answer.toDouble(), 8))
            }
            assertTrue(Operation.entries.all { op -> used.count { it == op } == 3 })
        }
        val records = OrbitKind.entries.map { TrainingRecord(it.title, "2 × 3 = ?", "MULTIPLY:2:3", false, false, 31) }
        assertEquals(records, TrainingHistory.currentGameRecords(records))
        assertEquals("2 × 3 = ?", parseRecordedQuestion(records.first().key)!!.expression)
    }

    @Test fun menusCoverThePublishedCampaignsAndChallengesWithoutAmbiguousStages() {
        val expected = mapOf(
            OrbitKind.CHESS to (18 to 2), OrbitKind.PET to (24 to 1),
            OrbitKind.TRIBE to (20 to 1), OrbitKind.SIEGE to (18 to 2),
            OrbitKind.ESTATE to (16 to 2), OrbitKind.BEACON to (20 to 2)
        )
        assertEquals(OrbitKind.entries.toSet(), expected.keys)
        expected.forEach { (kind, count) ->
            val book = OrbitBook(kind)
            val labels = book.stages.map { it.name }
            assertEquals(kind.title, count.first, book.campaign.size)
            assertEquals(kind.title, count.second, book.stages.count { it.bonus })
            assertEquals(kind.title, labels.size, labels.distinct().size)
            assertTrue(book.stages.first().bonus.not())
        }
    }

    @Test fun ordinaryPlayersUnlockInOrderAndReplaysNeverEraseTheBestScore() {
        OrbitKind.entries.forEach { kind ->
            var book = OrbitBook(kind)
            assertTrue(book.canStart(1, false))
            assertFalse(book.canStart(2, false))
            assertTrue(book.canStart(2, true))
            assertFalse(book.canStart(0, true))
            assertFalse(book.canStart(book.stages.size + 1, true))
            assertTrue(book.stages.any { it.bonus })
            book.stages.forEachIndexed { i, stage ->
                if (stage.bonus) assertTrue(book.canStart(i + 1, false))
                assertTrue(stage.name.isNotBlank() && stage.region.isNotBlank() && stage.goal.isNotBlank())
            }
            val game = Bank()
            game.result = OrbitResult.LOST
            book = book.capture(OrbitSession(game), 0)
            assertFalse(book.canStart(2, false))
            game.result = OrbitResult.WON
            book = book.capture(OrbitSession(game), 0)
            assertEquals(2, book.next(1, false))
            assertEquals(2, book.focus)
            assertEquals(1, book.completed)
            game.score = 3
            val replay = book.capture(OrbitSession(game), 0)
            assertEquals(12, replay.best.getValue(1).score)
            assertTrue(replay.saves.isEmpty())
        }
    }

    @Test fun everyWorldAndEveryStageOpensAndRoundTripsThroughTheActualCheckpointFormat() {
        for (kind in OrbitKind.entries) {
            val world = kind.world
            assertTrue(world.instructions.isNotEmpty())
            var book = OrbitBook(kind)
            for (stage in 1..world.stages.size) {
                val game = world.start(stage, 651L + stage, book.profile)
                val run = OrbitSession(game, BattleRandom(193))
                assertEquals(OrbitResult.PLAYING, game.result)
                if (game.reward != null) {
                    assertTrue(run.open(GameSettings(), 100))
                    val q = run.pending!!
                    assertEquals(AttemptOutcome.RETRY, run.answer(q, q.problem.answer + 1.0, 140))
                    q.draft = "7×2"
                }
                val before = game.status
                if (stage > 1) {
                    if (kind.sharedCampaign) assertEquals(stage - 1, book.displacedBy(stage))
                    else assertNull(book.displacedBy(stage))
                }
                book = OrbitBook.decode(kind, book.capture(run, 200).encode())
                assertEquals(if (kind.sharedCampaign) 1 else stage, book.saves.size)
                assertEquals(stage, book.focus)
                val restored = book.resume(stage)
                assertFalse(restored.asking)
                assertEquals("$kind $stage", before, restored.game.status)
                assertEquals(game.reward, restored.game.reward)
                assertEquals(game.profile(), restored.game.profile())
                if (run.asking) {
                    assertTrue(restored.open(GameSettings(), 5000))
                    val q = restored.pending!!
                    assertEquals(run.pending!!.problem, q.problem)
                    assertEquals("7×2", q.draft)
                    assertEquals(1, q.mistakes)
                    assertEquals(100L, q.elapsed)
                    assertEquals(AttemptOutcome.CORRECT_AFTER_RETRY, restored.answer(q, q.problem.answer.toDouble(), 5050))
                    assertEquals(150L, q.elapsed)
                }
            }
            book.saves.keys.forEach { stage -> assertEquals(stage, book.resume(stage).game.stage) }
        }
    }

    @Test fun rejectsCorruptionAndWrongGameBeforeReadingTheBoard() {
        val kind = OrbitKind.PET
        val bytes = OrbitBook(kind).capture(OrbitSession(kind.world.start(1, 34, "")), 0).encode()
        assertTrue(runCatching { OrbitBook.decode(OrbitKind.ESTATE, bytes) }.isFailure)
        assertTrue(runCatching { OrbitBook.decode(kind, bytes.copyOf(6)) }.isFailure)
        bytes[bytes.size / 2] = (bytes[bytes.size / 2].toInt() xor 4).toByte()
        assertTrue(runCatching { OrbitBook.decode(kind, bytes) }.isFailure)
    }

    @Test fun fallbackAfterTornSaveAndDeveloperIsolation() = runBlocking {
        val dir = folder.newFolder()
        val regular = OrbitArchive(dir, false)
        val lab = OrbitArchive(dir, true)
        val kind = OrbitKind.ESTATE
        val run = OrbitSession(kind.world.start(1, 123L, ""))
        var book = OrbitBook(kind).capture(run, 0)
        regular.write(book, true).await().getOrThrow()
        book = book.capture(run, 0)
        regular.write(book, false).await().getOrThrow()
        assertEquals(2L, regular.read(kind).generation)
        assertEquals(0L, lab.read(kind).generation)
        dir.resolve("orbit/ESTATE_0.sav").writeBytes(byteArrayOf(42))
        assertEquals(1L, regular.read(kind).generation)
        assertTrue(regular.read(kind).recovered)
        dir.resolve("orbit/ESTATE_1.sav").writeBytes(byteArrayOf(42))
        assertTrue(runCatching { regular.read(kind) }.isFailure)
    }

    @Test fun rapidAutosavesFollowedByAManualExitLeaveTheNewestBoardReadable() = runBlocking {
        val archive = OrbitArchive(folder.newFolder(), developer = false)
        val kind = OrbitKind.CHESS
        var book = OrbitBook(kind)
        val run = OrbitSession(kind.world.start(1, 521L, ""))
        assertTrue(run.open(GameSettings(), 0L))
        val pending = checkNotNull(run.pending)
        repeat(40) {
            pending.draft = it.toString()
            book = book.capture(run, it.toLong())
            archive.write(book, automatic = true)
        }
        pending.draft = "8×3+1"
        run.defer(45L)
        book = book.capture(run, 500L)
        archive.write(book, automatic = false).await().getOrThrow()
        val disk = archive.read(kind)
        val draft = checkNotNull(disk.resume(1).pending)
        assertEquals(41L, disk.generation)
        assertEquals(pending, draft)
        assertEquals(45L, draft.elapsed)
    }
}
