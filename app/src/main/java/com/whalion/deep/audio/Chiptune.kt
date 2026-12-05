package com.whalion.deep.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

enum class Sfx { CLICK, DIVE, CORRECT, WRONG, HEART, TICK, TIER, TIME, START }

/**
 * A small, fully offline synthesizer.
 *
 * The dive soundtrack is a warm lo-fi loop: electric-piano arpeggios over a
 * four-chord progression, a soft bass, a breathing pad, brushed drums and a
 * quiet ocean wash. It is deterministic per day, so the song belongs to the
 * dive instead of changing every launch. Every sound is generated on the
 * device; there are no audio assets to download and nothing licensed.
 */
object Chiptune {
    private const val RATE = 22050
    private var track: AudioTrack? = null
    private var worker: Thread? = null
    @Volatile private var running = false

    fun start(seed: String, enabled: Boolean) {
        stop()
        if (!enabled) return
        running = true
        worker = Thread {
            try {
                val pcm = renderLoop(seed)
                val bufferSize = pcm.size * 2
                var local: AudioTrack? = null
                try {
                    local = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(bufferSize)
                        .build()
                    val audio = local ?: return@Thread
                    track = audio
                    audio.write(pcm, 0, pcm.size)
                    audio.setLoopPoints(0, pcm.size, -1)
                    audio.setVolume(0.42f)
                    audio.play()
                    while (running) Thread.sleep(250)
                } finally {
                    local?.let {
                        runCatching { it.stop() }
                        runCatching { it.release() }
                    }
                    if (track === local) track = null
                }
            } catch (t: Throwable) {
                // Sound is decorative: silence is an acceptable outcome.
            }
        }.apply { isDaemon = true; start() }
    }

    fun stop() {
        running = false
        worker?.interrupt()
        worker = null
        runCatching { track?.stop() }
        runCatching { track?.release() }
        track = null
    }

    // ---------------------------------------------------------------------
    // Soundtrack
    // ---------------------------------------------------------------------

    private data class Chord(val notes: IntArray, val bass: Int, val arp: IntArray)

    private val progression = arrayOf(
        // Am7
        Chord(intArrayOf(57, 60, 64, 67), 45, intArrayOf(69, 72, 76, 79)),
        // Fmaj7
        Chord(intArrayOf(53, 57, 60, 64), 41, intArrayOf(65, 69, 72, 76)),
        // Cmaj7
        Chord(intArrayOf(52, 55, 59, 62), 36, intArrayOf(64, 67, 71, 74)),
        // G6
        Chord(intArrayOf(55, 59, 62, 64), 43, intArrayOf(67, 71, 74, 76)),
    )

    private fun midi(note: Int): Double = 440.0 * 2.0.pow((note - 69) / 12.0)

