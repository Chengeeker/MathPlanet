package com.game.maths

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors

// MODE_STATIC is normally empty after construction. Its first successful write
// transitions it to INITIALIZED. A second write replaces the start of the clip,
// so a short write must fail before playback, while fallback is still safe.
internal inline fun prefillStaticPcm(bytes: Int, state: () -> Int, write: () -> Int) {
    val initial = state()
    check(initial == AudioTrack.STATE_NO_STATIC_DATA || initial == AudioTrack.STATE_INITIALIZED) {
        "Static AudioTrack init failed: state=$initial"
    }
    val written = write()
    check(written == bytes && state() == AudioTrack.STATE_INITIALIZED) {
        "Static AudioTrack prefill failed: $written/$bytes"
    }
}

private fun AudioTrack.fillStatic(data: ByteArray) =
    prefillStaticPcm(data.size, { state }) {
        write(data, 0, data.size, AudioTrack.WRITE_BLOCKING)
    }

enum class VoicePlaybackMode(val label: String) {
    DIRECT_PCM("软件 PCM · 48 kHz"),
    SYSTEM_MEDIA("系统媒体播放器");

    companion object {
        fun fromStored(value: String?): VoicePlaybackMode =
            entries.firstOrNull { it.name == value } ?: DIRECT_PCM
    }
}

/**
 * Two testable offline narration routes:
 * DIRECT_PCM: app-side PCM conversion to 48 kHz stereo, with static output
 *             on phones and a reusable prebuffered stream on tablets.
 * SYSTEM_MEDIA: the older whole-utterance WAV MediaPlayer route for comparison.
 *
 * Playback/cancel/release all run on ONE worker thread. UI calls only change the
 * generation, preventing the old cross-thread stop/write race and hard cut pops.
 */
