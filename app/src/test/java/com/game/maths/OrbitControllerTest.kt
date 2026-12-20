package com.game.maths

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Exercise the same navigation and mutation boundaries as the Compose boards. */
class OrbitControllerTest {
    @get:Rule val folder = TemporaryFolder()
    private val reports = mutableListOf<TrainingRecord>()
    private var time = 100L

    private suspend fun CoroutineScope.load(dir: File, lab: Boolean = false): OrbitController {
        val controller = OrbitController(this, OrbitArchive(dir, lab), lab, { time }) { reports += it }
        withTimeout(10000L) { while (!controller.loaded) delay(2L) }
        controller.foreground(true)
        return controller
    }

    private suspend fun OrbitController.waitForDisk() {
        withTimeout(10000L) { while (saving) delay(2L) }
    }

    private fun OrbitController.solve() {
        val run = checkNotNull(session)
        ask(run, GameSettings())
        val q = checkNotNull(run.pending)
        time += 100
        assertEquals(AttemptOutcome.CORRECT, answer(q, q.problem.answer.toDouble()))
    }

    private fun OrbitController.closeLayer() = back { error("unexpected exit") }

    @Test fun oldStageButtonsAndInvalidDraftsCannotSpendOrStartAnotherBoard() = runBlocking {
        val c = load(folder.newFolder(), lab = true)
        for (world in OrbitKind.entries) {
            c.select(world)
            c.preview(2)
            c.play(expectedStage = 1)
            assertNull(c.session)
            assertEquals(OrbitSheet.NONE, c.sheet)
            c.preview(1)
            c.play(expectedStage = 1)
            val run = checkNotNull(c.session)
            c.ask(run, GameSettings(answerMode = AnswerMode.NUMERIC_INPUT))
            val q = checkNotNull(run.pending)
            for (key in listOf("1", "÷", "0")) c.key(q, key)
            assertNotNull(orbitDraftHint(q.draft))
            assertNull(AnswerExpression.evaluate(q.draft))
            c.closeLayer()
            c.pause()
            c.leave()
            c.waitForDisk()
            val restored = c.book!!.resume(1)
            assertEquals("1÷0", restored.pending!!.draft)
            assertEquals(0, restored.pending!!.mistakes)
            assertEquals(0, restored.answered)
            c.back { }
        }
        assertTrue(reports.isEmpty())
    }

    @Test fun allMapBackActionsReturnDirectlyToTheSharedSelection() = runBlocking {
        val c = load(folder.newFolder())
        var exits = 0
        OrbitKind.entries.forEachIndexed { i, kind ->
            c.select(kind)
            assertEquals(kind, c.book?.kind)
            c.preview(2)
            c.foreground(false)
            c.foreground(true)
            c.select(kind) // returning after adjusting questions keeps the selected stage
            assertEquals(2, c.stage)
            c.help()
            c.closeLayer()
            assertEquals(OrbitSheet.NONE, c.sheet)
            c.back { exits++ }
            assertEquals(i + 1, exits)
            assertNull(c.kind)
        }
    }

