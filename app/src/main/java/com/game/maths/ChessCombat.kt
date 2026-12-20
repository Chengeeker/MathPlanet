package com.game.maths

import com.game.maths.ChessBeast.*
import kotlin.math.abs

internal fun chessRow(slot: Int) = slot % 6 / 2
internal fun chessFront(slot: Int) = slot % 2 == 1
internal fun chessBonds(line: List<ChessPiece?>, ground: ChessGround = ChessGround.MEADOW): Set<ChessClan> = line.filterNotNull()
    .map { it.beast }.distinct().filterNot { it.royal || ground == ChessGround.ECLIPSE && it.clan == ChessClan.TIDE }
    .groupingBy { it.clan }.eachCount().filterValues { it >= 2 }.keys

internal data class ChessStrike(
    val from: Int, val to: Int, val amount: Int, val healing: Boolean = false,
    // A crab can reflect several hits before its own attack is appended. The
    // recoil counts in damage totals but cannot aim a charge or launch a shot.
    val reflected: Boolean = false
) {
    val attack get() = !healing && !reflected
}

internal class ChessBeat(
    val before: IntArray, val after: IntArray,
    val chilled: BooleanArray, val strikes: List<ChessStrike>
)

/**
 * The two sides act from one snapshot. An early slot cannot silence a slower slot
 * in the same beat, and restoring a save in mid-flight cannot repeat an impact.
 * The engine computes at most 23 small beats on deployment, never inside a draw pass.
 */