class VoicePlayback(private val context: Context, private val onSpeaking: (Boolean) -> Unit) {
    private data class Clip(val offset: Int, val length: Int)
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread({
            // AudioTrack blocking writes need to win over animation/GC contention.
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO)
            task.run()
        }, "MathPlanetVoiceWorker").apply { isDaemon = true }
    }
    private val pcm = context.assets.open("voicepack.pcm").use { it.readBytes() }
    private val clips = context.assets.open("voicepack.tsv").bufferedReader().use { reader ->
        reader.lineSequence().mapNotNull { row ->
            val parts = row.split('\t')
            if (parts.size != 3) return@mapNotNull null
            val offset = parts[1].toIntOrNull() ?: return@mapNotNull null
            val length = parts[2].toIntOrNull() ?: return@mapNotNull null
            if (offset < 0 || length <= 0 || length % 2 != 0 ||
                offset.toLong() + length > pcm.size) return@mapNotNull null
            parts[0] to Clip(offset, length)
        }.toMap()
    }
    private val lock = Any()
    private val voiceGap = ByteArray(256) // 8ms at 16kHz PCM16; reused across clips.
    @Volatile private var generation = 0
    @Volatile private var closed = false
    @Volatile private var playbackMode = VoicePlaybackMode.DIRECT_PCM
    @Volatile private var pcmPrepared = false
    private val tabletPcmOutput = context.resources.configuration.let { config ->
        DeviceAudioPolicy.isTablet(
            config.smallestScreenWidthDp,
            config.screenLayout and android.content.res.Configuration.SCREENLAYOUT_SIZE_MASK
        )
    }

    var status by mutableStateOf("尚未试听，请检查媒体音量")
        private set
    val ready get() = pcm.isNotEmpty() && clips.size >= 100
    val clipCount get() = clips.size

    // Only accessed on the serialized voice worker. Keeping the tablet output
    // alive avoids repeatedly tearing down the vendor audio route between short
    // question/answer utterances (unlike a continuous video soundtrack).
    private var bufferedOutput: AudioTrack? = null

    private fun bufferedTrack(): AudioTrack {
        bufferedOutput?.let { if (it.state == AudioTrack.STATE_INITIALIZED) return it }
        runCatching { bufferedOutput?.release() }
        bufferedOutput = null
        val minimum = AudioTrack.getMinBufferSize(
            PcmResampler.OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT
        )
        check(minimum > 0) { "Invalid platform PCM buffer size: $minimum" }
        val bufferBytes = DeviceAudioPolicy.streamBufferBytes(minimum)
        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes())
            .setAudioFormat(AudioFormat.Builder()
                .setSampleRate(PcmResampler.OUTPUT_SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .build())
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufferBytes)
            .build()
        check(track.state == AudioTrack.STATE_INITIALIZED) {
            track.release()
            "Buffered PCM AudioTrack failed to initialize"
        }
        bufferedOutput = track
        Log.i(TAG, "Opened tablet PCM output; bufferBytes=$bufferBytes minimum=$minimum")
        return track
    }

    private fun releaseBufferedTrack() {
        val previous = bufferedOutput
        bufferedOutput = null
        runCatching { previous?.release() }
    }

    /** Warm the SAME output route that will play subsequent tablet narration. */
    fun prepare() {
        val needsWarmup = synchronized(lock) {
            if (closed || pcmPrepared || playbackMode != VoicePlaybackMode.DIRECT_PCM) false
            else {
                pcmPrepared = true
                true
            }
        }
        if (!needsWarmup) return
        worker.execute {
            if (closed) return@execute
            var track: AudioTrack? = null
            var warmed = false
            try {
                val silence = ByteArray(9600) // 50ms at 48 kHz, PCM16 stereo
                track = if (tabletPcmOutput) bufferedTrack() else AudioTrack.Builder()
                    .setAudioAttributes(attributes())
                    .setAudioFormat(AudioFormat.Builder()
                        .setSampleRate(PcmResampler.OUTPUT_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(silence.size)
                    .build()
                if (tabletPcmOutput) {
                    check(track.state == AudioTrack.STATE_INITIALIZED)
                    check(track.write(silence, 0, silence.size) == silence.size)
                } else {
                    track.fillStatic(silence)
                }
                track.play()
                Thread.sleep(65L)
                warmed = true
                Log.i(TAG, "PCM output warmed up; reusedOnTablet=$tabletPcmOutput")
            } catch (error: Exception) {
                Log.w(TAG, "PCM output warmup failed; real playback will still be attempted", error)
                synchronized(lock) { pcmPrepared = false }
            } finally {
                // Warmup and real playback share the same safe reset sequence.
                val paused = runCatching {
                    if (track?.playState == AudioTrack.PLAYSTATE_PLAYING) track.pause()
                }.isSuccess
                val flushed = runCatching { track?.flush() }.isSuccess
                val stopped = runCatching { track?.stop() }.isSuccess
                if (tabletPcmOutput) {
                    if (!warmed || !paused || !flushed || !stopped) releaseBufferedTrack()
                } else {
                    runCatching { track?.release() }
                }
            }
        }
    }

    fun setMode(mode: VoicePlaybackMode) {
        if (playbackMode != mode) {
            synchronized(lock) {
                playbackMode = mode
                generation++
                // A later return to PCM must run warmup again.
                pcmPrepared = false
            }
            if (mode != VoicePlaybackMode.DIRECT_PCM) {
                worker.execute { releaseBufferedTrack() }
            }
            onSpeaking(false)
        }
        reportOn()
    }

    fun reportOff() = setStatus("中文配音已关闭")
    fun reportOn() = setStatus(
        if (playbackMode == VoicePlaybackMode.DIRECT_PCM)
            "中文配音：软件 PCM · 48 kHz 缓冲输出"
        else "中文配音：系统媒体播放器"
    )

    private fun setStatus(message: String, request: Int? = null) {
        main.post {
            if (!closed && (request == null || request == generation)) status = message
        }
    }

    private fun current(request: Int) = !closed && generation == request

    fun play(tokens: List<String>) {
        if (!ready) {
            Log.e(TAG, "Narration unavailable: bundled PCM or voice index is incomplete")
            setStatus("内置中文配音缺失，请重新安装")
            return
        }
        if (tokens.isEmpty()) return
        // Also guard direct callers that arrive before the normal ON_RESUME path.
        if (playbackMode == VoicePlaybackMode.DIRECT_PCM) prepare()
        val request: Int
        val mode: VoicePlaybackMode
        synchronized(lock) {
            if (closed) return
            generation++
            request = generation
            mode = playbackMode
        }
        onSpeaking(true)
        setStatus(
            if (mode == VoicePlaybackMode.DIRECT_PCM)
                "播放中：软件 PCM 48 kHz（无需媒体解码器）"
            else "播放中：系统媒体播放器",
            request
        )
        worker.execute {
            if (!current(request)) return@execute
            // Reserve the exact final capacity to avoid array growth/GC while
            // composing a phrase on a busy tablet.
            val capacity = tokens.sumOf { token ->
                clips[token]?.let { it.length + voiceGap.size } ?: 0
            }
            val stream = ByteArrayOutputStream(capacity)
            for (token in tokens) {
                val clip = clips[token]
                if (clip == null) {
                    Log.w(TAG, "Unknown voice token: " + token)
                    continue
                }
                stream.write(pcm, clip.offset, clip.length)
                stream.write(voiceGap)
            }
            if (!current(request)) return@execute
            var success = false
            try {
                val bytes = stream.toByteArray()
                if (bytes.isNotEmpty()) {
                    val startedAt = SystemClock.uptimeMillis()
                    success = when (mode) {
                        VoicePlaybackMode.DIRECT_PCM -> playPcmWithFallback(bytes, request)
                        VoicePlaybackMode.SYSTEM_MEDIA -> playWav(bytes, request)
                    }
                    Log.i(TAG, "backend=" + mode.name + " request=$request" +
                        " tokens=${tokens.size} utteranceMs=${bytes.size / 32}" +
                        " success=" + success + " elapsedMs=" +
                        (SystemClock.uptimeMillis() - startedAt))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Narration failure with backend=" + mode.name, e)
            } finally {
                if (current(request)) {
                    setStatus(
                        if (success) "朗读完成 · " + mode.label
                        else "语音播放失败，请提供 MathPlanetVoice 日志",
                        request
                    )
                    onSpeaking(false)
                }
            }
        }
    }

    private fun attributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

    /**
     * On tablets use a pre-buffered STREAM AudioTrack: the static AudioTrack
     * backend may initialize successfully on some vendor ROMs but then produce
     * no sound. Both routes consume software-decoded 48 kHz PCM; MediaPlayer
     * and Android media codecs are NOT involved.
     *
     * Only fall back to another PCM route if playback did not begin, never
     * restart a partly audible phrase.
     */
    private fun playPcmWithFallback(source: ByteArray, request: Int): Boolean {
        // Once play() has been called, retrying from sample zero would audibly
        // repeat an already-spoken part of the phrase. Alternate backends are
        // only safe if the initial backend failed BEFORE beginning playback.
        var playbackStarted = false
        fun attempt(name: String, block: (() -> Unit) -> Boolean): Boolean {
            if (!current(request)) return false
            return try {
                val ok = block { playbackStarted = true }
                if (!ok && current(request)) {
                    Log.w(TAG, "$name incomplete (alreadyStarted=$playbackStarted)")
                }
                ok
            } catch (error: Exception) {
                Log.e(TAG, "$name failed (alreadyStarted=$playbackStarted)", error)
                false
            }
        }
        return if (tabletPcmOutput) {
            attempt("Buffered PCM") { started -> playBufferedPcm(source, request, started) } ||
                (DeviceAudioPolicy.canFallbackAfterFailure(playbackStarted, current(request)) && attempt("Static PCM fallback") {
                    started -> playStaticPcm(source, request, started)
                })
        } else {
            attempt("Static PCM") { started -> playStaticPcm(source, request, started) } ||
                (DeviceAudioPolicy.canFallbackAfterFailure(playbackStarted, current(request)) && attempt("Buffered PCM fallback") {
                    started -> playBufferedPcm(source, request, started)
                })
        }
    }

    /**
     * Writes asynchronously to a reusable tablet AudioTrack. All PCM is decoded
     * before playback, but long sentences must be fed as the hardware drains.
     * NEVER call WRITE_BLOCKING here: if the vendor mixer stops advancing,
     * a blocking write can strand the only speech worker indefinitely.
     */
    private fun playBufferedPcm(sourcePcm16k: ByteArray, request: Int, onStarted: () -> Unit): Boolean {
        val conversionStarted = SystemClock.uptimeMillis()
        val data = PcmResampler.toStereo48k(sourcePcm16k)
        if (data.isEmpty() || !current(request)) return false
        val conversionMs = SystemClock.uptimeMillis() - conversionStarted
        val track = bufferedTrack()
        val bufferBytes = track.bufferSizeInFrames * DeviceAudioPolicy.BYTES_PER_FRAME
        val prebufferBytes = DeviceAudioPolicy.initialBytesForPrebuffer(bufferBytes, data.size)
        val initialUnderruns = track.underrunCount
        var broken = false
        var written = 0
        try {
            track.setVolume(1f)

            // Prefill before play, with a bounded timeout rather than a potentially
            // indefinite write. On a fresh stream this should complete immediately.
            val prefillDeadline = SystemClock.uptimeMillis() + 350L
            while (written < prebufferBytes && current(request)) {
                val size = minOf(32_768, prebufferBytes - written)
                val n = track.write(data, written, size, AudioTrack.WRITE_NON_BLOCKING)
                check(n >= 0) { "PCM prefill write failed: $n" }
                written += n
                if (n == 0) {
                    if (SystemClock.uptimeMillis() >= prefillDeadline) break
                    Thread.sleep(5L)
                }
            }
            if (!current(request)) return false
            check(written > 0) { "PCM prefill wrote no frames" }

            track.play()
            onStarted()
            val startedAt = SystemClock.uptimeMillis()
            var lastProgressAt = startedAt
            val progress = PcmPlaybackProgress(track.playbackHeadPosition.toLong())

            val frames = data.size / DeviceAudioPolicy.BYTES_PER_FRAME.toLong()
            val deadline = startedAt + frames * 1000L / PcmResampler.OUTPUT_SAMPLE_RATE + 4000L
            while (current(request)) {
                val now = SystemClock.uptimeMillis()
                val headMoved = progress.observe(track.playbackHeadPosition.toLong())
                if (headMoved) lastProgressAt = now

                if (written < data.size) {
                    // Nonblocking writes return immediately when the HAL buffer
                    // is full. We retain cancellation and watchdog responsiveness.
                    val size = minOf(16_384, data.size - written)
                    val n = track.write(data, written, size, AudioTrack.WRITE_NON_BLOCKING)
                    check(n >= 0) { "PCM stream write failed: $n" }
                    written += n
                }
                if (written == data.size &&
                    progress.playedFrames >= (frames - 240L).coerceAtLeast(0L)) {
                    Log.i(TAG, "PCM completed request=$request" +
                        " conversionMs=$conversionMs playedMs=${now - startedAt}" +
                        " bytes=${data.size} underruns=${track.underrunCount - initialUnderruns}" +
                        " counterResets=${progress.counterResets}")
                    return true
                }
                if (now - lastProgressAt > 1_500L || now > deadline) {
                    broken = true
                    Log.e(TAG, "PCM watchdog: request=$request written=$written/${data.size}" +
                        " headFrames=${progress.playedFrames}/$frames" +
                        " idleMs=${now - lastProgressAt} playedMs=${now - startedAt}" +
                        " underruns=${track.underrunCount - initialUnderruns}" +
                        " counterResets=${progress.counterResets}")
                    return false
                }
                Thread.sleep(10L)
            }
            return false
        } catch (error: Exception) {
            broken = true
            throw error
        } finally {
            val underruns = track.underrunCount - initialUnderruns
            if (underruns > 0) Log.w(TAG,
                "PCM UNDERRUN request=$request count=$underruns bytes=${data.size}" +
                    " bufferBytes=$bufferBytes prebufferBytes=$prebufferBytes")
            if (!current(request) && track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                runCatching { track.setVolume(0.35f); Thread.sleep(10L) }
            }
            // stop() can drain queued audio instead of cutting it immediately.
            // pause + flush discards the remainder of an interrupted long phrase.
            val paused = runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.pause()
            }.isSuccess
            val flushed = runCatching { track.flush() }.isSuccess
            val stopped = runCatching { track.stop() }.isSuccess
            if (broken || !paused || !flushed || !stopped || closed) releaseBufferedTrack()
        }
    }

    private fun playStaticPcm(sourcePcm16k: ByteArray, request: Int, onStarted: () -> Unit): Boolean {
        val data = PcmResampler.toStereo48k(sourcePcm16k)
        if (data.isEmpty() || !current(request)) return false
        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(attributes())
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(PcmResampler.OUTPUT_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(data.size)
                .build()
            if (!current(request)) return false
            track.fillStatic(data)
            if (!current(request)) return false
            track.setVolume(1f) // amplitude was attenuated in software
            track.play()
            onStarted()
            val totalFrames = data.size / 4L
            val deadline = SystemClock.uptimeMillis() +
                totalFrames * 1000L / PcmResampler.OUTPUT_SAMPLE_RATE + 2500L
            while (current(request) && SystemClock.uptimeMillis() < deadline) {
                val head = track.playbackHeadPosition.toLong() and 0xffffffffL
                if (head >= (totalFrames - 240L).coerceAtLeast(0L)) {
                    Log.i(TAG, "Static PCM completed request=$request head=$head/$totalFrames")
                    return true
                }
                Thread.sleep(20L)
            }
            if (current(request)) Log.w(TAG, "Static PCM timeout: frames=" + totalFrames +
                " head=" + (track.playbackHeadPosition.toLong() and 0xffffffffL))
            return false
        } finally {
            // A quick "next" or repeat previously hard-stopped the static track
            // mid-waveform, which can create an audible click. Let this same
            // worker soften the end before stopping (never cross-thread stop).
            if (!current(request) && track?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                runCatching {
                    for (volume in floatArrayOf(.65f, .30f, 0f)) {
                        track.setVolume(volume)
                        Thread.sleep(8L)
                    }
                }
            }
            runCatching { track?.stop() }
            runCatching { track?.release() }
        }
    }

    private fun playWav(sourcePcm16k: ByteArray, request: Int): Boolean {
        val file = File(context.cacheDir, "mathplanet_voice_" + request + ".wav")
        var player: MediaPlayer? = null
        try {
            FileOutputStream(file).use { output ->
                val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
                header.put("RIFF".toByteArray(Charsets.US_ASCII))
                header.putInt(sourcePcm16k.size + 36)
                header.put("WAVEfmt ".toByteArray(Charsets.US_ASCII))
                header.putInt(16)
                header.putShort(1.toShort())
                header.putShort(1.toShort())
                header.putInt(16000)
                header.putInt(32000)
                header.putShort(2.toShort())
                header.putShort(16.toShort())
                header.put("data".toByteArray(Charsets.US_ASCII))
                header.putInt(sourcePcm16k.size)
                output.write(header.array())
                output.write(sourcePcm16k)
            }
            if (!current(request)) return false
            player = MediaPlayer().apply {
                setAudioAttributes(attributes())
                setVolume(.78f, .78f)
                setDataSource(file.absolutePath)
                prepare()
            }
            if (!current(request)) return false
            player.start()
            val deadline = SystemClock.uptimeMillis() +
                sourcePcm16k.size / 32L + 2500L
            while (current(request) && SystemClock.uptimeMillis() < deadline) {
                if (!player.isPlaying) return true
                Thread.sleep(25L)
            }
            if (current(request)) Log.w(TAG, "MediaPlayer timeout")
            return false
        } finally {
            runCatching { player?.release() }
            runCatching { file.delete() }
        }
    }

    fun stop() {
        synchronized(lock) { generation++ }
        // The running worker notices cancellation within 20-25ms and releases its
        // own track. No cross-thread AudioTrack/MediaPlayer operations occur.
        onSpeaking(false)
    }

    fun close() {
        synchronized(lock) { closed = true; generation++ }
        onSpeaking(false)
        // Schedule release AFTER the in-flight playback has exited.
        worker.execute { releaseBufferedTrack() }
        worker.shutdown()
    }

    companion object {
        private const val TAG = "MathPlanetVoice"
    }
}
