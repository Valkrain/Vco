package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.core.SoundKind
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight 100% offline procedural PCM sound synthesizer.
 * Zero external audio assets required; runs off the GL and main threads.
 */
class ProceduralAudioEngine {
    @Volatile var enabled: Boolean = true

    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()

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
    )

    @Volatile
    private var bank: SoundBank? = null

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

    private fun playWith(select: (SoundBank) -> ShortArray) {
        if (!enabled) return
        val current = bank ?: return
        play(select(current))
    }

    private fun play(pcm: ShortArray) {
        if (!enabled) return
        executor.execute {
            runCatching {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setNotificationMarkerPosition(pcm.size)
                track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                    override fun onMarkerReached(t: AudioTrack?) {
                        runCatching { t?.release() }
                    }
                    override fun onPeriodicNotification(t: AudioTrack?) = Unit
                })
                track.play()
            }
        }
    }

    fun release() {
        executor.shutdownNow()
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
        val len = (sampleRate * dur).toInt()
        val out = ShortArray(len)
        val rng = Random(kind.ordinal * 31 + if (isBreak) 7 else 1)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp((-t / (dur * 0.35f)).toDouble()).toFloat()
            val pitch = baseFreq * (1f - 0.35f * (i.toFloat() / len))
            phase += 2.0 * PI * pitch / sampleRate
            val tone = sin(phase).toFloat()
            val noise = rng.nextFloat() * 2f - 1f
            val s = (tone * (1f - noiseMix) + noise * noiseMix) * env * (if (isBreak) 0.38f else 0.24f)
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthNoisePop(freq: Float, dur: Float, vol: Float): ShortArray {
        val len = (sampleRate * dur).toInt()
        val out = ShortArray(len)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp((-t / (dur * 0.3f)).toDouble()).toFloat()
            val f = freq * (1f + 0.6f * (1f - i.toFloat() / len))
            phase += 2.0 * PI * f / sampleRate
            val s = (sin(phase).toFloat() * 0.8f + (Random.nextFloat() - 0.5f) * 0.4f) * env * vol
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthToneSweep(f0: Float, f1: Float, dur: Float, vol: Float): ShortArray {
        val len = (sampleRate * dur).toInt()
        val out = ShortArray(len)
        var phase = 0.0
        for (i in 0 until len) {
            val p = i.toFloat() / len
            val env = sin(p * PI).toFloat()
            val f = f0 + (f1 - f0) * p
            phase += 2.0 * PI * f / sampleRate
            val s = sin(phase).toFloat() * env * vol
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthSwordSlash(): ShortArray {
        val dur = 0.14f
        val len = (sampleRate * dur).toInt()
        val out = ShortArray(len)
        var phase = 0.0
        for (i in 0 until len) {
            val p = i.toFloat() / len
            val env = (1f - p) * (1f - p)
            val f = 520f - 360f * p
            phase += 2.0 * PI * f / sampleRate
            val s = (sin(phase).toFloat() * 0.45f + (Random.nextFloat() * 2f - 1f) * 0.55f) * env * 0.34f
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthChord(freqs: FloatArray, dur: Float, vol: Float): ShortArray {
        val len = (sampleRate * dur).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp((-t / (dur * 0.45f)).toDouble()).toFloat()
            var acc = 0f
            for (f in freqs) acc += sin(2.0 * PI * f * t).toFloat()
            val s = (acc / freqs.size) * env * vol
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthArpeggio(notes: FloatArray, noteDur: Float, vol: Float): ShortArray {
        val noteLen = (sampleRate * noteDur).toInt()
        val out = ShortArray(noteLen * notes.size)
        for (n in notes.indices) {
            val f = notes[n]
            for (i in 0 until noteLen) {
                val t = i.toFloat() / sampleRate
                val env = exp((-t / (noteDur * 0.55f)).toDouble()).toFloat()
                val s = sin(2.0 * PI * f * t).toFloat() * env * vol
                out[n * noteLen + i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            }
        }
        return out
    }

    private fun synthBossHorn(): ShortArray {
        val dur = 0.72f
        val len = (sampleRate * dur).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val p = i.toFloat() / len
            val t = i.toFloat() / sampleRate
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
}
