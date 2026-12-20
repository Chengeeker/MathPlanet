package com.game.maths

import kotlin.math.abs

internal enum class OrbitKind(
    val title: String, val formerTitle: String, val howToPlay: String, val sharedCampaign: Boolean = false
) {
    // The archive uses enum identities. Only older practice records use the displayed names.
    CHESS("动物自走棋", "星兽棋阵", "答题赚金币，在商店买动物上阵。三只相同的能合成升星，开战后自动对战。"),
    PET("宠物训练师", "星宠远征", "答题攒能量，带宠物挑战道馆。选招式反击，赢徽章，还能收服新伙伴。", true),
    TRIBE("海岛攻防战", "星岛部落", "答题得木材、石头和令旗。用木石建箭塔，点「布阵」派兵守岛或出征。", true),
    SIEGE("卡牌攻城战", "双塔对决", "答题攒圣水，选卡牌从上路或下路出兵。守住自己的防御塔，攻破对方的塔。"),
    ESTATE("开店大亨", "财富环游", "答题领步数卡，选卡走到空店。买下店铺，等对手停在这里收租金。"),
    BEACON("弯道塔防", "星灯保卫战", "答题得晶石，沿路建造和升级炮塔。拦住一波波小怪，保护路尽头的灯笼。");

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

    private fun scopeKey(s: GameSettings) =
        listOf(s.minNumber, s.maxNumber, s.terms, s.operations.sortedBy { it.ordinal }).joinToString()

    private fun matches(s: GameSettings) = scopeKey(s) == syllabus &&
        schedule.all { it in s.operations } && pending?.problem?.fitsPractice(s) != false

    // Previewing a save must not discard the original draft. The player may still
    // restore the old settings before actually requesting another question.
    fun pendingLabel(settings: GameSettings): String? = when {
        pending == null -> null
        matches(settings.normalized()) -> "有题待答"
        else -> "将出新题"
    }

    /** Keep a deferred question when voice, answer format or font settings change.
     * A new number range or operation selection takes effect at the next opening. */
    fun open(settings: GameSettings, now: Long): Boolean {
        if (game.result != OrbitResult.PLAYING || game.reward == null || asking) return false
        val s = settings.normalized()
        if (!matches(s)) {
            pending = null
            schedule = emptyList()
            recent = emptyList()
            syllabus = scopeKey(s)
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
        var lowestPenalty = Int.MAX_VALUE
        val mixedChain = s.terms > 2 && Operation.MULTIPLY in s.operations && Operation.DIVIDE in s.operations
        // On tiny tables the least idle products can all have the same answer.
        // Reuse the two recorded skills, keeping the checkpoint format unchanged.
        val narrowChain = s.terms > 2 && s.operations.size == 1 && when (op) {
            Operation.ADD, Operation.SUBTRACT -> s.maxNumber <= s.terms + 2
            else -> s.maxNumber < (2 shl s.terms)
        }
        val lastAnswers = if (narrowChain) recent.takeLast(2).mapNotNull { parseRecordedQuestion(it)?.answer }
            else emptyList()
        repeat(if (mixedChain) 24 else 12) { attempt ->
            val q = MathEngine.generate(s, random, op)
                ?: return best ?: MathEngine.generate(s, random)
            // In a small multiplication table the fresh skills may all be ×1
            // after a few questions. Keep the generator's occasional basics,
            // but don't preferentially select them when searching for variety.
            if (attempt > 0 && s.terms == 2 && s.maxNumber >= 8 &&
                (op == Operation.MULTIPLY || op == Operation.DIVIDE) &&
                (q.steps.first().operand == 1 || abs(if (op == Operation.MULTIPLY) q.start else q.answer) == 1))
                return@repeat
            val repeats = lastAnswers.lastOrNull() == q.answer
            val thirdInARow = repeats && lastAnswers.size == 2 && lastAnswers.first() == q.answer
            // Prefer a different answer to a third consecutive match, even if
            // its expression is older. If no alternative exists, rotate as usual.
            val used = recent.lastIndexOf(RoundProblemPlanner.learningKey(q)) +
                if (thirdInARow) recent.size + 1 else 0
            // Keep ×1 and ÷1 in single-step practice. In a chain they can fill every
            // remaining slot once an early result approaches the configured limit.
            val idle = if (q.steps.size == 1) 0 else q.steps.count {
                it.operand == 0 || it.operand == 1 &&
                    (it.operator == Operation.MULTIPLY || it.operator == Operation.DIVIDE)
            }
            val penalty = idle + if (repeats) 1 else 0
            if (used < 0 && penalty == 0) return q
            if (used < oldest || (used == oldest && penalty < lowestPenalty)) {
                best = q
                oldest = used
                lowestPenalty = penalty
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
