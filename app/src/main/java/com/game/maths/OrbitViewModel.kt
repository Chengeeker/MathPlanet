package com.game.maths

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class OrbitSheet {
    NONE, HELP, PAUSE, RESTART, SWITCH, RESULT, QUESTION, NO_MATH, BAD_SAVE, WRITE_FAILED
}

internal class OrbitViewModel(app: Application) : AndroidViewModel(app) {
    private val developer = BuildConfig.UNLOCK_DEFENSE_CAMPAIGN
    val controller = OrbitController(viewModelScope, OrbitArchive(app.filesDir, developer),
        developer, SystemClock::elapsedRealtime) { TrainingHistory.add(app, it) }
}

/** The controller has a single owner. Game changes and snapshots run on the UI
 * thread, and only the completed byte arrays enter the background storage queue. */
internal class OrbitController(
    private val scope: CoroutineScope, private val archive: OrbitArchive,
    private val developer: Boolean, private val now: () -> Long,
    private val record: (TrainingRecord) -> Unit
) {
    var books by mutableStateOf<Map<OrbitKind, OrbitBook>>(emptyMap())
        private set
    var loaded by mutableStateOf(false)
        private set
    var kind by mutableStateOf<OrbitKind?>(null)
        private set
    val book get() = kind?.let(books::get)
    var stage by mutableIntStateOf(1)
        private set
    var session by mutableStateOf<OrbitSession?>(null)
        private set
    var sheet by mutableStateOf(OrbitSheet.NONE)
        private set
    var revision by mutableIntStateOf(0)
        private set
    var foreground by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    private var pendingWrite: Job? = null
    private var lastWrite = 0L
    private var afterRetry: (() -> Unit)? = null
    private var resultSaved = false
    private var lastRequested = 0L
    private val live get() = foreground && !saving && sheet == OrbitSheet.NONE &&
        session?.game?.result == OrbitResult.PLAYING

    init { reload() }

    fun reload() {
        if (session != null) return
        loaded = false
        scope.launch {
            books = withContext(Dispatchers.IO) {
                buildMap {
                    for (k in OrbitKind.entries) {
                        runCatching { archive.read(k) }.getOrNull()?.let { put(k, it) }
                    }
                }
            }
            stage = book?.focus ?: 1
            loaded = true
        }
    }

    fun select(world: OrbitKind) {
        if (!loaded || kind != null) return
        kind = world
        stage = book?.focus ?: 1
    }

    fun freshMap() {
        val world = kind ?: return
        if (!loaded || book != null || session != null) return
        // Do not overwrite anything until the player starts a game on the new map.
        books = books + (world to OrbitBook(world))
        stage = 1
    }

    fun preview(id: Int) {
        val selected = book ?: return
        if (session == null && id in 1..selected.stages.size && sheet == OrbitSheet.NONE) stage = id
    }

    fun play(expectedStage: Int = stage) {
        val selected = book ?: return
        if (stage != expectedStage || session != null || saving || sheet != OrbitSheet.NONE ||
            !selected.canStart(stage, developer)) return
        when {
            stage in selected.saves -> {
                val saved = runCatching { selected.resume(stage) }.getOrNull()
                if (saved == null) sheet = OrbitSheet.BAD_SAVE else enter(saved)
            }
            selected.displacedBy(stage) != null -> sheet = OrbitSheet.SWITCH
            else -> start(stage)
        }
    }

    private fun start(id: Int) {
        val current = book ?: return
        if (!current.canStart(id, developer)) return
        val newGame = current.kind.world.start(id, kotlin.random.Random.nextLong(), current.profile)
        stage = id
        enter(OrbitSession(newGame))
        save()
    }

    private fun enter(run: OrbitSession) {
        pendingWrite?.cancel()
        pendingWrite = null
        resultSaved = false
        session = run
        // A result save retry can finish after the player has left the app.
        sheet = if (foreground) OrbitSheet.NONE else OrbitSheet.PAUSE
        lastWrite = now()
        revision++
    }

    fun confirmStart() {
        if (sheet in listOf(OrbitSheet.RESTART, OrbitSheet.SWITCH, OrbitSheet.BAD_SAVE) && !saving) {
            start(stage)
        }
    }

    fun help() {
        if (!saving && (sheet == OrbitSheet.NONE || sheet == OrbitSheet.PAUSE)) sheet = OrbitSheet.HELP
    }

    fun pause() {
        if (live) {
            sheet = OrbitSheet.PAUSE
            save()
        }
    }

    fun restart() {
        if (sheet == OrbitSheet.PAUSE && !saving) sheet = OrbitSheet.RESTART
    }

    // The result sheet can also be reached via "stay" after a failed write.
    // Keep the completed run until its win, profile and removed checkpoint are durable.
    private fun leaveResult(action: () -> Unit) {
        if (sheet != OrbitSheet.RESULT || saving) return
        if (resultSaved) action() else save(manual = true, onSaved = action)
    }

    fun afterResult(again: Boolean) = leaveResult {
        if (!again && session?.game?.result != OrbitResult.WON) return@leaveResult
        val next = if (again) stage else book?.next(stage, developer)
        if (next == null) toMap()
        else if (!again && book?.saves?.containsKey(next) == true) {
            // Replaying a cleared stage must not replace a later unfinished board.
            toMap()
            stage = next
            play()
        } else start(next)
    }

    fun back(exit: () -> Unit) {
        if (saving) return
        val run = session
        when (sheet) {
            OrbitSheet.HELP -> sheet = if (run != null) OrbitSheet.PAUSE else OrbitSheet.NONE
            OrbitSheet.PAUSE, OrbitSheet.SWITCH, OrbitSheet.BAD_SAVE -> sheet = OrbitSheet.NONE
            OrbitSheet.RESTART, OrbitSheet.NO_MATH -> sheet = OrbitSheet.PAUSE
            OrbitSheet.RESULT -> leaveResult(::toMap)
            OrbitSheet.WRITE_FAILED -> Unit
            OrbitSheet.QUESTION -> {
                run?.defer(now())
                sheet = OrbitSheet.NONE
                saveSoon()
            }
            OrbitSheet.NONE -> if (run != null) {
                if (run.game.cancel()) refresh() else pause()
            } else {
                kind = null
                exit()
            }
        }
    }

    fun foreground(active: Boolean) {
        foreground = active
        if (!active && session != null && !saving) {
            if (sheet == OrbitSheet.QUESTION) {
                session?.defer(now())
                sheet = OrbitSheet.PAUSE
            } else if (sheet == OrbitSheet.NONE) sheet = OrbitSheet.PAUSE
            if (sheet != OrbitSheet.WRITE_FAILED && !resultSaved) save(manual = sheet == OrbitSheet.RESULT)
        }
    }

    fun change(run: OrbitSession, action: () -> Unit) {
        if (!live || session !== run) return
        action()
        refresh()
    }

    fun tick(run: OrbitSession, count: Int) {
        if (!live || run !== session || !run.game.running) return
        repeat(count) {
            if (run.game.running && run.game.result == OrbitResult.PLAYING) run.game.advance()
        }
        if (!run.game.running || run.game.result != OrbitResult.PLAYING) refresh()
        else {
            revision++
            if (now() - lastWrite >= 4000) save()
        }
    }

    private fun refresh() {
        revision++
        if (session?.game?.result != OrbitResult.PLAYING) {
            sheet = OrbitSheet.RESULT
            save(manual = true)
        } else saveSoon()
    }

    fun ask(run: OrbitSession, settings: GameSettings) {
        if (!live || session !== run || run.game.reward == null) return
        sheet = if (run.open(settings, now())) OrbitSheet.QUESTION else OrbitSheet.NO_MATH
        saveSoon()
    }

    fun key(prompt: OrbitPrompt, key: String) {
        if (sheet != OrbitSheet.QUESTION || session?.pending !== prompt || !foreground) return
        prompt.draft = when (key) {
            "清空" -> ""
            "⌫" -> prompt.draft.dropLast(1)
            else -> (prompt.draft + key).take(AnswerExpression.MAX_LENGTH)
        }
        revision++
        saveSoon()
    }

    fun answer(prompt: OrbitPrompt, value: Double): AttemptOutcome {
        val run = session ?: return AttemptOutcome.IGNORED
        if (!foreground || sheet != OrbitSheet.QUESTION) return AttemptOutcome.IGNORED
        val outcome = run.answer(prompt, value, now())
        if (outcome == AttemptOutcome.IGNORED) return outcome
        if (outcome != AttemptOutcome.RETRY) {
            val first = outcome == AttemptOutcome.CORRECT
            if (!developer && !run.game.sharedPractice) record(TrainingRecord(
                requireNotNull(kind).title, prompt.problem.expression,
                RoundProblemPlanner.learningKey(prompt.problem), first, first, prompt.elapsed
            ))
            sheet = OrbitSheet.NONE
        }
        refresh()
        return outcome
    }

    private fun capture(): OrbitBook? {
        val current = book ?: return null
        val updated = current.capture(session ?: return null, now())
        books = books + (updated.kind to updated)
        return updated
    }

    /** Throttle writes during keypad/board bursts. A background, win or manual save
     * always flushes the latest frame synchronously into an immutable byte array. */
    private fun saveSoon() {
        if (pendingWrite?.isActive == true || saving) return
        pendingWrite = scope.launch {
            delay(240)
            pendingWrite = null
            save()
        }
    }

    fun leave() {
        if (sheet == OrbitSheet.PAUSE && !saving) save(manual = true, onSaved = ::toMap)
    }

    private fun toMap() {
        session = null
        sheet = OrbitSheet.NONE
    }

    fun retrySave() {
        if (sheet == OrbitSheet.WRITE_FAILED && !saving) {
            sheet = if (session?.game?.result == OrbitResult.PLAYING) OrbitSheet.PAUSE else OrbitSheet.RESULT
            save(manual = true, onSaved = afterRetry)
        }
    }

    fun stay() {
        if (sheet == OrbitSheet.WRITE_FAILED && !saving) {
            afterRetry = null
            sheet = if (session?.game?.result == OrbitResult.PLAYING) OrbitSheet.PAUSE else OrbitSheet.RESULT
        }
    }

    private fun save(manual: Boolean = false, onSaved: (() -> Unit)? = null) {
        val run = session ?: return
        val finished = run.game.result != OrbitResult.PLAYING
        pendingWrite?.cancel()
        pendingWrite = null
        lastWrite = now()
        val request = ++lastRequested
        fun failed() {
            run.defer(now())
            afterRetry = onSaved
            sheet = OrbitSheet.WRITE_FAILED
        }
        val write = try {
            archive.write(capture() ?: return, automatic = !manual)
        } catch (_: Exception) {
            failed()
            return
        }
        if (manual) saving = true
        scope.launch {
            val result = write.await()
            if (manual) saving = false
            if (session !== run || request != lastRequested) return@launch
            if (result.isFailure) failed()
            else {
                resultSaved = finished
                afterRetry = null
                onSaved?.invoke()
            }
        }
    }
}