    @Test fun modalBackSelectionBackgroundAndLateInputAreIsolated() = runBlocking {
        val dir = folder.newFolder()
        val c = load(dir)
        c.select(OrbitKind.CHESS)
        c.preview(2)
        c.play()
        assertNull(c.session)
        c.preview(1)
        c.play()
        val run = c.session!!
        val g = run.game as ChessGame
        c.change(run) { g.select(0) }
        c.ask(run, GameSettings())
        c.change(run) { error("Tap crossed into the board while answering") }
        val q = run.pending!!
        c.key(q, "2")
        c.foreground(false)
        assertEquals(OrbitSheet.PAUSE, c.sheet)
        assertEquals(AttemptOutcome.IGNORED, c.answer(q, q.problem.answer.toDouble()))
        time += 60_000
        c.foreground(true)
        c.help()
        assertEquals(OrbitSheet.HELP, c.sheet)
        c.closeLayer()
        c.restart()
        assertEquals(OrbitSheet.RESTART, c.sheet)
        c.closeLayer()
        assertSame(run, c.session)
        assertEquals(OrbitSheet.PAUSE, c.sheet)
        c.leave()
        c.closeLayer()
        c.waitForDisk()
        assertNull(c.session)
        assertEquals(OrbitKind.CHESS, c.kind)
        val next = load(dir)
        next.select(OrbitKind.CHESS)
        next.play()
        val resumed = next.session!!
        val restored = resumed.game as ChessGame
        assertEquals(0, restored.stock)
        next.ask(resumed, GameSettings())
        val same = resumed.pending!!
        assertEquals(q.problem, same.problem)
        assertEquals("2", same.draft)
        next.key(q, "7")
        assertEquals("2", same.draft)
        next.closeLayer()
        assertEquals(0, restored.coins)
        next.solve()
        assertEquals(3, restored.coins)
        assertEquals(100L, reports.single().elapsedMs)
        next.closeLayer()
        assertEquals(-1, restored.stock)
        assertEquals(OrbitSheet.NONE, next.sheet)
        next.closeLayer()
        assertEquals(OrbitSheet.PAUSE, next.sheet)
        next.restart()
        next.confirmStart()
        next.change(resumed) { error("Stale board tap charged a new game") }
        assertEquals(0, (next.session!!.game as ChessGame).coins)
    }

    @Test fun pausedCombatNeverRunsAndQuickReentryPreservesTheExactTick() = runBlocking {
        val dir = folder.newFolder()
        val c = load(dir)
        c.select(OrbitKind.CHESS)
        c.play()
        val run = c.session!!
        val g = run.game as ChessGame
        c.solve()
        c.change(run) { g.select(0); g.tap(0); g.deploy() }
        c.tick(run, 3)
        assertEquals(3, g.ticks)
        c.pause()
        c.tick(run, 25)
        assertEquals(3, g.ticks)
        c.leave()
        c.waitForDisk()
        c.play()
        val restored = c.session!!
        val restoredBoard = restored.game as ChessGame
        assertEquals(3, restoredBoard.ticks)
        c.tick(run, 2)
        assertEquals(3, restoredBoard.ticks)
        c.tick(restored, 1)
        assertEquals(4, restoredBoard.ticks)
    }

    @Test fun familyModeRewardsTheCurrentPlayerWithoutMixingPersonalReports() = runBlocking {
        val c = load(folder.newFolder())
        c.select(OrbitKind.ESTATE)
        c.preview(c.book!!.stages.indexOfFirst { it.name == "家人同屏" } + 1)
        c.play()
        val run = c.session!!
        val board = run.game as EstateGame
        c.change(run) { board.begin() }
        c.solve()
        assertEquals(1, run.answered)
        assertTrue(reports.isEmpty())
        c.pause()
        c.leave()
        c.waitForDisk()
        c.preview(1)
        c.play()
        c.solve()
        assertEquals(1, reports.size)
    }

    @Test fun stageReplacementRequiresConfirmationOnlyForSharedCampaigns() = runBlocking {
        val dir = folder.newFolder()
        val c = load(dir, true)
        c.select(OrbitKind.PET)
        c.play()
        c.solve()
        c.pause()
        c.leave()
        c.waitForDisk()
        c.preview(2)
        c.play()
        assertEquals(OrbitSheet.SWITCH, c.sheet)
        c.closeLayer()
        assertNull(c.session)
        assertEquals(setOf(1), c.book!!.saves.keys)
        c.play()
        c.confirmStart()
        assertEquals(2, c.session!!.game.stage)
        assertEquals(setOf(2), c.book!!.saves.keys)
        c.pause()
        c.leave()
        c.waitForDisk()
        var returned = false
        c.back { returned = true }
        assertTrue(returned)
        c.select(OrbitKind.ESTATE)
        repeat(2) {
            c.preview(it + 1)
            c.play()
            assertEquals(OrbitSheet.NONE, c.sheet)
            c.solve()
            c.pause()
            c.leave()
            c.waitForDisk()
        }
        assertEquals(setOf(1, 2), c.book!!.saves.keys)
        assertTrue(reports.isEmpty())
        assertTrue(load(dir).books.values.all { it.saves.isEmpty() })
    }

