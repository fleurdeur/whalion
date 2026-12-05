package com.whalion.deep.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class Sfx { CLICK, DIVE, CORRECT, WRONG, HEART, TICK, TIME, START }

/**
 * Tiny offline chiptune synthesizer. Each Atlas genre gets a deterministic
 * melody so the dive song changes with the region. No audio files, no network.
 */
object Chiptune {
    private var track: AudioTrack? = null
    private var worker: Thread? = null
    @Volatile private var running = false

    fun start(seed: String, enabled: Boolean) {
        stop()
        if (!enabled) return
        running = true
        worker = Thread {
            try {
                val sampleRate = 22050
                val rng = Random(seed.hashCode())
                val scale = intArrayOf(0, 2, 3, 5, 7, 8, 10, 12)
                val root = 196 + rng.nextInt(5) * 12
                val notes = IntArray(16) { scale[rng.nextInt(scale.size)] + if (rng.nextInt(4) == 0) 12 else 0 }
                val bass = IntArray(8) { intArrayOf(0, 0, 5, 5, 3, 3, 7, 7)[it] }
                val stepSamples = (sampleRate * 0.17).toInt()
                val total = stepSamples * 16
                val pcm = ShortArray(total)
                var phase = 0.0
                var bassPhase = 0.0
                for (i in 0 until total) {
                    val step = i / stepSamples
                    val local = (i % stepSamples).toDouble() / stepSamples
                    val env = when {
                        local < 0.05 -> local / 0.05
                        local > 0.75 -> (1.0 - local) / 0.25
                        else -> 1.0
                    }.coerceIn(0.0, 1.0)
                    val f = root * Math.pow(2.0, notes[step % notes.size] / 12.0)
                    phase += 2.0 * PI * f / sampleRate
                    if (phase > 2 * PI) phase -= 2 * PI
                    val square = if (sin(phase) >= 0) 1.0 else -1.0
                    val bassF = root / 2.0 * Math.pow(2.0, bass[(step / 2) % bass.size] / 12.0)
                    bassPhase += 2.0 * PI * bassF / sampleRate
                    if (bassPhase > 2 * PI) bassPhase -= 2 * PI
                    val bassWave = if (sin(bassPhase) >= 0) 1.0 else -1.0
                    val sample = (square * 0.12 * env + bassWave * 0.06) * Short.MAX_VALUE
                    pcm[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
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
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(bufferSize)
                        .build()
                    val audio = local!!
                    track = audio
                    audio.write(pcm, 0, pcm.size)
                    audio.setLoopPoints(0, pcm.size, -1)
                    audio.setVolume(0.5f)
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

    private val lastSfx = HashMap<Sfx, Long>()

    /**
     * Short, synthesised game feedback. These are deliberately separate from the
     * looping dive song so a strike never interrupts the music thread.
     */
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
                val rate = 22050
                val notes: List<Pair<Double, Int>> = when (kind) {
                    Sfx.CLICK -> listOf(660.0 to 30)
                    Sfx.START, Sfx.DIVE -> listOf(330.0 to 55, 440.0 to 55, 660.0 to 80)
                    Sfx.CORRECT -> {
                        val root = 392.0 + tier * 34.0
                        listOf(
                            root to 55,
                            root * 1.25 to 55,
                            root * 1.5 to 70,
                            root * (if (tier >= 5) 2.0 else 1.8) to 120,
                        )
                    }
                    Sfx.WRONG -> listOf(311.0 to 70, 247.0 to 80, 165.0 to 130)
                    Sfx.HEART -> listOf(147.0 to 60, 110.0 to 130)
                    Sfx.TICK -> listOf(1046.0 to 24)
                    Sfx.TIME -> listOf(220.0 to 100, 220.0 to 100, 147.0 to 220)
                }
                val samples = notes.sumOf { (rate * it.second / 1000.0).toInt() }
                val pcm = ShortArray(samples)
                var cursor = 0
                for ((freq, ms) in notes) {
                    val count = (rate * ms / 1000.0).toInt().coerceAtLeast(1)
                    var phase = 0.0
                    for (i in 0 until count) {
                        val t = i.toDouble() / count
                        val env = (1.0 - t) * (1.0 - exp(-i / (rate * 0.006)))
                        phase += 2.0 * PI * freq / rate
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                        val square = if (sin(phase) >= 0.0) 1.0 else -1.0
                        val wobble = if (kind == Sfx.WRONG) 1.0 - 0.18 * sin(i / 37.0) else 1.0
                        val value = square * env * wobble * 0.24 * Short.MAX_VALUE
                        pcm[cursor++ % pcm.size] = value.toInt().coerceIn(-32768, 32767).toShort()
                    }
                }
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
                                .setSampleRate(rate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(pcm.size * 2)
                        .build()
                    val audio = out ?: return@runCatching
                    audio.write(pcm, 0, pcm.size)
                    audio.setVolume(0.55f)
                    audio.play()
                    Thread.sleep((samples * 1000L / rate) + 90L)
                } finally {
                    out?.let {
                        runCatching { it.stop() }
                        runCatching { it.release() }
                    }
                }
            }
        }.apply { isDaemon = true; start() }
    }
}
