package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.core.SoundKind
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Bounded pool of reusable audio voices.
 * Eliminates per-SFX native AudioTrack allocation and Looper-dependent marker callbacks by
 * capping active tracks at [maxVoices], reusing idle voices, and stealing the oldest voice
 * only under burst polyphony.
 */
internal class AudioVoicePool<T : Any>(
    val maxVoices: Int,
    private val sampleRate: Int,
    private val createVoice: () -> T?,
    private val playOnVoice: (T, ShortArray) -> Unit,
    private val stopVoice: (T) -> Unit,
    private val releaseVoice: (T) -> Unit,
    private val clockNs: () -> Long = System::nanoTime,
) {
    private class VoiceSlot<T>(
        val handle: T,
        var busyUntilNs: Long = 0L,
    )

    private val slots = ArrayList<VoiceSlot<T>>(maxVoices)
    var released: Boolean = false
        private set

    val allocatedCount: Int get() = slots.size

    fun play(pcm: ShortArray): Boolean {
        if (released || pcm.isEmpty() || maxVoices <= 0) return false
        val nowNs = clockNs()
        val durationNs = ((pcm.size.toLong() * 1_000_000_000L) / sampleRate.coerceAtLeast(1))
        val slot = selectSlot(nowNs) ?: return false
        playOnVoice(slot.handle, pcm)
        slot.busyUntilNs = nowNs + durationNs
        return true
    }

    private fun selectSlot(nowNs: Long): VoiceSlot<T>? {
        // 1. Prefer an already-allocated idle voice
        for (slot in slots) {
            if (nowNs >= slot.busyUntilNs) return slot
        }
        // 2. Lazily allocate up to the hard cap
        if (slots.size < maxVoices) {
            val handle = createVoice() ?: return slots.minByOrNull { it.busyUntilNs }
            val created = VoiceSlot(handle)
            slots.add(created)
            return created
        }
        // 3. Steal the oldest active voice when at polyphony cap
        return slots.minByOrNull { it.busyUntilNs }
    }

    fun stopAll() {
        for (slot in slots) {
            runCatching { stopVoice(slot.handle) }
            slot.busyUntilNs = 0L
        }
    }

    fun releaseAll() {
        released = true
        for (slot in slots) {
            runCatching { stopVoice(slot.handle) }
            runCatching { releaseVoice(slot.handle) }
        }
        slots.clear()
    }
}

/**
 * Lightweight 100% offline procedural PCM sound synthesizer backed by a bounded pool of
 * reusable [AudioTrack] voices. Zero external audio assets required; runs off the GL and main threads.
 */
class ProceduralAudioEngine {
    companion object {
        const val MAX_VOICES = 8
        private const val SAMPLE_RATE = 22050
        // Longest clip is synthBossHorn (0.72s @ 22050Hz = 15,876 shorts = 31,752 bytes)
        private const val MIN_POOL_BUFFER_BYTES = 36_864
    }

    @Volatile var enabled: Boolean = true

