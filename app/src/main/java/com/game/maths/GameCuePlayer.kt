package com.game.maths

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock

/** A small, per-game sound bank. Only the active game holds decoded PCM. */
internal class GameCuePlayer(context: Context, val kind: OrbitKind) {
    private val pool = SoundPool.Builder().setMaxStreams(2)
        .setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build())
        .build()
    private val gate = GameCueGate()
    private val clips = IntArray(GameCue.entries.size)
    private val loaded = mutableSetOf<Int>()
    private val playing = IntArray(2)
    private var next = 0
    private var released = false

    init {
        // Created on the main thread. Missing samples are never queued for later playback.
        pool.setOnLoadCompleteListener { _, clip, result ->
            if (!released && result == 0) loaded.add(clip)
        }
        for (cue in GameCue.entries) {
            if (cue.kind == kind) clips[cue.ordinal] = pool.load(context, cue.clip, 1)
        }
    }

    fun play(cue: GameCue, enabled: Boolean, foreground: Boolean, speaking: Boolean): Boolean {
        val sample = clips[cue.ordinal]
        if (released || sample !in loaded) return false
        if (!gate.accept(cue, SystemClock.elapsedRealtime(), enabled, foreground, speaking)) return false
        val gain = cue.role.gain
        val stream = pool.play(sample, gain, gain, 1, 0, gate.rate(cue))
        if (stream == 0) return false
        playing[next] = stream
        next = (next + 1) % playing.size
        return true
    }

    // Never resume an old explosion or cash register after a pause.
    fun silence() {
        if (released) return
        for (stream in playing) if (stream != 0) pool.stop(stream)
        playing.fill(0)
    }

    fun close() {
        released = true
        pool.setOnLoadCompleteListener(null)
        pool.release()
    }
}
