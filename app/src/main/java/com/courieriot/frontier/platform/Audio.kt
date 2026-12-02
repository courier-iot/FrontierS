package com.courieriot.frontier.platform

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.courieriot.frontier.game.Sfx
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Tiny chiptune engine: every sound effect and all music are synthesized in code
 * (square / triangle / noise voices) and mixed into one streaming AudioTrack.
 */
class Audio {
    private val rate = 22050
    @Volatile var sfxVol = 0.7f
    @Volatile var musicVol = 0.45f
    @Volatile var theme = 0

    private val sounds: Map<Sfx, ShortArray> = Sfx.values().associateWith { synth(it) }
    private val lock = Any()
    private val voices = ArrayList<IntArray>() // [sfx ordinal, position]
    private var thread: Thread? = null
    @Volatile private var running = false

    fun play(s: Sfx) {
        if (sfxVol <= 0.01f) return
        synchronized(lock) {
            // don't stack the same sound more than 3 times
            if (voices.count { it[0] == s.ordinal } >= 3) return
            if (voices.size >= 12) voices.removeAt(0)
            voices.add(intArrayOf(s.ordinal, 0))
        }
    }

    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "frontier-audio").also {
            it.priority = Thread.MAX_PRIORITY
            it.start()
        }
    }

    fun stop() {
        running = false
        thread?.join(300)
        thread = null
    }

    private fun loop() {
        val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(max(minBuf, 4096))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            running = false
            return
        }
        track.play()
        val buf = ShortArray(512)
        val sfxArr = Sfx.values()
        while (running) {
            for (i in buf.indices) {
                var mix = music() * musicVol
                synchronized(lock) {
                    val it = voices.iterator()
                    while (it.hasNext()) {
                        val v = it.next()
                        val pcm = sounds.getValue(sfxArr[v[0]])
                        if (v[1] >= pcm.size) { it.remove(); continue }
                        mix += pcm[v[1]] / 32768f * sfxVol
                        v[1]++
                    }
                }
                buf[i] = (mix.coerceIn(-1f, 1f) * 30000f).toInt().toShort()
            }
            track.write(buf, 0, buf.size)
        }
        track.stop()
        track.release()
    }

    // =================================================================
    //  music sequencer
    // =================================================================

    private class Theme(
        val bpm: Int,
        val root: Int,
        val scale: IntArray,
        val lead: IntArray,
        val bass: IntArray,
        val drums: String, // k = kick, s = snare, h = hat, . = rest
    )

    private val themes = listOf(
        // 0 town: calm, major
        Theme(
            92, 60, intArrayOf(0, 2, 4, 7, 9, 12, 14, 16),
            intArrayOf(4, -1, 3, -1, 2, -1, 4, -1, 5, -1, 4, 3, 2, -1, -1, -1, 2, -1, 3, -1, 4, -1, 2, -1, 1, -1, 2, -1, 0, -1, -1, -1),
            intArrayOf(0, -1, -1, -1, 3, -1, -1, -1, 4, -1, -1, -1, 3, -1, -1, -1),
            "k...h...k...h...k...h...k.h.h...",
        ),
        // 1 fields: upbeat adventure
        Theme(
            128, 57, intArrayOf(0, 2, 3, 5, 7, 8, 10, 12),
            intArrayOf(0, -1, 2, 4, -1, 4, 5, -1, 4, -1, 2, -1, 3, 2, 0, -1, 0, -1, 2, 4, -1, 6, 7, -1, 6, -1, 4, -1, 2, -1, -1, -1),
            intArrayOf(0, -1, 0, -1, 5, -1, 5, -1, 3, -1, 3, -1, 4, -1, 4, -1),
            "k.h.s.h.k.h.s.h.k.h.s.h.k.k.s.hh",
        ),
        // 2 caves: eerie, sparse
        Theme(
            96, 50, intArrayOf(0, 1, 3, 5, 7, 8, 10, 12),
            intArrayOf(4, -1, -1, 3, -1, -1, 1, -1, -1, -1, 0, -1, -1, -1, -1, -1, 4, -1, -1, 5, -1, -1, 6, -1, 5, -1, 4, -1, -1, -1, -1, -1),
            intArrayOf(0, -1, -1, -1, -1, -1, -1, -1, 1, -1, -1, -1, -1, -1, -1, -1),
            "k.......h.......k.....h.....h...",
        ),
        // 3 boss: driving
        Theme(
            150, 52, intArrayOf(0, 1, 3, 5, 6, 8, 10, 12),
            intArrayOf(0, 0, 3, 0, 4, 0, 3, 1, 0, 0, 3, 0, 5, 4, 3, 1, 0, 0, 3, 0, 4, 0, 6, 5, 7, 6, 5, 4, 3, 2, 1, -1),
            intArrayOf(0, 0, 0, 0, 1, 1, 0, 0, 0, 0, 0, 0, 5, 5, 4, 4),
            "k.s.k.s.kks.k.s.k.s.k.s.kks.ssss",
        ),
    )

    private var sample = 0L
    private var leadFreq = 0.0
    private var leadEnv = 0.0
    private var bassFreq = 0.0
    private var bassEnv = 0.0
    private var drumKind = ' '
    private var drumEnv = 0.0
    private var phaseL = 0.0
    private var phaseB = 0.0
    private var phaseK = 0.0
    private var lastStep = -1
    private var noise = 1

    private fun midi(n: Int): Double = 440.0 * 2.0.pow((n - 69) / 12.0)

    private fun music(): Float {
        if (musicVol <= 0.01f) return 0f
        val t = themes[theme.coerceIn(0, themes.size - 1)]
        val samplesPerStep = rate * 60 / t.bpm / 4
        val step = (sample / samplesPerStep).toInt()
        sample++
        if (step != lastStep) {
            lastStep = step
            val ls = t.lead[step % t.lead.size]
            if (ls >= 0) { leadFreq = midi(t.root + 12 + t.scale[ls % t.scale.size]); leadEnv = 1.0 }
            val bs = t.bass[step % t.bass.size]
            if (bs >= 0) { bassFreq = midi(t.root - 12 + t.scale[bs % t.scale.size]); bassEnv = 1.0 }
            val d = t.drums[step % t.drums.length]
            if (d != '.') { drumKind = d; drumEnv = 1.0; phaseK = 0.0 }
        }
        // lead: 25% pulse
        phaseL = (phaseL + leadFreq / rate) % 1.0
        val lead = (if (phaseL < 0.25) 1.0 else -1.0) * leadEnv * 0.16
        leadEnv *= 0.99975
        // bass: triangle
        phaseB = (phaseB + bassFreq / rate) % 1.0
        val tri = (if (phaseB < 0.5) phaseB * 4 - 1 else 3 - phaseB * 4) * bassEnv * 0.28
        bassEnv *= 0.99985
        // drums
        var drum = 0.0
        if (drumEnv > 0.001) {
            when (drumKind) {
                'k' -> {
                    val f = 50 + 120 * drumEnv
                    phaseK += f / rate
                    drum = sin(phaseK * 2 * PI) * drumEnv * 0.5
                    drumEnv *= 0.9992
                }
                's' -> { drum = nextNoise() * drumEnv * 0.25; drumEnv *= 0.9985 }
                'h' -> { drum = nextNoise() * drumEnv * 0.10; drumEnv *= 0.996 }
            }
        }
        return (lead + tri + drum).toFloat()
    }

    private fun nextNoise(): Double {
        // 15-bit LFSR like old consoles
        val bit = (noise xor (noise shr 1)) and 1
        noise = (noise shr 1) or (bit shl 14)
        return if (noise and 1 == 0) 1.0 else -1.0
    }

    // =================================================================
    //  sound effects
    // =================================================================

    private enum class Wave { SQUARE, TRI, NOISE, SINE }

    private fun tone(f0: Double, f1: Double, secs: Double, wave: Wave, vol: Double, decay: Double = 6.0): ShortArray {
        val n = (secs * rate).toInt()
        val out = ShortArray(n)
        var ph = 0.0
        val rnd = Random(7)
        var hold = 0.0
        for (i in 0 until n) {
            val k = i.toDouble() / n
            val f = f0 + (f1 - f0) * k
            ph = (ph + f / rate) % 1.0
            val v = when (wave) {
                Wave.SQUARE -> if (ph < 0.5) 1.0 else -1.0
                Wave.TRI -> if (ph < 0.5) ph * 4 - 1 else 3 - ph * 4
                Wave.SINE -> sin(ph * 2 * PI)
                Wave.NOISE -> {
                    if (i % max(1, (rate / max(f, 1.0)).toInt()) == 0) hold = rnd.nextDouble() * 2 - 1
                    hold
                }
            }
            val env = exp(-k * decay) * min(1.0, i / 40.0)
            out[i] = (v * env * vol * 32767).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun mix(vararg parts: ShortArray): ShortArray {
        val n = parts.maxOf { it.size }
        val out = ShortArray(n)
        for (i in 0 until n) {
            var s = 0
            for (p in parts) if (i < p.size) s += p[i]
            out[i] = s.coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun seq(vararg parts: ShortArray): ShortArray {
        val out = ShortArray(parts.sumOf { it.size })
        var o = 0
        for (p in parts) { p.copyInto(out, o); o += p.size }
        return out
    }

    private fun synth(s: Sfx): ShortArray = when (s) {
        Sfx.HIT -> mix(tone(4000.0, 2000.0, 0.06, Wave.NOISE, 0.35), tone(180.0, 90.0, 0.07, Wave.SQUARE, 0.2))
        Sfx.CRIT -> mix(tone(600.0, 1000.0, 0.12, Wave.SQUARE, 0.25), tone(6000.0, 3000.0, 0.08, Wave.NOISE, 0.3))
        Sfx.SHOOT -> mix(tone(6000.0, 1500.0, 0.08, Wave.NOISE, 0.3), tone(900.0, 300.0, 0.08, Wave.SQUARE, 0.18))
        Sfx.CAST -> tone(300.0, 900.0, 0.18, Wave.TRI, 0.4, 4.0)
        Sfx.SLASH -> tone(3000.0, 8000.0, 0.1, Wave.NOISE, 0.32, 5.0)
        Sfx.PICKUP -> seq(tone(880.0, 880.0, 0.05, Wave.SQUARE, 0.18, 2.0), tone(1320.0, 1320.0, 0.07, Wave.SQUARE, 0.18, 3.0))
        Sfx.COIN -> seq(tone(1320.0, 1320.0, 0.04, Wave.SQUARE, 0.15, 1.0), tone(1760.0, 1760.0, 0.09, Wave.SQUARE, 0.15, 4.0))
        Sfx.LEVEL -> seq(
            tone(523.0, 523.0, 0.08, Wave.SQUARE, 0.2, 1.0), tone(659.0, 659.0, 0.08, Wave.SQUARE, 0.2, 1.0),
            tone(784.0, 784.0, 0.08, Wave.SQUARE, 0.2, 1.0), tone(1046.0, 1046.0, 0.25, Wave.SQUARE, 0.22, 3.0),
        )
        Sfx.HURT -> tone(220.0, 70.0, 0.16, Wave.SQUARE, 0.3, 4.0)
        Sfx.PORTAL -> tone(200.0, 1400.0, 0.35, Wave.TRI, 0.4, 3.0)
        Sfx.CRAFT -> mix(tone(5000.0, 5000.0, 0.05, Wave.NOISE, 0.3), seq(tone(500.0, 500.0, 0.06, Wave.SQUARE, 0.15, 1.0), tone(750.0, 750.0, 0.12, Wave.SQUARE, 0.15, 3.0)))
        Sfx.SKILL -> mix(tone(400.0, 1200.0, 0.22, Wave.SQUARE, 0.18, 3.0), tone(200.0, 600.0, 0.22, Wave.TRI, 0.3, 3.0))
        Sfx.BOOM -> mix(tone(800.0, 200.0, 0.5, Wave.NOISE, 0.45, 4.0), tone(90.0, 40.0, 0.5, Wave.SINE, 0.5, 3.0))
        Sfx.DEATH -> tone(420.0, 90.0, 0.14, Wave.SQUARE, 0.18, 4.0)
        Sfx.UI -> tone(1000.0, 1000.0, 0.03, Wave.SQUARE, 0.12, 2.0)
        Sfx.QUEST -> seq(
            tone(784.0, 784.0, 0.08, Wave.SQUARE, 0.18, 1.0), tone(1046.0, 1046.0, 0.08, Wave.SQUARE, 0.18, 1.0),
            tone(1318.0, 1318.0, 0.08, Wave.SQUARE, 0.18, 1.0), tone(1568.0, 1568.0, 0.3, Wave.TRI, 0.3, 3.0),
        )
    }
}