    private fun OrbitController.winFirstChessBoard() {
        val run = session!!
        val g = run.game as ChessGame
        repeat(3) { solve() }
        listOf(3, 2, 0).forEachIndexed { stock, space ->
            change(run) { g.select(stock); g.tap(space) }
        }
        assertEquals(3, g.deployed)
        change(run) { g.deploy() }
        tick(run, 1200)
        assertTrue(g.choosing)
        change(run) { g.equip(g.prizes.first()) }
        solve()
        change(run) { g.deploy() }
        tick(run, 1200)
        assertEquals(OrbitResult.WON, g.result)
    }

    @Test fun winningAReplayResumesTheNextBoardInsteadOfOverwritingIt() = runBlocking {
        val c = load(folder.newFolder(), lab = true)
        c.select(OrbitKind.CHESS)
        c.preview(2)
        c.play()
        c.solve()
        c.pause()
        c.leave()
        c.waitForDisk()
        c.preview(1)
        c.play()
        c.winFirstChessBoard()
        c.waitForDisk()
        assertEquals(OrbitSheet.RESULT, c.sheet)
        assertEquals(setOf(2), c.book!!.saves.keys)
        c.afterResult(again = false)
        assertEquals(2, c.stage)
        assertEquals(1, c.session!!.answered)
        val restored = c.session!!.game as ChessGame
        assertEquals(3, restored.coins)
        assertTrue(restored.rank(ChessBeast.BEAR) > 0)
    }

    /** Read behind the opening autosave in the FIFO, then obstruct only the two
     * temporary outputs. The previous valid checkpoint stays readable throughout. */
    private suspend fun blockChessWrites(dir: File, lab: Boolean = false): () -> Unit {
        assertTrue(OrbitArchive(dir, lab).read(OrbitKind.CHESS).saves.isNotEmpty())
        val root = dir.resolve(if (lab) "orbit_lab" else "orbit")
        val blocks = (0..1).map { root.resolve("CHESS_$it.tmp") }
        blocks.forEach { assertTrue(it.mkdir()) }
        return { blocks.forEach { assertTrue(it.renameTo(root.resolve(it.name + ".off"))) } }
    }

    @Test fun returningToMapAfterAFailedWinWaitsForTheDurableResult() = runBlocking {
        val dir = folder.newFolder()
        val c = load(dir)
        c.select(OrbitKind.CHESS)
        c.play()
        val run = c.session!!
        val unblock = blockChessWrites(dir)
        c.winFirstChessBoard()
        c.waitForDisk()
        assertEquals(OrbitSheet.WRITE_FAILED, c.sheet)
        c.stay()
        assertEquals(OrbitSheet.RESULT, c.sheet)
        c.closeLayer()
        c.closeLayer()
        c.afterResult(again = true)
        c.waitForDisk()
        assertSame(run, c.session)
        assertEquals(OrbitSheet.WRITE_FAILED, c.sheet)
        val previous = OrbitArchive(dir, false).read(OrbitKind.CHESS)
        assertTrue(previous.best.isEmpty())
        assertEquals(setOf(1), previous.saves.keys)
        unblock()
        c.retrySave()
        c.waitForDisk()
        assertNull(c.session)
        val recovered = load(dir).books.getValue(OrbitKind.CHESS)
        assertEquals(run.game.score, recovered.best.getValue(1).score)
        assertEquals(run.game.profile(), recovered.profile)
        assertTrue(recovered.saves.isEmpty())
        assertTrue(recovered.canStart(2, developer = false))
        assertEquals(4, reports.size)
    }