    private fun renderLoop(seed: String): ShortArray {
        val rng = Random(seed.hashCode())
        val bpm = 74.0
        val beat = RATE * 60.0 / bpm
        val step = (beat / 2.0).toInt()
        val steps = 32
        val total = step * steps
        val out = DoubleArray(total)

        // The seed chooses a gentle melodic personality, not random noise.
        val turn = rng.nextInt(3)
        val arpOffset = rng.nextInt(4)
        var padPhase = DoubleArray(4)
        var noiseState = 0.0
        var bassPhase = 0.0
        var bellPhase = 0.0

        for (i in 0 until total) {
            val t = i.toDouble() / RATE
            val stepIndex = i / step
            val inStep = (i % step).toDouble() / step
            val chordIndex = (stepIndex / 8) % progression.size
            val chord = progression[chordIndex]
            val chordPos = (stepIndex % 8) / 8.0

            // Breathing pad: two soft detuned triangles per chord tone.
            for (n in chord.notes.indices) {
                val f = midi(chord.notes[n])
                padPhase[n] += 2.0 * PI * f / RATE
                if (padPhase[n] > 2.0 * PI) padPhase[n] -= 2.0 * PI
                val p = padPhase[n] / (2.0 * PI)
                val tri = 4.0 * kotlin.math.abs(p - kotlin.math.floor(p + 0.5)) - 1.0
                val env = kotlin.math.min(chordPos * 9.0, 1.0) *
                    kotlin.math.min((1.0 - chordPos) * 9.0, 1.0)
                out[i] += tri * 0.0105 * env
            }

            // Rounded sub bass, one note per half bar.
            if (stepIndex % 2 == 0) {
                val bassNote = if (stepIndex % 8 == 6) chord.bass + 7 else chord.bass
                val local = (i % (step * 2)).toDouble() / (step * 2)
                val env = kotlin.math.min(local * 30.0, 1.0) * exp(-local * 3.8)
                bassPhase = 2.0 * PI * midi(bassNote) * t
                out[i] += sin(bassPhase) * 0.055 * env
                out[i] += sin(bassPhase * 2.0) * 0.012 * env
            }

            // Electric-piano arpeggio. Spaces make it breathe.
            if (i % step == 0 && stepIndex % 8 != 3) {
                val pattern = when (turn) {
                    0 -> intArrayOf(0, 2, 1, 3, 2, 1, 3, 2)
                    1 -> intArrayOf(0, 1, 2, 3, 2, 3, 1, 2)
                    else -> intArrayOf(2, 0, 3, 1, 2, 3, 0, 2)
                }
                val noteIndex = (pattern[(stepIndex + arpOffset) % pattern.size] + chordPos.toInt()) % 4
                val note = chord.arp[noteIndex]
                val f = midi(note)
                val duration = step / RATE.toDouble()
                for (k in 0 until step) {
                    val local = k.toDouble() / step
                    val age = k.toDouble() / RATE
                    val env = kotlin.math.min(age * 90.0, 1.0) *
                        exp(-age * 5.8) * (1.0 - local).coerceIn(0.0, 1.0)
                    val phase = 2.0 * PI * f * age
                    val fm = sin(phase * 2.0) * 0.55 * exp(-age * 7.0)
                    val voice = sin(phase + fm) + 0.28 * sin(phase * 2.0) + 0.12 * sin(phase * 3.0)
                    out[i + k] += voice * env * 0.042
                }
            }

            // A brushed snare on the backbeat and a quiet shaker everywhere.
            noiseState = noiseState * 0.82 + (rng.nextDouble() * 2.0 - 1.0) * 0.18
            val rawNoise = rng.nextDouble() * 2.0 - 1.0
            val highNoise = rawNoise - noiseState
            if (stepIndex % 8 == 4 && inStep < 0.22) {
                val env = exp(-inStep * 22.0) * (1.0 - inStep)
                out[i] += (highNoise * 0.6 + sin(2.0 * PI * 190.0 * t) * 0.4) * env * 0.030
            }
            if (inStep < 0.065) {
                val env = exp(-inStep * 90.0)
                out[i] += highNoise * env * 0.008
            }
            // Soft kick on the first beat of every bar.
            if (stepIndex % 8 == 0 && inStep < 0.25) {
                val env = exp(-inStep * 16.0) * (1.0 - inStep)
                out[i] += sin(2.0 * PI * (54.0 - inStep * 18.0) * t) * env * 0.095
            }

            // Low, slow ocean wash under everything.
            out[i] += noiseState * 0.008
        }

        // A bell-like answer chime is not part of the loop; keep the bed even.
        for (i in out.indices) {
            out[i] = out[i].coerceIn(-0.92, 0.92)
        }
        val pcm = ShortArray(total)
        for (i in out.indices) pcm[i] = (out[i] * Short.MAX_VALUE).toInt().toShort()
        return pcm
    }

    // ---------------------------------------------------------------------
    // Feedback
    // ---------------------------------------------------------------------

    private val lastSfx = HashMap<Sfx, Long>()

