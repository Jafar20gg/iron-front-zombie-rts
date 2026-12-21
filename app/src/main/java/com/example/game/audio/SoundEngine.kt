package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.data.SoundEffect
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class SoundEngine {
    private val sampleRate = 22050
    private val executor = Executors.newFixedThreadPool(4)
    private val cache = mutableMapOf<SoundEffect, ShortArray>()
    private val lastPlayed = mutableMapOf<SoundEffect, Long>()

    @Volatile
    var muted: Boolean = false

    @Volatile
    private var released = false

    init {
        executor.execute { precomputeAll() }
    }

    private fun precomputeAll() {
        cache[SoundEffect.CANNON] = synthBoom(0.28f, 115f, 36f, 0.72f)
        cache[SoundEffect.HEAVY_CANNON] = synthBoom(0.42f, 88f, 24f, 0.88f)
        cache[SoundEffect.MG_BURST] = synthBurst(0.11f, 0.42f)
        cache[SoundEffect.ROCKET_WHOOSH] = synthWhoosh(0.55f, 0.55f)
        cache[SoundEffect.EXPLOSION_SMALL] = synthExplosion(0.38f, 0.62f)
        cache[SoundEffect.EXPLOSION_BIG] = synthExplosion(0.75f, 0.90f)
        cache[SoundEffect.PLANE_FLYBY] = synthFlyby(1.1f, 0.52f)
        cache[SoundEffect.UI_CLICK] = synthTone(0.055f, 680f, 520f, 0.28f)
        cache[SoundEffect.ORDER_MOVE] = synthTone(0.09f, 520f, 760f, 0.30f)
        cache[SoundEffect.BUILD_PLACE] = synthChord(0.18f, floatArrayOf(220f, 330f), 0.36f)
        cache[SoundEffect.FLAG_CAPTURE] = synthArpeggio(floatArrayOf(440f, 554f, 659f), 0.11f, 0.4f)
        cache[SoundEffect.UPGRADE_DONE] = synthArpeggio(floatArrayOf(392f, 523f, 784f), 0.09f, 0.4f)
        cache[SoundEffect.VICTORY] = synthArpeggio(floatArrayOf(392f, 494f, 587f, 784f), 0.18f, 0.55f)
        cache[SoundEffect.DEFEAT] = synthArpeggio(floatArrayOf(330f, 294f, 247f, 196f), 0.22f, 0.55f)
    }

    fun play(effect: SoundEffect) {
        if (muted || released) return
        val now = System.currentTimeMillis()
        val minGap = when (effect) {
            SoundEffect.MG_BURST -> 110L
            SoundEffect.CANNON -> 95L
            SoundEffect.EXPLOSION_SMALL -> 120L
            else -> 40L
        }
        val prev = lastPlayed[effect] ?: 0L
        if (now - prev < minGap) return
        lastPlayed[effect] = now

        val samples = cache[effect] ?: return
        executor.execute {
            if (released || muted) return@execute
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((samples.size * 1000L / sampleRate) + 45L)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Ignore transient audio device errors
            }
        }
    }

    fun release() {
        released = true
        executor.shutdownNow()
    }

    private fun synthBoom(dur: Float, fStart: Float, fEnd: Float, amp: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(12)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val freq = fStart + (fEnd - fStart) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 6.5f)
            val noise = (rng.nextFloat() * 2f - 1f) * exp(-t * 14f) * 0.65f
            val s = (sin(phase).toFloat() * 0.7f + noise) * env * amp
            out[i] = (s.coerceIn(-1f, 1f) * 32000f).toInt().toShort()
        }
        return out
    }

    private fun synthBurst(dur: Float, amp: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(24)
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val pulse = if ((i / 620) % 2 == 0) 1f else 0.15f
            val env = exp(-t * 4f) * pulse
            val s = (rng.nextFloat() * 2f - 1f) * env * amp
            out[i] = (s.coerceIn(-1f, 1f) * 32000f).toInt().toShort()
        }
        return out
    }

    private fun synthWhoosh(dur: Float, amp: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(36)
        var lp = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val env = sin(t * PI).toFloat()
            val white = rng.nextFloat() * 2f - 1f
            val cutoff = 0.08f + 0.35f * (1f - t)
            lp += (white - lp) * cutoff
            val whistle = sin(2.0 * PI * (380.0 - t * 180.0) * i / sampleRate).toFloat() * 0.18f
            val s = (lp * 1.4f + whistle) * env * amp
            out[i] = (s.coerceIn(-1f, 1f) * 32000f).toInt().toShort()
        }
        return out
    }

    private fun synthExplosion(dur: Float, amp: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(48)
        var lp = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val env = exp(-t * 4.2f)
            val white = rng.nextFloat() * 2f - 1f
            lp += (white - lp) * 0.16f
            val sub = sin(2.0 * PI * (60.0 - t * 32.0) * i / sampleRate).toFloat() * 0.55f
            val s = (lp * 1.5f + sub) * env * amp
            out[i] = (s.coerceIn(-1f, 1f) * 32000f).toInt().toShort()
        }
        return out
    }

    private fun synthFlyby(dur: Float, amp: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(64)
        var lp = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val env = sin(t * PI).toFloat()
            val prop = sin(2.0 * PI * (125.0 - t * 48.0) * i / sampleRate).toFloat() * 0.35f
            val white = rng.nextFloat() * 2f - 1f
            lp += (white - lp) * 0.12f
            val s = (prop + lp * 0.9f) * env * amp
            out[i] = (s.coerceIn(-1f, 1f) * 32000f).toInt().toShort()
        }
        return out
    }

    private fun synthTone(dur: Float, f0: Float, f1: Float, amp: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val f = f0 + (f1 - f0) * t
            phase += 2.0 * PI * f / sampleRate
            val env = exp(-t * 9f)
            val s = sin(phase).toFloat() * env * amp
            out[i] = (s.coerceIn(-1f, 1f) * 32000f).toInt().toShort()
        }
        return out
    }

    private fun synthChord(dur: Float, freqs: FloatArray, amp: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / n
            var sum = 0f
            for (f in freqs) sum += sin(2.0 * PI * f * i / sampleRate).toFloat()
            val env = exp(-t * 6f)
            val s = (sum / freqs.size) * env * amp
            out[i] = (s.coerceIn(-1f, 1f) * 32000f).toInt().toShort()
        }
        return out
    }

    private fun synthArpeggio(freqs: FloatArray, noteDur: Float, amp: Float): ShortArray {
        val perNote = (sampleRate * noteDur).toInt()
        val out = ShortArray(perNote * freqs.size)
        freqs.forEachIndexed { idx, f ->
            val offset = idx * perNote
            for (i in 0 until perNote) {
                val t = i.toFloat() / perNote
                val env = exp(-t * 5.2f)
                val s = sin(2.0 * PI * f * i / sampleRate).toFloat() * env * amp
                out[offset + i] = (s.coerceIn(-1f, 1f) * 32000f).toInt().toShort()
            }
        }
        return out
    }
}
