package com.example.myapplication.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

interface SoundFeedback {
    fun playTurn()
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

class SnakeAudioEngine : SoundFeedback {
    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()

    private val comboPops: List<AudioTrack?>
    private val turnClick: AudioTrack?
    private val powerUpChime: AudioTrack?
    private val portalWarp: AudioTrack?
    private val shieldBreak: AudioTrack?
    private val gameOverThud: AudioTrack?

    @Volatile
    private var released = false

    init {
        val popNotes = listOf(523.25, 587.33, 659.25, 783.99, 880.0, 1046.5)
        comboPops = popNotes.map { freq -> buildStaticTrack(synthesizePop(freq, 58)) }
        turnClick = buildStaticTrack(synthesizeClick())
        powerUpChime = buildStaticTrack(synthesizeArpeggio(listOf(587.33, 783.99, 1046.5), 150))
        portalWarp = buildStaticTrack(synthesizeSweep(360.0, 960.0, 110))
        shieldBreak = buildStaticTrack(synthesizeSweep(620.0, 220.0, 130))
        gameOverThud = buildStaticTrack(synthesizeSweep(240.0, 75.0, 210))
    }

    override fun playTurn() = replay(turnClick)

    override fun playFoodPop(comboStep: Int) {
        val idx = (comboStep - 1).coerceIn(0, comboPops.lastIndex)
        replay(comboPops[idx])
    }

    override fun playPowerUp() = replay(powerUpChime)

    override fun playPortalWarp() = replay(portalWarp)

    override fun playShieldBreak() = replay(shieldBreak)

    override fun playGameOver() = replay(gameOverThud)

    fun release() {
        released = true
        executor.execute {
            val all = comboPops + listOf(turnClick, powerUpChime, portalWarp, shieldBreak, gameOverThud)
            all.forEach { track ->
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                }
            }
        }
        executor.shutdown()
    }

    private fun replay(track: AudioTrack?) {
        if (released || track == null) return
        executor.execute {
            if (released) return@execute
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                }
                track.stop()
                track.reloadStaticData()
                track.play()
            } catch (_: Exception) {
            }
        }
    }

    private fun buildStaticTrack(pcm: ShortArray): AudioTrack? {
        return try {
            val bufferBytes = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track
        } catch (_: Exception) {
            null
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
