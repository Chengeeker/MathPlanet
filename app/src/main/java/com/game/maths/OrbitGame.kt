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

internal enum class OrbitResult { PLAYING, WON, LOST, DRAW }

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
    val paused: Boolean
)
