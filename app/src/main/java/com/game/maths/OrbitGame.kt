package com.game.maths

import androidx.compose.runtime.Composable

/**
 * Each expedition has its own map, live checkpoint and permanent discoveries.
 * The stage number is a stable, one-based index. Bonus stages are open from day one.
 */
internal data class OrbitStage(
    val name: String,
    val goal: String,
    val region: String,
    val bonus: Boolean = false
)

internal enum class OrbitResult {
    PLAYING, WON, LOST, DRAW;

    // A draw keeps the final impact, without celebrating or asking the player to retry.
    fun announce(play: (won: Boolean) -> Unit) {
        when (this) {
            WON -> play(true)
            LOST -> play(false)
            DRAW, PLAYING -> Unit
        }
    }
}

internal interface OrbitGame {
    val stage: Int
    val cues: GameCues? get() = null
    val result: OrbitResult
    /** Several people share the same board. Keep their answers out of one child's report. */
    val sharedPractice: Boolean get() = false
    /** Short, live HUD text. Keep to 14 Chinese characters at typical widths. */
    val status: String
    /** Label for the top bar math action, including the reward. Null disables it. */
    val reward: String?
    /** Explain the next non-math step while the answer button is unavailable. */
    val idleLabel: String get() = if (running) "行动中" else "暂不可答"
    /** Called exactly once per correct answer, while the game is frozen. */
    fun earn()
    /** Simulation uses fixed steps of 50 ms. Skip entirely for idle/turn-based play. */
    val running: Boolean get() = false
    /** Opening a guide or a sale confirmation freezes an existing action in place. */
    val holdingFrame: Boolean get() = false
    /** Changes on an actual impact. Audio observes a delta, never a restored value. */
    val impactCount: Int get() = 0
    fun advance() {}
    /** Set after result, shown on the result panel. */
    val summary: String
    /** Larger is better. A stage retains the best winning score. */
    val score: Int get() = 0
    val scoreUnit: String get() = "分"
    /** Saved atomically with checkpoint, passed to new runs including retries. */
    fun profile(): String = ""
    /** Merge discoveries from other stages without changing this board's tactics. */
    fun mergeProfile(latest: String) {}
    fun save(out: BattleWriter)
    /** Optional custom cancellation (selection, page). True consumes Back. */
    fun cancel(): Boolean = false
}

internal interface OrbitWorld {
    val stages: List<OrbitStage>
    val instructions: List<String>
    fun start(stage: Int, seed: Long, profile: String): OrbitGame
    fun load(stage: Int, input: BattleReader): OrbitGame
    @Composable fun Board(game: OrbitGame, controls: OrbitControls)
}

/** Invoke change for each player action that mutates game, never for UI-only local state.
 * It refreshes the board and stores a snapshot. Simulation and math use the same path.
 */
internal class OrbitControls(
    val audio: AudioDirector,
    val change: (() -> Unit) -> Unit,
    val ask: () -> Unit,
    val paused: Boolean,
    // Separate dialog windows share the board's last screen-space touch.
    val taps: OrbitTapGuard,
    // Read these in the drawing pass. They never advance a rule or enter a checkpoint.
    val frameFraction: () -> Float = { 0f },
    val finishTicks: () -> Float = { 0f }
)

/** A fixed 20 Hz simulation with a separate drawing phase. No wall clock during pause. */
internal class OrbitFrameClock(kind: OrbitKind) {
    // The clock can see a long gap after a slow draw. Do not skip over a pet's
    // two-tick recoil, a fast chess strike or an entire three-tick shop hop.
    // These are short, non-interactive turns. Real-time battles keep catching up.
    private val maxElapsed = STEP_NS * when (kind) {
        OrbitKind.PET, OrbitKind.CHESS, OrbitKind.ESTATE -> 1
        OrbitKind.TRIBE -> 2 // The shortest volley reaction lasts three ticks.
        OrbitKind.SIEGE, OrbitKind.BEACON -> 4
    }
    private var remainder = 0L
    val fraction: Float get() = (remainder.toFloat() / STEP_NS).coerceAtMost(Math.nextDown(1f))

    fun advance(elapsedNanos: Long): Int {
        remainder += elapsedNanos.coerceIn(0L, maxElapsed)
        val count = (remainder / STEP_NS).toInt()
        remainder %= STEP_NS
        return count
    }

    fun clear() { remainder = 0L }

    companion object {
        const val STEP_NS = 50_000_000L
        const val FINISH_TICKS = 6f
    }
}