    private val released = AtomicBoolean(false)
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "VoidCraft-Audio").apply { isDaemon = true }
    }

    private class SoundBank(
        val hitBuffers: Map<SoundKind, ShortArray>,
        val breakBuffers: Map<SoundKind, ShortArray>,
        val pickupBuffer: ShortArray,
        val placeBuffer: ShortArray,
        val craftBuffer: ShortArray,
        val swordBuffer: ShortArray,
        val hurtBuffer: ShortArray,
        val levelUpBuffer: ShortArray,
        val bossHornBuffer: ShortArray,
        val upgradeBuffer: ShortArray,
        val chestBuffer: ShortArray,
        val explosionBuffer: ShortArray,
        val fuseHissBuffer: ShortArray,
        val doorToggleBuffer: ShortArray,
        val leverClickBuffer: ShortArray,
        val slimeBounceBuffer: ShortArray,
        val splashChimeBuffer: ShortArray,
    )

    @Volatile
    private var bank: SoundBank? = null

    @Volatile
    private var jukeboxTrackNum = 0
    private var jukeboxThread: Thread? = null

    private val voicePool = AudioVoicePool(
        maxVoices = MAX_VOICES,
        sampleRate = SAMPLE_RATE,
        createVoice = ::createStreamTrack,
        playOnVoice = ::writeAndPlayTrack,
        stopVoice = ::stopAndFlushTrack,
        releaseVoice = { track -> track.release() },
    )

    init {
        // Synthesize PCM buffers off the main thread so cold startup never delays the first frame.
        executor.execute {
            runCatching {
                val hits = HashMap<SoundKind, ShortArray>(SoundKind.entries.size)
                val breaks = HashMap<SoundKind, ShortArray>(SoundKind.entries.size)
                for (kind in SoundKind.entries) {
                    hits[kind] = synthBlockHit(kind, isBreak = false)
                    breaks[kind] = synthBlockHit(kind, isBreak = true)
                }
                bank = SoundBank(
                    hitBuffers = hits,
                    breakBuffers = breaks,
                    pickupBuffer = synthToneSweep(520f, 1080f, 0.09f, 0.25f),
                    placeBuffer = synthNoisePop(210f, 0.08f, 0.34f),
                    craftBuffer = synthChord(floatArrayOf(523.25f, 659.25f, 783.99f), 0.19f, 0.22f),
                    swordBuffer = synthSwordSlash(),
                    hurtBuffer = synthToneSweep(190f, 65f, 0.18f, 0.42f),
                    levelUpBuffer = synthArpeggio(floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f), 0.085f, 0.24f),
                    bossHornBuffer = synthBossHorn(),
                    upgradeBuffer = synthArpeggio(floatArrayOf(392f, 523.25f, 659.25f, 987.77f), 0.11f, 0.28f),
                    chestBuffer = synthArpeggio(floatArrayOf(587.33f, 739.99f, 880f, 1174.66f), 0.07f, 0.25f),
                    explosionBuffer = synthExplosion(),
                    fuseHissBuffer = synthFuseHiss(),
                    doorToggleBuffer = synthToneSweep(280f, 180f, 0.11f, 0.28f),
                    leverClickBuffer = synthNoisePop(460f, 0.05f, 0.26f),
                    slimeBounceBuffer = synthToneSweep(160f, 440f, 0.16f, 0.30f),
                    splashChimeBuffer = synthArpeggio(floatArrayOf(783.99f, 1046.5f), 0.09f, 0.26f),
                )
            }
        }
    }

    fun playHit(kind: SoundKind) = playWith { it.hitBuffers[kind] ?: it.placeBuffer }
    fun playBreak(kind: SoundKind) = playWith { it.breakBuffers[kind] ?: it.placeBuffer }
    fun playPickup() = playWith { it.pickupBuffer }
    fun playPlace() = playWith { it.placeBuffer }
    fun playCraft() = playWith { it.craftBuffer }
    fun playSword() = playWith { it.swordBuffer }
    fun playHurt() = playWith { it.hurtBuffer }
    fun playLevelUp() = playWith { it.levelUpBuffer }
    fun playBossHorn() = playWith { it.bossHornBuffer }
    fun playUpgrade() = playWith { it.upgradeBuffer }
    fun playChest() = playWith { it.chestBuffer }
    fun playExplosion() = playWith { it.explosionBuffer }
    fun playFuseHiss() = playWith { it.fuseHissBuffer }
    fun playDoorToggle() = playWith { it.doorToggleBuffer }
    fun playLeverClick() = playWith { it.leverClickBuffer }
    fun playSlimeBounce() = playWith { it.slimeBounceBuffer }
    fun playSplashChime() = playWith { it.splashChimeBuffer }

    fun playJukeboxTrack(track: Int) {
        stopJukebox()
        if (track <= 0 || released.get()) return
        jukeboxTrackNum = track
        val notes = jukeboxScaleForTrack(track)
        val worker = Thread({
            var trackAudio: AudioTrack? = null
            try {
                trackAudio = createStreamTrack() ?: return@Thread
                trackAudio.play()
                var step = 0
                while (jukeboxTrackNum == track && !released.get()) {
                    if (enabled) {
                        val freq = notes[step % notes.size]
                        val chunk = synthChiptuneNote(freq, 0.22f, 0.16f)
                        trackAudio.write(chunk, 0, chunk.size)
                    } else {
                        Thread.sleep(100)
                    }
                    step++
                }
            } catch (_: Throwable) {
            } finally {
                runCatching {
                    trackAudio?.pause()
                    trackAudio?.flush()
                    trackAudio?.stop()
                    trackAudio?.release()
                }
            }
        }, "VoidCraft-Jukebox").apply { isDaemon = true }
        jukeboxThread = worker
        worker.start()
    }

    fun stopJukebox() {
        jukeboxTrackNum = 0
        jukeboxThread = null
    }

    private fun playWith(select: (SoundBank) -> ShortArray) {
        if (!enabled || released.get()) return
        val current = bank ?: return
        play(select(current))
    }

    private fun play(pcm: ShortArray) {
        if (!enabled || released.get()) return
        runCatching {
            executor.execute {
                if (!enabled || released.get()) return@execute
                runCatching { voicePool.play(pcm) }
            }
        }
    }

    private fun createStreamTrack(): AudioTrack? = runCatching {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(0)
        val bufferBytes = maxOf(minBuf, MIN_POOL_BUFFER_BYTES)
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }.getOrNull()

    private fun writeAndPlayTrack(track: AudioTrack, pcm: ShortArray) {
        if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
            track.pause()
            track.flush()
        } else if (track.playState == AudioTrack.PLAYSTATE_PAUSED) {
            track.flush()
        }
        track.write(pcm, 0, pcm.size, AudioTrack.WRITE_NON_BLOCKING)
        track.play()
    }

    private fun stopAndFlushTrack(track: AudioTrack) {
        if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
            track.pause()
        }
        track.flush()
        track.stop()
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        stopJukebox()
        runCatching {
            executor.execute { voicePool.releaseAll() }
        }
        executor.shutdown()
    }

    private fun synthBlockHit(kind: SoundKind, isBreak: Boolean): ShortArray {
        val dur = if (isBreak) 0.13f else 0.065f
        val baseFreq = when (kind) {
            SoundKind.GRASS -> if (isBreak) 180f else 140f
            SoundKind.WOOD -> if (isBreak) 260f else 220f
            SoundKind.STONE -> if (isBreak) 150f else 120f
            SoundKind.SAND -> if (isBreak) 310f else 240f
            SoundKind.GLASS -> if (isBreak) 1150f else 880f
            SoundKind.ORE -> if (isBreak) 460f else 390f
            SoundKind.CHEST -> 340f
            SoundKind.ALTAR -> 290f
        }
        val noiseMix = when (kind) {
            SoundKind.SAND, SoundKind.GRASS -> 0.65f
            SoundKind.GLASS -> 0.45f
            else -> 0.35f
        }
        val len = (SAMPLE_RATE * dur).toInt()
        val out = ShortArray(len)
        val rng = Random(kind.ordinal * 31 + if (isBreak) 7 else 1)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp((-t / (dur * 0.35f)).toDouble()).toFloat()
            val pitch = baseFreq * (1f - 0.35f * (i.toFloat() / len))
            phase += 2.0 * PI * pitch / SAMPLE_RATE
            val tone = sin(phase).toFloat()
            val noise = rng.nextFloat() * 2f - 1f
            val s = (tone * (1f - noiseMix) + noise * noiseMix) * env * (if (isBreak) 0.38f else 0.24f)
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthNoisePop(freq: Float, dur: Float, vol: Float): ShortArray {
        val len = (SAMPLE_RATE * dur).toInt()
        val out = ShortArray(len)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp((-t / (dur * 0.3f)).toDouble()).toFloat()
            val f = freq * (1f + 0.6f * (1f - i.toFloat() / len))
            phase += 2.0 * PI * f / SAMPLE_RATE
            val s = (sin(phase).toFloat() * 0.8f + (Random.nextFloat() - 0.5f) * 0.4f) * env * vol
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthToneSweep(f0: Float, f1: Float, dur: Float, vol: Float): ShortArray {
        val len = (SAMPLE_RATE * dur).toInt()
        val out = ShortArray(len)
        var phase = 0.0
        for (i in 0 until len) {
            val p = i.toFloat() / len
            val env = sin(p * PI).toFloat()
            val f = f0 + (f1 - f0) * p
            phase += 2.0 * PI * f / SAMPLE_RATE
            val s = sin(phase).toFloat() * env * vol
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthSwordSlash(): ShortArray {
        val dur = 0.14f
        val len = (SAMPLE_RATE * dur).toInt()
        val out = ShortArray(len)
        var phase = 0.0
        for (i in 0 until len) {
            val p = i.toFloat() / len
            val env = (1f - p) * (1f - p)
            val f = 520f - 360f * p
            phase += 2.0 * PI * f / SAMPLE_RATE
            val s = (sin(phase).toFloat() * 0.45f + (Random.nextFloat() * 2f - 1f) * 0.55f) * env * 0.34f
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthChord(freqs: FloatArray, dur: Float, vol: Float): ShortArray {
        val len = (SAMPLE_RATE * dur).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp((-t / (dur * 0.45f)).toDouble()).toFloat()
            var acc = 0f
            for (f in freqs) acc += sin(2.0 * PI * f * t).toFloat()
            val s = (acc / freqs.size) * env * vol
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthArpeggio(notes: FloatArray, noteDur: Float, vol: Float): ShortArray {
        val noteLen = (SAMPLE_RATE * noteDur).toInt()
        val out = ShortArray(noteLen * notes.size)
        for (n in notes.indices) {
            val f = notes[n]
            for (i in 0 until noteLen) {
                val t = i.toFloat() / SAMPLE_RATE
                val env = exp((-t / (noteDur * 0.55f)).toDouble()).toFloat()
                val s = sin(2.0 * PI * f * t).toFloat() * env * vol
                out[n * noteLen + i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            }
        }
        return out
    }

    private fun synthBossHorn(): ShortArray {
        val dur = 0.72f
        val len = (SAMPLE_RATE * dur).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val p = i.toFloat() / len
            val t = i.toFloat() / SAMPLE_RATE
            val attack = (p / 0.12f).coerceAtMost(1f)
            val release = ((1f - p) / 0.35f).coerceAtMost(1f)
            val env = attack * release
            val f = 110f - 18f * p
            val wave = sin(2.0 * PI * f * t).toFloat() * 0.6f +
                sin(2.0 * PI * f * 1.5 * t).toFloat() * 0.3f +
                sin(2.0 * PI * f * 2.0 * t).toFloat() * 0.18f
            val s = wave * env * 0.42f
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthExplosion(): ShortArray {
        val dur = 0.48f
        val len = (SAMPLE_RATE * dur).toInt()
        val out = ShortArray(len)
        val rng = Random(4411)
        var phase = 0.0
        for (i in 0 until len) {
            val p = i.toFloat() / len
            val env = exp((-p * 4.5).toDouble()).toFloat()
            val f = 95f - 65f * p
            phase += 2.0 * PI * f / SAMPLE_RATE
            val sub = sin(phase).toFloat()
            val noise = rng.nextFloat() * 2f - 1f
            val s = (sub * 0.45f + noise * 0.65f) * env * 0.55f
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthFuseHiss(): ShortArray {
        val dur = 0.24f
        val len = (SAMPLE_RATE * dur).toInt()
        val out = ShortArray(len)
        val rng = Random(7721)
        for (i in 0 until len) {
            val p = i.toFloat() / len
            val env = sin(p * PI).toFloat()
            val s = (rng.nextFloat() * 2f - 1f) * env * 0.24f
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthChiptuneNote(freq: Float, dur: Float, vol: Float): ShortArray {
        val len = (SAMPLE_RATE * dur).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val p = i.toFloat() / len
            val env = (p / 0.05f).coerceAtMost(1f) * ((1f - p) / 0.45f).coerceAtMost(1f)
            val square = if (sin(2.0 * PI * freq * t) >= 0.0) 1f else -1f
            val tri = sin(2.0 * PI * (freq * 0.5f) * t).toFloat()
            val s = (square * 0.45f + tri * 0.55f) * env * vol
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun jukeboxScaleForTrack(track: Int): FloatArray = when (track) {
        1 -> floatArrayOf(523.25f, 659.25f, 783.99f, 659.25f, 587.33f, 698.46f, 880f, 698.46f)
        2 -> floatArrayOf(329.63f, 392.00f, 440.00f, 392.00f, 293.66f, 392.00f, 493.88f, 392.00f)
        3 -> floatArrayOf(440.00f, 523.25f, 659.25f, 783.99f, 659.25f, 523.25f, 587.33f, 659.25f)
        4 -> floatArrayOf(220.00f, 261.63f, 293.66f, 311.13f, 293.66f, 261.63f, 220.00f, 196.00f)
        else -> floatArrayOf(392.00f, 493.88f, 587.33f, 739.99f, 587.33f, 493.88f, 440.00f, 587.33f)
    }
}
