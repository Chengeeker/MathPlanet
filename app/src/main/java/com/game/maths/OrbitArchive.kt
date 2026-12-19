package com.game.maths

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.util.zip.CRC32

internal data class OrbitBest(val score: Int, val unit: String)

/**
 * Games with a shared island or roster have one coherent timeline. Independent boards
 * have a checkpoint per stage. The table of wins, permanent upgrades and live games
 * are committed together, so an interrupted victory cannot grant a reward twice.
 */
internal class OrbitBook(
    val kind: OrbitKind,
    val best: Map<Int, OrbitBest> = emptyMap(),
    val saves: Map<Int, ByteArray> = emptyMap(),
    val profile: String = "",
    val lastStage: Int = 1,
    val generation: Long = 0L,
    val recovered: Boolean = false
) {
    val stages get() = kind.world.stages
    val campaign get() = (1..stages.size).filterNot { stages[it - 1].bonus }
    val completed get() = campaign.count { it in best }
    val focus get() = saves.keys.lastOrNull()
        ?: campaign.firstOrNull { it !in best } ?: lastStage

    fun canStart(stage: Int, developer: Boolean): Boolean {
        if (stage !in 1..stages.size) return false
        if (developer || stages[stage - 1].bonus || stage in best || stage in saves) return true
        return campaign.takeWhile { it < stage }.all { it in best }
    }

    fun next(stage: Int, developer: Boolean): Int? =
        if (stage !in campaign) null else campaign.firstOrNull { it > stage && canStart(it, developer) }

    fun displacedBy(stage: Int): Int? =
        if (kind.sharedCampaign) saves.keys.firstOrNull { it != stage } else null

    fun capture(session: OrbitSession, now: Long): OrbitBook {
        val game = session.game
        val stage = game.stage
        require(stage in 1..stages.size)
        val updated = if (kind.sharedCampaign) linkedMapOf<Int, ByteArray>() else LinkedHashMap(saves)
        updated.remove(stage)
        if (game.result == OrbitResult.PLAYING) {
            val bytes = ByteArrayOutputStream()
            session.save(BattleWriter(bytes), now)
            updated[stage] = bytes.toByteArray()
        }
        val wins = if (game.result == OrbitResult.WON &&
            (best[stage]?.let { game.score > it.score } != false)) {
            best + (stage to OrbitBest(game.score, game.scoreUnit))
        } else best
        return OrbitBook(kind, wins, updated, game.profile(), stage, generation + 1)
    }

    fun resume(stage: Int): OrbitSession {
        val reader = BattleReader(ByteArrayInputStream(saves.getValue(stage)))
        return OrbitSession.load(kind.world, reader).also {
            require(it.game.stage == stage && reader.available() == 0)
            it.game.mergeProfile(profile)
        }
    }

    fun encode(): ByteArray {
        val bytes = ByteArrayOutputStream()
        with(BattleWriter(bytes)) {
            writeInt(MAGIC)
            writeInt(VERSION)
            enum(kind)
            writeLong(generation)
            writeInt(lastStage)
            writeUTF(profile)
            items(best.entries) {
                writeInt(it.key)
                writeInt(it.value.score)
                writeUTF(it.value.unit)
            }
            items(saves.entries) {
                writeInt(it.key)
                writeInt(it.value.size)
                write(it.value)
            }
            writeInt(CRC32().apply { update(bytes.toByteArray()) }.value.toInt())
        }
        return bytes.toByteArray().also { require(it.size <= BattleCheckpoint.MAX_BYTES) }
    }

    companion object {
        private const val MAGIC = 0x4D504F52
        private const val VERSION = 1

        fun decode(kind: OrbitKind, bytes: ByteArray): OrbitBook {
            require(bytes.size in 24..BattleCheckpoint.MAX_BYTES)
            val length = bytes.size - 4
            val crc = CRC32().apply { update(bytes, 0, length) }.value.toInt()
            require(DataInputStream(ByteArrayInputStream(bytes, length, 4)).readInt() == crc)
            return with(BattleReader(ByteArrayInputStream(bytes, 0, length))) {
                require(readInt() == MAGIC && readInt() == VERSION && enum<OrbitKind>() == kind)
                val generation = readLong()
                val range = 1..kind.world.stages.size
                val last = readInt()
                require(generation in 0 until Long.MAX_VALUE && last in range)
                val profile = readUTF()
                if (profile.isNotEmpty()) kind.world.start(1, 0L, profile)
                val wins = items {
                    val stage = readInt()
                    require(stage in range)
                    stage to OrbitBest(readInt(), readUTF())
                }
                val saves = items {
                    val stage = readInt()
                    val size = readInt()
                    require(stage in range && size in 1..available())
                    stage to ByteArray(size).also { readFully(it) }
                }
                require(available() == 0 && (!kind.sharedCampaign || saves.size <= 1))
                require(wins.size == wins.toMap().size && saves.size == saves.toMap().size)
                OrbitBook(kind, wins.toMap(), saves.toMap(), profile, last, generation)
            }
        }
    }
}

/** Two alternating atomic files leave the last good save readable after corruption.
 * Writes use the same FIFO as garden saves, in a separate directory for each build. */
internal class OrbitArchive(root: File, developer: Boolean) {
    private val slots = OrbitKind.entries.flatMap { listOf(it.name + "_0", it.name + "_1") }.toSet()
    private val store = BattleStore(root.resolve(if (developer) "orbit_lab" else "orbit"), slots::contains)

    suspend fun read(kind: OrbitKind): OrbitBook {
        var damaged = false
        val book = (0..1).mapNotNull { index ->
            val bytes = store.read(kind.name + "_" + index).await()
            if (bytes.isSuccess && bytes.getOrNull() == null) return@mapNotNull null
            runCatching { OrbitBook.decode(kind, bytes.getOrThrow()!!) }
                .onFailure { damaged = true }.getOrNull()
        }.maxByOrNull { it.generation }
        if (!damaged) return book ?: OrbitBook(kind)
        checkNotNull(book)
        return OrbitBook(kind, book.best, book.saves, book.profile, book.lastStage, book.generation, recovered = true)
    }

    fun write(book: OrbitBook, automatic: Boolean) =
        store.write(book.kind.name + "_" + (book.generation % 2), book.encode(), automatic)
}
