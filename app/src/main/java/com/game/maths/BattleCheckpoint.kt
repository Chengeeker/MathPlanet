package com.game.maths

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.zip.CRC32
import kotlin.random.Random

// Use a small, restorable stream so a reload cannot re-roll the next board or drop.
// Tests that inject their own Random can still control combat independently.
internal class BattleRandom(var state: Long = Random.nextLong()) : Random() {
    override fun nextBits(bitCount: Int): Int {
        // SplitMix64
        state -= 7046029254386353131L
        var n = state
        n = (n xor (n ushr 30)) * -4658895280553007687L
        n = (n xor (n ushr 27)) * -7723592293110705685L
        return if (bitCount == 0) 0 else ((n xor (n ushr 31)) ushr (64 - bitCount)).toInt()
    }
}

private const val MAX_ITEMS = 16_384

internal class BattleWriter(bytes: ByteArrayOutputStream) : DataOutputStream(bytes) {
    fun enum(value: Enum<*>) = writeUTF(value.name)
    fun enumOrNull(value: Enum<*>?) = optional(value) { enum(it) }
    fun <T : Any> optional(value: T?, put: BattleWriter.(T) -> Unit) {
        writeBoolean(value != null)
        if (value != null) put(value)
    }
    fun <T> items(values: Collection<T>, put: BattleWriter.(T) -> Unit) {
        require(values.size <= MAX_ITEMS)
        writeInt(values.size)
        for (value in values) put(value)
    }
    fun problem(value: MathProblem) {
        writeInt(value.start)
        items(value.steps) { enum(it.operator); writeInt(it.operand) }
        writeInt(value.answer)
        items(value.choices) { writeInt(it) }
    }
}

internal class BattleReader(bytes: ByteArrayInputStream) : DataInputStream(bytes) {
    inline fun <reified T : Enum<T>> enum(): T = enumValueOf<T>(readUTF())
    inline fun <reified T : Enum<T>> enumOrNull(): T? = if (readBoolean()) enum<T>() else null
    fun <T : Any> optional(get: BattleReader.() -> T): T? = if (readBoolean()) get() else null
    fun <T> items(get: BattleReader.() -> T): List<T> {
        val count = readInt()
        require(count in 0..MAX_ITEMS && count <= available())
        return List(count) { get() }
    }
    fun problem() = MathProblem(readInt(), items { MathStep(enum(), readInt()) }, readInt(), items { readInt() })
}

internal const val FREE_BATTLE = "FREE"
internal fun campaignSlot(id: Int) = "CAMPAIGN_$id"
internal val DefenseEngine.slot get() = gardenLevel?.key ?: campaignLevel?.let { campaignSlot(it.id) } ?: FREE_BATTLE

internal data class BattleCheckpoint(
    val game: DefenseEngine, val deck: List<DefensePlant>, val difficulty: DefenseDifficulty,
    val previousBest: Int
) {
    // Freeze the mutable board on its owner thread. Only the resulting bytes go to disk.
    fun encode(): ByteArray {
        require(!game.finished)
        val buffer = ByteArrayOutputStream(8192)
        BattleWriter(buffer).apply {
            writeInt(MAGIC)
            // The duration is the only new field. Ordinary saves still round-trip through v2.
            writeInt(if (game.craters.isEmpty()) 2 else FORMAT)
            writeUTF(game.slot)
            enum(game.battlefield)
            enumOrNull(game.special?.rule)
            enum(difficulty)
            items(deck) { enum(it) }
            writeInt(previousBest)
            game.save(this)
            game.question?.let { writeUTF(it.draft) }
            writeInt(CRC32().apply { update(buffer.toByteArray()) }.value.toInt())
        }
        return buffer.toByteArray().also { require(it.size <= MAX_BYTES) }
    }

    companion object {
        private const val MAGIC = 0x4D504253
        // Independent of versionCode. Preserve this reader when adding a new layout.
        private const val FORMAT = 3
        const val MAX_BYTES = 2 * 1024 * 1024

        fun decode(slot: String, bytes: ByteArray): BattleCheckpoint {
            require(bytes.size in 16..MAX_BYTES)
            val body = bytes.size - 4
            val crc = CRC32().apply { update(bytes, 0, body) }.value.toInt()
            require(DataInputStream(ByteArrayInputStream(bytes, body, 4)).readInt() == crc)
            return with(BattleReader(ByteArrayInputStream(bytes, 0, body))) {
                require(readInt() == MAGIC)
                val format = readInt()
                require(format in 1..FORMAT && readUTF() == slot)
                val field = enum<DefenseBattlefield>()
                val level = GardenLevels.get(slot)
                val campaign = slot.removePrefix("CAMPAIGN_").toIntOrNull()?.let(DefenseCampaign::level)
                val game = DefenseEngine(BattleRandom(0), field, campaign, level)
                require(game.slot == slot && field == (campaign?.battlefield ?: level?.field ?: field))
                require(enumOrNull<DefenseRule>() == game.special?.rule)
                val difficulty = enum<DefenseDifficulty>()
                val deck = items { enum<DefensePlant>() }
                require(deck.size <= DefensePlant.entries.size && deck.distinct() == deck)
                val best = readInt()
                require(best >= 0)
                game.restore(this, format)
                if (format >= 2) game.question?.let {
                    it.draft = readUTF()
                    require(it.draft.length <= AnswerExpression.MAX_LENGTH)
                }
                require(available() == 0)
                BattleCheckpoint(game, deck, difficulty, best)
            }
        }
    }
}
