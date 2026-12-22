package com.dareapp.truthordare

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

object Audio {
    private const val RATE = 22050
    private const val MUSIC_VOL = 0.5f

    @Volatile var sfxOn = true
    private var musicOn = true
    private var foreground = true
    private var desiredTier: String? = null
    private var playingTier: String? = null
    private var music: AudioTrack? = null
    private var hasMusic = false
    private var generation = 0

    private val main = Handler(Looper.getMainLooper())
    private val sfxExec = Executors.newSingleThreadExecutor()
    private val musicExec = Executors.newSingleThreadExecutor()
    private val cache = HashMap<String, ShortArray>()

    // ------------------------------------------------------------- public API
    fun tick() = sfx("tick", 0.8f) { tickData() }
    fun whoosh() = sfx("whoosh", 0.7f) { whooshData() }
    fun thud() = sfx("thud", 1f) { thudData() }
    fun chime() = sfx("chime", 0.8f) { chimeData() }
    fun tap() = sfx("tap", 0.6f) { tapData() }
    fun done() = sfx("done", 0.8f) { doneData() }
    fun fanfare() = sfx("fanfare", 0.9f) { fanfareData() }

    fun setMusic(on: Boolean) {
        musicOn = on
        apply()
    }

    fun setTier(tier: String?) {
        desiredTier = tier
        apply()
    }

    fun onPause() {
        foreground = false
        apply()
    }

    fun onResume() {
        foreground = true
        apply()
    }

    // ------------------------------------------------------------ music control
    private fun apply() {
        if (!musicOn || !foreground) {
            stopMusic()
            return
        }
        val tier = desiredTier
        if (music != null && hasMusic && playingTier == tier) return
        startMusic(tier)
    }

    private fun stopMusic() {
        generation++
        val t = music
        music = null
        hasMusic = false
        playingTier = null
        if (t != null) fadeOut(t)
    }

    private fun startMusic(tier: String?) {
        val old = music
        music = null
        hasMusic = false
        if (old != null) fadeOut(old)
        val gen = ++generation
        playingTier = tier
        musicExec.execute {
            val data = try {
                synchronized(cache) { cache.getOrPut("m:$tier") { synthMusic(moodFor(tier)) } }
            } catch (e: Exception) {
                return@execute
            }
            main.post {
                if (gen != generation) return@post
                try {
                    val t = buildTrack(data, true)
                    t.setVolume(0f)
                    t.play()
                    music = t
                    hasMusic = true
                    fadeIn(t)
                } catch (e: Exception) {
                }
            }
        }
    }

    private fun fadeIn(t: AudioTrack) {
        var step = 0
        val r = object : Runnable {
            override fun run() {
                step++
                try { t.setVolume(MUSIC_VOL * step / 10f) } catch (e: Exception) {}
                if (step < 10) main.postDelayed(this, 60)
            }
        }
        main.post(r)
    }

    private fun fadeOut(t: AudioTrack) {
        var step = 10
        val r = object : Runnable {
            override fun run() {
                step--
                try { t.setVolume(MUSIC_VOL * step / 10f) } catch (e: Exception) {}
                if (step > 0) {
                    main.postDelayed(this, 40)
                } else {
                    try { t.stop() } catch (e: Exception) {}
                    try { t.release() } catch (e: Exception) {}
                }
            }
        }
        main.post(r)
    }

