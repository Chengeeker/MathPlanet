package com.game.maths

import com.game.maths.DefensePlant.*
import kotlin.math.abs
import kotlin.random.Random

/** All tiles are live defenders. Preserve damage and attack timers when moving survivors. */
internal class GardenMatch(val twist: Boolean, private val random: Random) {
    private val palette = listOf(PEA, WALL, FUME, SNOW, PUFF)
    private val cells = 0 until 30
    var first: Int? = null
        private set
    var cleared = 0
        private set
    val target = if (twist) 42 else 36
    val done get() = cleared >= target
    private var missing = 0

    fun save(out: BattleWriter) = with(out) {
        optional(first) { writeInt(it) }
        writeInt(cleared)
        writeInt(missing)
    }

    fun restore(input: BattleReader) = with(input) {
        first = optional { readInt().also { require(!twist && it in cells) } }
        cleared = readInt()
        missing = readInt()
        require(cleared >= 0 && missing in 0..30)
    }

    fun start(game: DefenseEngine) {
        val tiles = MutableList<DefensePlantUnit?>(30) { null }
        shuffle(tiles)
        install(game, tiles)
    }

    private fun tile(type: DefensePlant, pos: Int) = DefensePlantUnit(type, pos / 6, pos % 6, awake = true)
    private fun layout(game: DefenseEngine): MutableList<DefensePlantUnit?> {
        val board = MutableList<DefensePlantUnit?>(30) { null }
        game.plants.forEach { board[it.row * 6 + it.col] = it }
        return board
    }
    private fun install(game: DefenseEngine, board: List<DefensePlantUnit?>) {
        game.plants.clear()
        board.forEachIndexed { i, unit ->
            if (unit != null) game.plants += unit.copy(row = i / 6, col = i % 6)
        }
        missing = 30 - game.plants.size
    }

    private fun matches(board: List<DefensePlantUnit?>): Set<Int> = buildSet {
        for (i in cells) {
            val type = board[i]?.type ?: continue
            for (stride in listOf(1, 6)) {
                if (stride == 1 && i % 6 > 3 || i + 2 * stride >= 30) continue
                if (board[i + stride]?.type == type && board[i + 2 * stride]?.type == type) {
                    add(i); add(i + stride); add(i + 2 * stride)
                }
            }
        }
    }

    private fun cycle(board: MutableList<DefensePlantUnit?>, a: Int, b: Int) {
        val prev = board[a]
        if (twist) {
            board[a] = board[a + 6]
            board[a + 6] = board[a + 7]
            board[a + 7] = board[a + 1]
        } else board[a] = board[b]
        board[b] = prev
    }

    private fun legal(board: List<DefensePlantUnit?>): Pair<Int, Int>? {
        for (a in cells) {
            if (twist && (a >= 24 || a % 6 == 5)) continue
            for (b in listOf(a + 1, a + 6)) {
                if (b >= 30 || b == a + 1 && a % 6 == 5 || twist && b != a + 1) continue
                val candidate = board.toMutableList()
                cycle(candidate, a, b)
                if (matches(candidate).isNotEmpty()) return a to b
            }
        }
        return null
    }
    fun hint(game: DefenseEngine) = legal(layout(game))

    private fun shuffle(board: MutableList<DefensePlantUnit?>) {
        // Construct without opening triples. The fallback row always contains a legal move.
        repeat(12) {
            for (i in cells) {
                val choices = palette.filterNot { type ->
                    i % 6 >= 2 && board[i - 1]?.type == type && board[i - 2]?.type == type ||
                        i >= 12 && board[i - 6]?.type == type && board[i - 12]?.type == type
                }
                board[i] = tile(choices.random(random), i)
            }
            if (legal(board) != null) return
        }
        for (i in cells) board[i] = tile(palette[(i % 6 + i / 6) % palette.size], i)
        board[0] = tile(PEA, 0)
        board[1] = tile(PEA, 1)
        board[8] = tile(PEA, 8)
    }

    fun repair(game: DefenseEngine) {
        if (game.plants.size == 30 - missing) return
        val board = layout(game)
        if (legal(board) == null) shuffle(board)
        install(game, board)
    }

    fun play(game: DefenseEngine, card: SupplyCard, row: Int, col: Int): String {
        if (col >= 6 || twist && (row >= 4 || col == 5)) return "请点花圃内的有效位置"
        val index = row * 6 + col
        val board = layout(game)
        if (board[index] == null) {
            board[index] = tile(palette.shuffled(random).first { type ->
                board[index] = tile(type, index)
                matches(board).isEmpty()
            }, index)
            install(game, board)
            game.spendCard(card)
            first = null
            return "已补种空位"
        }
        if (!twist && first == null) {
            first = index
            return "已选中，再点相邻一株"
        }
        val a = first ?: index
        first = null
        if (!twist && abs(a / 6 - row) + abs(a % 6 - col) != 1) return "请选相邻两株，不扣次数"
        cycle(board, a, if (twist) a + 1 else index)
        var group = matches(board)
        if (group.isEmpty()) return "没有三连，次数保留"
        val before = cleared
        while (group.isNotEmpty() && !done) {
            cleared += group.size
            group.forEach {
                game.explosions += DefenseExplosion(it / 6, it % 6 + .5f, radiusCells = .48f, kind = DefenseEffectKind.TRANSFORM)
                board[it] = null
            }
            for (column in 0..5) {
                val keep = (4 downTo 0).mapNotNull { board[it * 6 + column] }
                for (y in 4 downTo 0) {
                    val pos = y * 6 + column
                    board[pos] = keep.getOrNull(4 - y) ?: tile(palette.random(random), pos)
                }
            }
            group = matches(board)
        }
        if (!done && legal(board) == null) shuffle(board)
        install(game, board)
        game.spendCard(card)
        return "已消除 ${cleared - before} 株"
    }
}
