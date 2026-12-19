package com.game.maths

import kotlin.math.abs

internal enum class OrbitKind(
    val title: String, val hint: String, val sharedCampaign: Boolean = false
) {
    CHESS("星兽棋阵", "招募合星，排兵布阵"),
    PET("星宠远征", "探索岛屿，收集伙伴", true),
    TRIBE("星岛部落", "建造家园，出征守岛", true),
    SIEGE("双塔对决", "搭配卡组，双路攻防"),
    ESTATE("财富环游", "组合步数，置业收租"),
    BEACON("星灯保卫战", "沿路建塔，守护星灯");

    val world: OrbitWorld get() = when (this) {
        CHESS -> ChessWorld
        PET -> PetWorld
        TRIBE -> TribeWorld
        SIEGE -> SiegeWorld
        ESTATE -> EstateWorld
        BEACON -> BeaconWorld
    }
}

internal data class OrbitPrompt(
    val problem: MathProblem,
    var draft: String = "",
    var mistakes: Int = 0,
    var elapsed: Long = 0L
)

/** Questions are independent of the simulation's RNG. Opening the keypad, putting it
 * away or making a mistake cannot reroll a shop, a route or an encounter. */
internal class OrbitSession(
    val game: OrbitGame,
    private val random: BattleRandom = BattleRandom(),
    answered: Int = 0,
    firstTry: Int = 0,
    pending: OrbitPrompt? = null,
    private var recent: List<String> = emptyList(),
    private var schedule: List<Operation> = emptyList(),
    private var syllabus: String = ""
) {
    var answered = answered
        private set
    var firstTry = firstTry
        private set
    var pending = pending
        private set
    var asking = false
        private set
    private var began: Long? = null

    /** Keep a deferred question when voice, answer format or font settings change.
     * A new number range or operation selection takes effect at the next opening. */
    fun open(settings: GameSettings, now: Long): Boolean {
        if (game.result != OrbitResult.PLAYING || game.reward == null || asking) return false
        val s = settings.normalized()
        val key = listOf(s.minNumber, s.maxNumber, s.terms, s.operations.sortedBy { it.ordinal }).joinToString()
        if (key != syllabus) {
            pending = null
            schedule = emptyList()
            recent = emptyList()
            syllabus = key
        }
        if (pending == null) {
            if (schedule.isEmpty()) {
                schedule = RoundProblemPlanner.operationSchedule(s.operations.toList(), s.roundLength, random)
            }
            val op = schedule.first()
            val problem = nextProblem(s, op) ?: return false
            schedule = schedule.drop(1)
            pending = OrbitPrompt(problem)
        }
        asking = true
        began = now
        return true
    }

    private fun nextProblem(s: GameSettings, op: Operation): MathProblem? {
        var best: MathProblem? = null
        var oldest = Int.MAX_VALUE
        repeat(12) {
            val q = MathEngine.generate(s, random, op)
                ?: return best ?: MathEngine.generate(s, random)
            val used = recent.lastIndexOf(RoundProblemPlanner.learningKey(q))
            if (used < 0) return q
            if (used < oldest) {
                best = q
                oldest = used
            }
        }
        return best
    }

    fun elapsed(now: Long) = (pending?.elapsed ?: 0L) + (began?.let { (now - it).coerceAtLeast(0L) } ?: 0L)

    fun defer(now: Long) {
        if (!asking) return
        pending?.elapsed = elapsed(now)
        began = null
        asking = false
    }

    /** Reject stale taps from the previous dialog, including two fingers on answers. */
    fun answer(prompt: OrbitPrompt, value: Double, now: Long): AttemptOutcome {
        if (!asking || pending !== prompt || game.result != OrbitResult.PLAYING ||
            game.reward == null || !value.isFinite()) return AttemptOutcome.IGNORED
        if (abs(value - prompt.problem.answer) > 1e-9) {
            prompt.mistakes++
            prompt.draft = ""
            return AttemptOutcome.RETRY
        }
        defer(now)
        pending = null
        answered++
        recent = (recent + RoundProblemPlanner.learningKey(prompt.problem)).takeLast(8)
        if (prompt.mistakes == 0) firstTry++
        game.earn()
        return if (prompt.mistakes == 0) AttemptOutcome.CORRECT else AttemptOutcome.CORRECT_AFTER_RETRY
    }

    fun save(out: BattleWriter, now: Long) = with(out) {
        writeInt(game.stage)
        writeLong(random.state)
        writeInt(answered)
        writeInt(firstTry)
        writeUTF(syllabus)
        items(recent) { writeUTF(it) }
        items(schedule) { enum(it) }
        optional(pending) {
            problem(it.problem)
            writeUTF(it.draft)
            writeInt(it.mistakes)
            writeLong(elapsed(now))
        }
        game.save(this)
    }

    companion object {
        fun load(world: OrbitWorld, input: BattleReader): OrbitSession = with(input) {
            val stage = readInt()
            require(stage in 1..world.stages.size)
            val random = BattleRandom(readLong())
            val count = readInt()
            val first = readInt()
            require(first in 0..count)
            val syllabus = readUTF()
            val recent = items { readUTF() }
            val schedule = items { enum<Operation>() }
            require(recent.size <= 8 && schedule.size <= 20)
            val pending = optional {
                val problem = problem()
                require(problem.steps.size in 1..4 && problem.choices.distinct().size == 4 &&
                    problem.choices.size == 4 && problem.answer in problem.choices &&
                    MathEngine.evaluate(problem.start, problem.steps) == problem.answer)
                OrbitPrompt(problem, readUTF(), readInt(), readLong()).also {
                    require(it.draft.length <= AnswerExpression.MAX_LENGTH && it.mistakes >= 0 && it.elapsed >= 0)
                }
            }
            val game = world.load(stage, this)
            require(game.stage == stage && game.result == OrbitResult.PLAYING)
            OrbitSession(game, random, count, first, pending, recent, schedule, syllabus)
        }
    }
}