    // -------------------------------------------------------------- playback
    private fun buildTrack(data: ShortArray, loop: Boolean): AudioTrack {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val t = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(data.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        t.write(data, 0, data.size)
        if (loop) t.setLoopPoints(0, data.size, -1)
        return t
    }

    private fun sfx(key: String, vol: Float, gen: () -> ShortArray) {
        if (!sfxOn) return
        sfxExec.execute {
            try {
                val data = synchronized(cache) { cache.getOrPut(key, gen) }
                val t = buildTrack(data, false)
                t.setVolume(vol)
                t.play()
                main.postDelayed({
                    try { t.release() } catch (e: Exception) {}
                }, data.size * 1000L / RATE + 200)
            } catch (e: Exception) {
            }
        }
    }

    // ------------------------------------------------------------ synthesis
    private fun tone(freq: Float, dur: Float, decay: Float, amp: Float): FloatArray {
        val n = (dur * RATE).toInt()
        return FloatArray(n) { i ->
            val t = i.toDouble() / RATE
            (sin(2.0 * PI * freq * t) * exp(-decay * t) * amp).toFloat()
        }
    }

    private fun mixAt(vararg parts: Pair<Float, FloatArray>): FloatArray {
        var total = 0
        for ((off, d) in parts) total = max(total, (off * RATE).toInt() + d.size)
        val out = FloatArray(total)
        for ((off, d) in parts) {
            val s = (off * RATE).toInt()
            for (i in d.indices) out[s + i] += d[i]
        }
        return out
    }

    private fun toShort(f: FloatArray, gain: Float): ShortArray =
        ShortArray(f.size) { (f[it] * gain * 32767f).toInt().coerceIn(-32767, 32767).toShort() }

    private fun tickData() = toShort(mixAt(0f to tone(2600f, 0.04f, 160f, 0.8f), 0f to tone(1300f, 0.04f, 120f, 0.5f)), 0.6f)

    private fun whooshData(): ShortArray {
        val n = (0.7f * RATE).toInt()
        val rnd = Random(3)
        var lp = 0f
        val f = FloatArray(n) { i ->
            val x = rnd.nextFloat() * 2f - 1f
            lp += (x - lp) * 0.12f
            val env = sin(PI * i / n).pow(1.5).toFloat()
            lp * env * 1.6f
        }
        return toShort(f, 0.8f)
    }

    private fun thudData() = toShort(mixAt(0f to tone(85f, 0.35f, 14f, 1f), 0f to tone(150f, 0.2f, 25f, 0.5f)), 0.9f)

    private fun chimeData() = toShort(
        mixAt(0f to tone(660f, 0.7f, 5f, 0.6f), 0.08f to tone(990f, 0.7f, 5f, 0.5f), 0.16f to tone(1320f, 0.8f, 4f, 0.35f)),
        0.8f
    )

    private fun tapData() = toShort(tone(900f, 0.05f, 60f, 0.7f), 0.8f)

    private fun fanfareData() = toShort(
        mixAt(
            0f to tone(523f, 0.5f, 4f, 0.6f),
            0.12f to tone(659f, 0.5f, 4f, 0.6f),
            0.24f to tone(784f, 0.6f, 3.5f, 0.6f),
            0.36f to tone(1047f, 1.1f, 2.5f, 0.7f),
            0.36f to tone(784f, 1.1f, 2.5f, 0.4f),
            0.36f to tone(659f, 1.1f, 2.5f, 0.3f)
        ),
        0.8f
    )

    private fun doneData() = toShort(mixAt(0f to tone(523f, 0.3f, 8f, 0.6f), 0.1f to tone(784f, 0.4f, 7f, 0.6f)), 0.8f)

    // ---------------------------------------------------------------- music
    private class Mood(val chords: List<IntArray>, val bar: Float, val bright: Boolean, val pulse: Boolean)

    private fun moodFor(tier: String?): Mood = when (tier) {
        "Real Life" -> Mood(listOf(intArrayOf(48, 52, 55, 60), intArrayOf(43, 50, 55, 59), intArrayOf(45, 52, 57, 60), intArrayOf(41, 48, 53, 57)), 3.0f, true, false)
        "Nasty" -> Mood(listOf(intArrayOf(50, 53, 57, 62), intArrayOf(46, 50, 53, 58), intArrayOf(43, 46, 50, 55), intArrayOf(45, 49, 52, 55)), 2.6f, true, false)
        "Naughty" -> Mood(listOf(intArrayOf(50, 53, 57, 60, 64), intArrayOf(43, 53, 57, 59, 64), intArrayOf(48, 52, 55, 59, 62), intArrayOf(45, 49, 52, 55, 58)), 3.6f, false, false)
        "Suggestive" -> Mood(listOf(intArrayOf(45, 52, 55, 59, 62), intArrayOf(41, 48, 52, 57), intArrayOf(48, 52, 55, 59), intArrayOf(40, 47, 50, 55)), 4.2f, false, false)
        "Explicit" -> Mood(listOf(intArrayOf(48, 51, 55, 58, 62), intArrayOf(44, 48, 51, 55), intArrayOf(41, 48, 51, 56, 60), intArrayOf(43, 47, 50, 53)), 4.8f, false, true)
        else -> Mood(listOf(intArrayOf(48, 52, 55, 59), intArrayOf(45, 48, 52, 55), intArrayOf(41, 45, 48, 52), intArrayOf(43, 47, 50, 52)), 3.6f, false, false)
    }

    private fun midiHz(n: Int): Double = 440.0 * 2.0.pow((n - 69) / 12.0)

    // Soft evolving pads + bass + a few bell notes, written so the loop end wraps seamlessly into the start.
    private fun synthMusic(m: Mood): ShortArray {
        val barN = (m.bar * RATE).toInt()
        val total = barN * m.chords.size
        val buf = FloatArray(total)
        val rnd = Random(11)
        for ((ci, chord) in m.chords.withIndex()) {
            val start = ci * barN
            val len = (barN * 1.5f).toInt()
            for (note in chord) {
                val f = midiHz(note)
                val det = 1.0 + (rnd.nextFloat() - 0.5f) * 0.006
                for (j in 0 until len) {
                    val t = j.toDouble() / RATE
                    val env = sin(PI * j / len).pow(2)
                    var s = sin(2 * PI * f * t) + 0.6 * sin(2 * PI * f * det * t) + 0.3 * sin(4 * PI * f * t)
                    if (m.bright) s += 0.25 * sin(6 * PI * f * t)
                    buf[(start + j) % total] += (s * env * 0.06).toFloat()
                }
            }
            val bf = midiHz(chord[0] - 12)
            for (j in 0 until len) {
                val t = j.toDouble() / RATE
                val env = sin(PI * j / len).pow(2)
                buf[(start + j) % total] += (sin(2 * PI * bf * t) * env * 0.16).toFloat()
            }
            val bells = if (m.pulse) 2 else 3
            for (b in 0 until bells) {
                val bf2 = midiHz(chord[rnd.nextInt(chord.size)] + 24)
                val bs = start + (rnd.nextFloat() * barN * 0.8f).toInt()
                val bl = (1.8f * RATE).toInt()
                for (j in 0 until bl) {
                    val t = j.toDouble() / RATE
                    buf[(bs + j) % total] += (sin(2 * PI * bf2 * t) * exp(-2.4 * t) * 0.05).toFloat()
                }
            }
            if (m.pulse) {
                for (beat in 0 until 4) {
                    val ps = start + beat * barN / 4
                    val pl = (0.5f * RATE).toInt()
                    for (j in 0 until pl) {
                        val t = j.toDouble() / RATE
                        buf[(ps + j) % total] += (sin(2 * PI * 55.0 * t) * exp(-7.0 * t) * 0.2).toFloat()
                    }
                }
            }
        }
        var peak = 0.0001f
        for (v in buf) peak = max(peak, abs(v))
        val g = 0.6f / peak
        return ShortArray(total) { (buf[it] * g * 32767f).toInt().coerceIn(-32767, 32767).toShort() }
    }
}
