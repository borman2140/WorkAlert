package sk.workalert

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin

object AlertTone {
    private const val SAMPLE_RATE = 44100
    private const val PULSE_MS = 115
    private const val INTERVAL_MS = 500
    private const val START_FREQ = 1750.0
    private const val END_FREQ = 2200.0
    private const val AMPLITUDE = 0.92
    private val SOUND_IDS = listOf(
        "custom_3841", "workalert_original",
        "beep_01", "beep_02", "beep_03", "beep_04", "beep_05",
        "beep_06", "beep_07", "beep_08", "beep_09", "beep_10"
    )

    fun soundIds(): List<String> = SOUND_IDS
    fun isKnownSoundId(soundId: String): Boolean = SOUND_IDS.contains(soundId)

    fun selectedSound(context: Context, groupId: String): String =
        GroupNotifications.signalSound(context, groupId)

    fun soundLabel(context: Context, soundId: String): String {
        val index = SOUND_IDS.indexOf(soundId).coerceAtLeast(0)
        return when (index) {
            0 -> WorkAlertLanguage.text(context, "3841 Hz — WorkAlert (predvolené)", "3841 Гц — WorkAlert (по умолчанию)")
            1 -> WorkAlertLanguage.text(context, "Pôvodný zvuk WorkAlert", "Исходный звук WorkAlert")
            else -> WorkAlertLanguage.text(
                context, "Pípnutie ${index - 1}", "Сигнал ${index - 1}"
            )
        }
    }

    fun play(context: Context, groupId: String? = null) {
        val soundId = groupId?.let { selectedSound(context, it) } ?: "custom_3841"
        playSound(context, soundId)
        vibrateOnly(context.applicationContext)
    }

    fun playSound(context: Context, soundId: String) {
        if (soundId == "silent") return
        if (soundId == "workalert_original") {
            playFourPulses()
            return
        }
        val resource = when (soundId) {
            "custom_3841" -> R.raw.workalert_beep_3841hz
            "beep_01" -> R.raw.workalert_beep_01
            "beep_02" -> R.raw.workalert_beep_02
            "beep_03" -> R.raw.workalert_beep_03
            "beep_04" -> R.raw.workalert_beep_04
            "beep_05" -> R.raw.workalert_beep_05
            "beep_06" -> R.raw.workalert_beep_06
            "beep_07" -> R.raw.workalert_beep_07
            "beep_08" -> R.raw.workalert_beep_08
            "beep_09" -> R.raw.workalert_beep_09
            "beep_10" -> R.raw.workalert_beep_10
            else -> R.raw.workalert_beep_3841hz
        }
        try {
            val appContext = context.applicationContext
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val player = MediaPlayer.create(appContext, resource, attributes, 0)
                ?: throw IllegalStateException("Could not create signal audio player")
            player.setVolume(1.0f, 1.0f)
            player.setOnCompletionListener { it.release() }
            player.setOnErrorListener { mediaPlayer, _, _ ->
                mediaPlayer.release()
                true
            }
            player.start()
        } catch (error: Exception) {
            Log.e("WorkAlertAudio", "Signal sound playback failed", error)
        }
    }

    fun vibrateOnly(context: Context) {
        try {
            val appContext = context.applicationContext
            val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: run {
                Log.e("WorkAlertVibration", "Vibrator service is unavailable")
                return
            }
            if (!vibrator.hasVibrator()) return
            val timings = longArrayOf(0, 115, 385, 115, 385, 115, 385, 115)
            val amplitudes = intArrayOf(0, 255, 0, 255, 0, 255, 0, 255)
            val effect = VibrationEffect.createWaveform(timings, amplitudes, -1)
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            vibrator.vibrate(effect, attrs)
        } catch (error: Exception) {
            Log.e("WorkAlertVibration", "Vibration request failed", error)
        }
    }

    private fun playFourPulses() {
        Thread {
            for (pulse in 0 until 4) {
                playOnePulse()
                if (pulse < 3) Thread.sleep((INTERVAL_MS - PULSE_MS).toLong())
            }
        }.start()
    }

    private fun playOnePulse() {
        var track: android.media.AudioTrack? = null
        try {
            val count = SAMPLE_RATE * PULSE_MS / 1000
            val samples = ShortArray(count)
            var phase = 0.0
            val duration = PULSE_MS / 1000.0
            for (i in 0 until count) {
                val t = i.toDouble() / SAMPLE_RATE
                val frequency = START_FREQ * exp(ln(END_FREQ / START_FREQ) * t / duration)
                val envelope = when {
                    t < 0.003 -> t / 0.003
                    t < duration * 0.68 -> 1.0
                    else -> 1.0 - (t - duration * 0.68) / (duration * 0.32)
                }
                val wave = if (sin(phase) >= 0.0) 1.0 else -1.0
                samples[i] = (wave * AMPLITUDE * envelope.coerceIn(0.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
                phase += 2.0 * PI * frequency / SAMPLE_RATE
            }
            val format = android.media.AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            track = android.media.AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setTransferMode(android.media.AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            track.write(samples, 0, samples.size)
            track.setVolume(1.0f)
            track.play()
            Thread.sleep(PULSE_MS.toLong() + 25L)
        } catch (_: Exception) {
        } finally {
            try { track?.stop() } catch (_: Exception) {}
            track?.release()
        }
    }
}