    @Test fun nextStageCannotReplaceAnUnsavedWinAndStayCancelsTheOldExit() = runBlocking {
        val dir = folder.newFolder()
        val c = load(dir)
        c.select(OrbitKind.CHESS)
        c.play()
        val run = c.session!!
        val unblock = blockChessWrites(dir)
        c.winFirstChessBoard()
        c.waitForDisk()
        c.stay()
        c.closeLayer()
        c.waitForDisk()
        c.stay()
        c.afterResult(again = false)
        c.waitForDisk()
        assertSame(run, c.session)
        assertEquals(OrbitSheet.WRITE_FAILED, c.sheet)
        unblock()
        c.retrySave()
        c.foreground(false)
        c.waitForDisk()
        c.foreground(true)
        assertEquals(OrbitSheet.PAUSE, c.sheet)
        assertEquals(2, c.session!!.game.stage)
        assertEquals(0, c.session!!.answered)
        val recovered = OrbitArchive(dir, false).read(OrbitKind.CHESS)
        assertEquals(setOf(1), recovered.best.keys)
        assertEquals(setOf(2), recovered.saves.keys)
        assertEquals(4, reports.size)
    }

    @Test fun lostBoardCannotRestartUntilItsCheckpointHasBeenRetired() = runBlocking {
        val dir = folder.newFolder()
        val c = load(dir, lab = true)
        c.select(OrbitKind.CHESS)
        c.preview(2)
        c.play()
        val run = c.session!!
        val g = run.game as ChessGame
        val unblock = blockChessWrites(dir, lab = true)
        c.solve()
        c.change(run) { g.select(1); g.tap(3); g.deploy() }
        c.tick(run, 1200)
        assertTrue(g.rescued)
        c.solve()
        c.change(run) { g.deploy() }
        c.tick(run, 1200)
        c.waitForDisk()
        assertEquals(OrbitResult.LOST, g.result)
        assertEquals(OrbitSheet.WRITE_FAILED, c.sheet)
        c.stay()
        c.afterResult(again = true)
        c.waitForDisk()
        assertSame(run, c.session)
        assertEquals(OrbitSheet.WRITE_FAILED, c.sheet)
        unblock()
        c.retrySave()
        c.waitForDisk()
        val fresh = c.session!!
        assertNotSame(run, fresh)
        assertEquals(2, fresh.game.stage)
        assertEquals(0, fresh.answered)
        assertEquals(g.profile(), fresh.game.profile())
        assertTrue(OrbitArchive(dir, true).read(OrbitKind.CHESS).best.isEmpty())
    }

    @Test fun aLossCannotAdvanceEvenWithAllStagesAccessible() = runBlocking {
        val c = load(folder.newFolder(), lab = true)
        c.select(OrbitKind.CHESS)
        c.preview(2)
        c.play()
        val run = checkNotNull(c.session)
        val game = run.game as ChessGame
        c.solve()
        c.change(run) { game.select(1); game.tap(3); game.deploy() }
        c.tick(run, 1200)
        c.solve()
        c.change(run) { game.deploy() }
        c.tick(run, 1200)
        c.waitForDisk()
        assertEquals(OrbitResult.LOST, game.result)
        c.afterResult(again = false)
        assertSame(run, c.session)
        assertEquals(2, c.stage)
        assertEquals(OrbitSheet.RESULT, c.sheet)
    }

    @Test fun errorsAreRecordedOnceAndFailedWritesKeepTheBoardOpen() = runBlocking {
        val dir = folder.newFolder()
        dir.resolve("orbit").writeText("not a directory")
        val c = load(dir)
        c.select(OrbitKind.CHESS)
        c.play()
        val run = c.session!!
        c.ask(run, GameSettings())
        val prompt = run.pending!!
        assertEquals(AttemptOutcome.RETRY, c.answer(prompt, -1.0))
        assertEquals(AttemptOutcome.CORRECT_AFTER_RETRY, c.answer(prompt, prompt.problem.answer.toDouble()))
        assertFalse(reports.single().correct)
        c.pause()
        c.leave()
        c.waitForDisk()
        assertEquals(OrbitSheet.WRITE_FAILED, c.sheet)
        assertSame(run, c.session)
        c.closeLayer()
        assertEquals(OrbitSheet.WRITE_FAILED, c.sheet)
        c.stay()
        assertEquals(OrbitSheet.PAUSE, c.sheet)
    }
}