    fun sfx(kind: Sfx, enabled: Boolean, tier: Int = 3) {
        if (!enabled) return
        synchronized(lastSfx) {
            val now = System.currentTimeMillis()
            val gap = if (kind == Sfx.TICK) 120L else 45L
            if (now - (lastSfx[kind] ?: 0L) < gap) return
            lastSfx[kind] = now
        }
        Thread {
            runCatching {
                val pcm = renderSfx(kind, tier)
                var out: AudioTrack? = null
                try {
                    out = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(pcm.size * 2)
                        .build()
                    val audio = out ?: return@runCatching
                    audio.write(pcm, 0, pcm.size)
                    audio.setVolume(0.48f)
                    audio.play()
                    Thread.sleep((pcm.size * 1000L / RATE) + 90L)
                } finally {
                    out?.let {
                        runCatching { it.stop() }
                        runCatching { it.release() }
                    }
                }
            }
        }.apply { isDaemon = true; start() }
    }

    private fun renderSfx(kind: Sfx, tier: Int): ShortArray {
        val seconds = when (kind) {
            Sfx.CLICK -> 0.22
            Sfx.TICK -> 0.26
            Sfx.TIER -> 0.12
            Sfx.DIVE, Sfx.START -> 1.45
            Sfx.CORRECT -> if (tier >= 6) 2.0 else if (tier <= 2) 0.55 else 1.05
            Sfx.WRONG -> 0.55
            Sfx.HEART -> 0.85
            Sfx.TIME -> 0.95
        }
        val n = (RATE * seconds).toInt().coerceAtLeast(1)
        val out = DoubleArray(n)
        val rng = Random(kind.ordinal * 7919 + tier)

        fun addTone(
            start: Double,
            length: Double,
            freq: Double,
            amp: Double,
            decay: Double,
            wave: String = "sine",
        ) {
            val first = (start * RATE).toInt().coerceAtLeast(0)
            val count = (length * RATE).toInt().coerceAtLeast(1)
            var phase = 0.0
            for (k in 0 until count) {
                val idx = first + k
                if (idx >= n) break
                val t = k.toDouble() / RATE
                val u = k.toDouble() / count
                val attack = kotlin.math.min(t * 180.0, 1.0)
                val env = attack * exp(-t * decay) * (1.0 - u).coerceIn(0.0, 1.0)
                phase += 2.0 * PI * freq / RATE
                if (phase > 2.0 * PI) phase -= 2.0 * PI
                val p = phase / (2.0 * PI)
                val value = when (wave) {
                    "triangle" -> 4.0 * kotlin.math.abs(p - kotlin.math.floor(p + 0.5)) - 1.0
                    "square" -> if (p < 0.5) 1.0 else -1.0
                    else -> sin(phase)
                }
                out[idx] += value * env * amp
            }
        }

        fun addSlide(
            start: Double,
            length: Double,
            from: Double,
            to: Double,
            amp: Double,
            decay: Double,
            wave: String = "sine",
        ) {
            val first = (start * RATE).toInt().coerceAtLeast(0)
            val count = (length * RATE).toInt().coerceAtLeast(1)
            var phase = 0.0
            for (k in 0 until count) {
                val idx = first + k
                if (idx >= n) break
                val u = k.toDouble() / count
                val t = k.toDouble() / RATE
                val f = from * (to / from).pow(u)
                val attack = kotlin.math.min(t * 140.0, 1.0)
                val env = attack * exp(-t * decay) * (1.0 - u).coerceIn(0.0, 1.0)
                phase += 2.0 * PI * f / RATE
                if (phase > 2.0 * PI) phase -= 2.0 * PI
                val p = phase / (2.0 * PI)
                val value = when (wave) {
                    "triangle" -> 4.0 * kotlin.math.abs(p - kotlin.math.floor(p + 0.5)) - 1.0
                    "square" -> if (p < 0.5) 1.0 else -1.0
                    else -> sin(phase)
                }
                out[idx] += value * env * amp
            }
        }

        fun addNoise(
            start: Double,
            length: Double,
            amp: Double,
            decay: Double,
            lowpass: Double,
            lowpassTo: Double = lowpass,
            highpass: Double = 0.0,
        ) {
            val first = (start * RATE).toInt().coerceAtLeast(0)
            val count = (length * RATE).toInt().coerceAtLeast(1)
            var low = 0.0
            var highState = 0.0
            for (k in 0 until count) {
                val idx = first + k
                if (idx >= n) break
                val u = k.toDouble() / count
                val t = k.toDouble() / RATE
                val raw = rng.nextDouble() * 2.0 - 1.0
                val cutoff = lowpass * (lowpassTo / lowpass).pow(u)
                val alpha = (1.0 - exp(-2.0 * PI * cutoff / RATE)).coerceIn(0.001, 0.95)
                low += alpha * (raw - low)
                var value = low
                if (highpass > 0.0) {
                    val ha = 1.0 - exp(-2.0 * PI * highpass / RATE)
                    highState += ha * (value - highState)
                    value -= highState
                }
                val env = exp(-t * decay) * (1.0 - u).coerceIn(0.0, 1.0)
                out[idx] += value * env * amp
            }
        }

        fun begin() {
            addNoise(0.0, 1.1, 0.16, 1.5, 2000.0, 240.0)
            addSlide(0.0, 1.2, 110.0, 48.0, 0.24, 1.1)
            addTone(0.0, 0.5, 784.0, 0.085, 4.5, "triangle")
            addTone(0.22, 0.75, 523.0, 0.085, 3.5, "triangle")
        }

        fun submit() {
            addTone(0.0, 0.16, 1150.0, 0.12, 18.0)
        }

        fun reject() {
            addNoise(0.0, 0.22, 0.12, 12.0, 420.0)
            addSlide(0.0, 0.36, 150.0, 62.0, 0.16, 7.0)
        }

        fun tierCue() {
            addSlide(0.0, 0.09, 780.0, 1560.0, 0.09, 8.0, "triangle")
        }

        fun sink() {
            addTone(0.0, 0.7, 1150.0, 0.055, 3.2)
            addNoise(0.0, 1.3, 0.12, 1.8, 1400.0, 180.0)
            addSlide(0.0, 1.3, 300.0, 60.0, 0.07, 1.8)
        }

        fun smallLand() {
            addSlide(0.0, 0.25, 140.0, 70.0, 0.20, 9.0, "triangle")
            addNoise(0.0, 0.14, 0.07, 18.0, 500.0)
        }

        fun bigLand() {
            addSlide(0.0, 0.6, 80.0, 45.0, 0.27, 5.0)
            addNoise(0.02, 0.7, 0.12, 3.5, 900.0, 200.0)
            addTone(0.15, 0.4, 523.0, 0.065, 4.0, "triangle")
        }

        fun krillionLand() {
            addSlide(0.0, 1.2, 60.0, 40.0, 0.24, 2.5)
            listOf(784.0, 988.0, 1175.0, 1568.0).forEachIndexed { index, f ->
                addTone(index * 0.13, 0.7, f, 0.10, 3.6, "triangle")
            }
            addNoise(0.3, 1.4, 0.035, 2.0, 2500.0, 2500.0, highpass = 1200.0)
        }

        fun miss() {
            addSlide(0.0, 0.7, 220.0, 52.0, 0.18, 4.0)
            addNoise(0.05, 0.5, 0.10, 6.0, 400.0)
        }

        fun tickCue() {
            addTone(0.0, 0.07, 880.0, 0.12, 30.0)
            addTone(0.12, 0.05, 880.0, 0.045, 35.0)
        }

        fun surface() {
            addNoise(0.0, 1.6, 0.12, 1.2, 300.0, 3000.0)
            addSlide(0.0, 1.5, 80.0, 600.0, 0.06, 1.5)
        }

        when (kind) {
            Sfx.CLICK -> submit()
            Sfx.TICK -> tickCue()
            Sfx.TIER -> tierCue()
            Sfx.DIVE, Sfx.START -> begin()
            Sfx.CORRECT -> when {
                tier >= 6 -> krillionLand()
                tier <= 2 -> smallLand()
                else -> bigLand()
            }
            Sfx.WRONG -> reject()
            Sfx.HEART -> miss()
            Sfx.TIME -> miss()
        }
        for (i in out.indices) out[i] = out[i].coerceIn(-0.95, 0.95)
        val pcm = ShortArray(n)
        for (i in out.indices) pcm[i] = (out[i] * Short.MAX_VALUE).toInt().toShort()
        return pcm
    }
}
