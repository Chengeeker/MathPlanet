package com.game.maths

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async

/** Only immutable snapshots leave the game thread. A single FIFO survives activity
 * recreation, so a stale autosave can never overtake a win, restart or newer save. */
internal class BattleStore(private val directory: File) {
    companion object {
        private val disk = CoroutineScope(SupervisorJob() + Executors.newSingleThreadExecutor { task ->
            Thread(task, "Battle saves").apply { isDaemon = true }
        }.asCoroutineDispatcher())
    }

    private fun file(slot: String): File {
        require(slot == FREE_BATTLE || GardenLevels.get(slot) != null ||
            DefenseCampaign.levels.any { campaignSlot(it.id) == slot })
        return File(directory, "$slot.sav")
    }

    private fun <T> enqueue(action: () -> T) = disk.async {
        try { Result.success(action()) } catch (e: Exception) { Result.failure(e) }
    }

    fun slots() = enqueue {
        directory.listFiles().orEmpty().filter { it.extension == "sav" }
            .sortedByDescending { it.lastModified() }.map { it.nameWithoutExtension }
    }

    fun read(slot: String) = enqueue {
        val file = file(slot)
        if (!file.exists()) null else {
            require(file.length() in 1L..BattleCheckpoint.MAX_BYTES.toLong())
            file.readBytes()
        }
    }

    fun write(slot: String, bytes: ByteArray) = enqueue {
        require(bytes.size in 1..BattleCheckpoint.MAX_BYTES)
        val target = file(slot)
        check(directory.isDirectory || directory.mkdirs())
        val temp = File(directory, "$slot.tmp")
        temp.outputStream().use { stream ->
            stream.write(bytes)
            stream.fd.sync()
        }
        // Same filesystem. A process killed before the rename leaves the previous save intact.
        Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        Unit
    }

    fun remove(slot: String) = enqueue { Files.deleteIfExists(file(slot).toPath()) }
}