internal class ChessFight(
    val pieces: List<ChessPiece?>, val ground: ChessGround, val charms: Set<ChessCharm>
) {
    private val sides = listOf(chessBonds(pieces.take(6), ground), chessBonds(pieces.drop(6), ground))
    private fun linked(i: Int, clan: ChessClan) =
        pieces[i]?.beast?.clan == clan && clan in sides[i / 6]
    private fun equipped(i: Int, item: ChessCharm) = i < 6 && item in charms

    val health = IntArray(12) { i ->
        val p = pieces[i] ?: return@IntArray 0
        var hp = p.health
        if (linked(i, ChessClan.GROVE)) hp += 15
        if (ground == ChessGround.VINES && chessFront(i)) hp += 16
        if (equipped(i, ChessCharm.APRON)) hp += 16
        hp
    }

    val attacks = IntArray(12) { i ->
        val p = pieces[i] ?: return@IntArray 0
        var power = p.power
        if (linked(i, ChessClan.SUN)) power += 3
        if (ground == ChessGround.EMBERS && chessRow(i) == 1) power += 4
        if (equipped(i, ChessCharm.SABRE)) power += 3
        power
    }

    val rounds: List<ChessBeat> by lazy(LazyThreadSafetyMode.NONE) {
        require(health.take(6).any { it > 0 } && health.drop(6).any { it > 0 })
        val turns = mutableListOf<ChessBeat>()
        var current = health
        var frost = BooleanArray(12)
        while (current.take(6).any { it > 0 } && current.drop(6).any { it > 0 }) {
            val next = resolve(turns.size + 1, current, frost)
            turns.add(next)
            current = next.after
            frost = next.chilled
        }
        turns
    }

    val won get() = rounds.last().after.drop(6).none { it > 0 }
    val outstanding get() = rounds.last().after.drop(6).count { it > 0 }

    private fun resolve(beat: Int, hp: IntArray, frost: BooleanArray): ChessBeat {
        val after = hp.copyOf()
        val chills = BooleanArray(12)
        val restored = IntArray(12)
        val strikes = mutableListOf<ChessStrike>()
        val allies = (0..5).filter { hp[it] > 0 }
        val rivals = (6..11).filter { hp[it] > 0 }
        val canHeal = ground != ChessGround.ECLIPSE && beat <= 12
        val pulse = beat % 3 == 0

        fun heal(i: Int, to: Int, gain: Int) {
            if (!canHeal) return
            // Healing cannot create an invisible shield on a full-health piece.
            val available = (health[to] - hp[to] - restored[to]).coerceAtLeast(0)
            val amount = minOf(gain, available)
            if (amount > 0) {
                restored[to] += amount
                after[to] += amount
                strikes.add(ChessStrike(i, to, amount, true))
            }
        }

        for (i in allies + rivals) {
            val p = checkNotNull(pieces[i])
            val kind = p.beast
            val opponents = if (i < 6) rivals else allies
            val team = if (i < 6) allies else rivals
            val row = chessRow(i)
            val target = if (kind == CAT) opponents.minBy { hp[it] }
            else opponents.minBy { abs(chessRow(it) - row) * 2 + if (chessFront(it) == (kind == KITE)) 1 else 0 }
            var damage = attacks[i]
            if (beat == 1) {
                if (ground == ChessGround.RIDGE && !chessFront(i)) damage += 10
                if (linked(i, ChessClan.SKY)) damage += 12
                if (equipped(i, ChessCharm.LANCE)) damage += 10
            }
            if (ground == ChessGround.BELL && pulse) damage *= 2
            if (hp[i] * 2 <= health[i] && kind == BOAR) damage += damage / 2
            if (frost[i]) damage = damage * 7 / 10

            fun strike(to: Int, raw: Int, chill: Boolean = false) {
                val defender = checkNotNull(pieces[to])
                var impact = raw
                if (equipped(i, ChessCharm.ORB) && hp[to] * 2 <= health[to]) impact += 8
                if (kind == RAM) {
                    if (chessFront(to)) impact += 4
                } else {
                    if (equipped(to, ChessCharm.BUCKLER)) impact -= 2
                    if (defender.beast == BEAR) impact -= 4
                }
                impact = maxOf(1, impact)
                after[to] -= impact
                if (chill) chills[to] = true
                strikes.add(ChessStrike(i, to, impact))
                if (defender.beast == CRAB) {
                    after[i] -= 5
                    strikes.add(ChessStrike(to, i, 5, reflected = true))
                }
            }

            when {
                kind == GOLEM && pulse -> opponents.filter { chessRow(it) == chessRow(target) }
                    .forEach { strike(it, damage * 2) }
                kind == WHALE && pulse -> opponents.forEach { strike(it, damage / 2, true) }
                kind == DRAGON && pulse -> opponents.filterNot { chessFront(it) }.ifEmpty { opponents }
                    .forEach { strike(it, damage) }
                else -> strike(target, damage, kind == SEAL)
            }
            when (kind) {
                DEER -> team.filter { it != i }.maxByOrNull { health[it] - hp[it] }
                    ?.let { heal(i, it, 9) }
                SQUIRREL -> if (beat % 2 == 0) strike(target, damage / 2)
                FOX -> opponents.firstOrNull { it != target && chessRow(it) == chessRow(target) }
                    ?.let { strike(it, damage / 2) }
                JELLY -> opponents.firstOrNull { abs(chessRow(it) - chessRow(target)) == 1 }
                    ?.let { strike(it, damage / 2) }
                BAT -> heal(i, i, 6)
                else -> Unit
            }
            if (linked(i, ChessClan.TIDE)) heal(i, i, 4)
            if (ground == ChessGround.BROOK && row != 1) heal(i, i, 3)
            if (equipped(i, ChessCharm.DEW) && beat % 2 == 0) heal(i, i, 7)
        }
        // Sudden death is symmetric and ignores armour. It terminates even two stacked
        // healing teams, without awarding an idle victory to either side on a time limit.
        for (i in after.indices) {
            val drain = 6 * (beat - 12).coerceAtLeast(0)
            after[i] = (after[i] - drain).coerceIn(0, health[i])
        }
        return ChessBeat(hp, after, chills, strikes)
    }

    companion object {
        const val TICKS = 18
        const val SWING = 4
        const val IMPACT = 10
        const val FALL = 14
    }
}
