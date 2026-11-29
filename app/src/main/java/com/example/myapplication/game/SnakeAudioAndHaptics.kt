package com.example.myapplication.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

interface SoundFeedback {
    fun playTurn()
    fun playCountdownTick(step: Int)
    fun playFoodPop(comboStep: Int)
    fun playPowerUp()
    fun playPortalWarp()
    fun playShieldBreak()
    fun playGameOver()
}

interface HapticFeedback {
    fun vibrateTurn()
    fun vibrateFood()
    fun vibratePowerUp()
    fun vibratePortal()
    fun vibrateShieldBreak()
    fun vibrateGameOver()
}

class SnakeAudioEngine(context: Context) : SoundFeedback {
    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()
    private val cacheDir = File(context.cacheDir, "snake_sfx").apply { mkdirs() }

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    @Volatile
    private var released = false

    private var comboPopIds = IntArray(6)
    private var turnClickId = 0
    private var countdownLowId = 0
    private var countdownGoId = 0
    private var powerUpId = 0
    private var portalWarpId = 0
    private var shieldBreakId = 0
    private var gameOverId = 0

    init {
        executor.execute {
            if (released) return@execute
            val popNotes = listOf(523.25, 587.33, 659.25, 783.99, 880.0, 1046.5)
            comboPopIds = IntArray(popNotes.size) { idx ->
                loadWav("pop_$idx.wav", synthesizePop(popNotes[idx], 58))
            }
            turnClickId = loadWav("turn.wav", synthesizeClick())
            countdownLowId = loadWav("cd_low.wav", synthesizePop(440.0, 45))
            countdownGoId = loadWav("cd_go.wav", synthesizePop(880.0, 75))
            powerUpId = loadWav("powerup.wav", synthesizeArpeggio(listOf(587.33, 783.99, 1046.5), 150))
            portalWarpId = loadWav("portal.wav", synthesizeSweep(360.0, 960.0, 110))
            shieldBreakId = loadWav("shield.wav", synthesizeSweep(620.0, 220.0, 130))
            gameOverId = loadWav("gameover.wav", synthesizeSweep(240.0, 75.0, 210))
        }
    }

    override fun playTurn() = play(turnClickId, 0.45f)

    override fun playCountdownTick(step: Int) {
        if (step <= 1) play(countdownGoId, 0.7f) else play(countdownLowId, 0.55f)
    }

    override fun playFoodPop(comboStep: Int) {
        val idx = (comboStep - 1).coerceIn(0, comboPopIds.lastIndex)
        play(comboPopIds[idx], 0.85f)
    }

    override fun playPowerUp() = play(powerUpId, 0.9f)

    override fun playPortalWarp() = play(portalWarpId, 0.8f)

    override fun playShieldBreak() = play(shieldBreakId, 0.9f)

    override fun playGameOver() = play(gameOverId, 0.95f)

    fun release() {
        released = true
        executor.execute {
            try {
                soundPool.release()
            } catch (_: Exception) {
            }
        }
        executor.shutdown()
    }

    private fun play(soundId: Int, volume: Float) {
        if (released || soundId == 0) return
        try {
            soundPool.play(soundId, volume, volume, 1, 0, 1.0f)
        } catch (_: Exception) {
        }
    }

    private fun loadWav(fileName: String, pcm: ShortArray): Int {
        if (released) return 0
        return try {
            val file = File(cacheDir, fileName)
            writeWav(file, pcm)
            soundPool.load(file.absolutePath, 1)
        } catch (_: Exception) {
            0
        }
    }

    private fun writeWav(file: File, pcm: ShortArray) {
        val dataBytes = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // Subchunk1Size (PCM)
            putShort(1.toShort()) // AudioFormat (PCM = 1)
            putShort(1.toShort()) // NumChannels (Mono = 1)
            putInt(sampleRate)
            putInt(sampleRate * 2) // ByteRate
            putShort(2.toShort()) // BlockAlign
            putShort(16.toShort()) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }.array()

        val pcmBytes = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in pcm) {
            pcmBytes.putShort(sample)
        }

        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcmBytes.array())
        }
    }

    private fun synthesizePop(freq: Double, durationMs: Int): ShortArray {
        val count = sampleRate * durationMs / 1000
        val fadeSamples = (sampleRate * 0.004).toInt().coerceAtLeast(1)
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 48.0) * fadeEnvelope(i, count, fadeSamples)
            val pitchSweep = freq * (1.0 + 0.18 * exp(-t * 80.0))
            val wave = sin(2.0 * PI * pitchSweep * t) * 0.8 + sin(4.0 * PI * pitchSweep * t) * 0.2
            (wave * env * 18000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeClick(): ShortArray {
        val count = sampleRate * 14 / 1000
        val fadeSamples = (sampleRate * 0.002).toInt().coerceAtLeast(1)
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 220.0) * fadeEnvelope(i, count, fadeSamples)
            val wave = sin(2.0 * PI * 320.0 * t)
            (wave * env * 6500.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeArpeggio(freqs: List<Double>, durationMs: Int): ShortArray {
        val count = sampleRate * durationMs / 1000
        val seg = count / freqs.size
        val fadeSamples = (sampleRate * 0.004).toInt().coerceAtLeast(1)
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val noteIdx = (i / seg).coerceIn(0, freqs.lastIndex)
            val f = freqs[noteIdx]
            val env = exp(-t * 14.0) * fadeEnvelope(i, count, fadeSamples)
            val wave = sin(2.0 * PI * f * t) * 0.75 + sin(2.0 * PI * f * 1.5 * t) * 0.25
            (wave * env * 17000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeSweep(startFreq: Double, endFreq: Double, durationMs: Int): ShortArray {
        val count = sampleRate * durationMs / 1000
        val fadeSamples = (sampleRate * 0.005).toInt().coerceAtLeast(1)
        var phase = 0.0
        return ShortArray(count) { i ->
            val frac = i.toDouble() / count
            val t = i.toDouble() / sampleRate
            val freq = startFreq + (endFreq - startFreq) * frac
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 11.0) * fadeEnvelope(i, count, fadeSamples)
            val wave = sin(phase)
            (wave * env * 18500.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun fadeEnvelope(index: Int, total: Int, fade: Int): Double {
        val inFactor = min(1.0, index.toDouble() / fade)
        val outFactor = min(1.0, (total - 1 - index).toDouble() / fade)
        return min(inFactor, outFactor)
    }
}

class SnakeHapticManager(context: Context) : HapticFeedback {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    override fun vibrateTurn() {
        triggerOneShot(10L, 70)
    }

    override fun vibrateFood() {
        triggerOneShot(20L, 140)
    }

    override fun vibratePowerUp() {
        triggerWaveform(longArrayOf(0, 22, 24, 34), intArrayOf(0, 150, 0, 220))
    }

    override fun vibratePortal() {
        triggerWaveform(longArrayOf(0, 16, 18, 22), intArrayOf(0, 120, 0, 190))
    }

    override fun vibrateShieldBreak() {
        triggerWaveform(longArrayOf(0, 35, 30, 45), intArrayOf(0, 220, 0, 140))
    }

    override fun vibrateGameOver() {
        triggerWaveform(longArrayOf(0, 65, 40, 100), intArrayOf(0, 230, 0, 255))
    }

    private fun triggerOneShot(durationMs: Long, amplitude: Int) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun triggerWaveform(timings: LongArray, amplitudes: IntArray) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(timings, -1)
            }
        } catch (_: Exception) {
        }
    }
}
