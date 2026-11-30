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
import kotlin.math.min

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
    ) + (1..10).map { "morse_$it" }

    fun soundIds(): List<String> = SOUND_IDS
    fun isKnownSoundId(soundId: String): Boolean = SOUND_IDS.contains(soundId)

    fun selectedSound(context: Context, groupId: String): String =
        GroupNotifications.signalSound(context, groupId)

    fun soundLabel(context: Context, soundId: String): String {
        val index = SOUND_IDS.indexOf(soundId).coerceAtLeast(0)
        if (soundId.startsWith("morse_")) {
            val number = soundId.removePrefix("morse_").toIntOrNull()?.coerceIn(1, 10) ?: 1
            val label = if (number == 10) "Morse 10 (1 + 0)" else "Morse $number"
            return WorkAlertLanguage.text(context, label, label)
        }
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
        playWithVibration(context, soundId)
    }

    fun playWithVibration(context: Context, soundId: String) {
        if (soundId.startsWith("morse_")) {
            val number = soundId.removePrefix("morse_").toIntOrNull()?.coerceIn(1, 10) ?: 1
            playMorse(context.applicationContext, number, syncVibration = true)
            return
        }
        playSound(context, soundId)
        vibratePattern(context.applicationContext, soundVibration(soundId))
    }

    fun playSound(context: Context, soundId: String) {
        if (soundId == "silent") return
        if (soundId.startsWith("morse_")) {
            val number = soundId.removePrefix("morse_").toIntOrNull()?.coerceIn(1, 10) ?: 1
            playMorse(context.applicationContext, number, syncVibration = false)
            return
        }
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
        vibratePattern(context.applicationContext, longArrayOf(115, 385, 115, 385, 115, 385, 115))
    }

    private fun soundVibration(soundId: String): LongArray = when (soundId) {
        "workalert_original" -> longArrayOf(115, 385, 115, 385, 115, 385, 115)
        "beep_01" -> longArrayOf(130, 120, 130, 120, 130, 120, 130, 120, 130, 120, 130, 120, 130, 120, 130)
        "beep_02" -> longArrayOf(350, 150, 350, 150, 350)
        "beep_03" -> longArrayOf(800, 100, 800)
        "beep_04" -> longArrayOf(90, 70, 90, 70, 90, 230, 90, 70, 90, 70, 90, 230, 90, 70, 90)
        "beep_05" -> longArrayOf(260, 40, 260, 140, 260, 40, 260, 140, 260)
        "beep_06" -> longArrayOf(500, 100, 500, 100, 500)
        "beep_07" -> longArrayOf(120, 100, 120, 100, 120, 240, 120, 100, 120, 100, 120, 120, 120)
        "beep_08" -> longArrayOf(700, 100, 120, 80, 120, 80, 120, 130, 120)
        "beep_09" -> longArrayOf(180, 70, 180, 70, 180, 170, 180, 70, 180, 70, 180)
        "beep_10" -> longArrayOf(450, 150, 450, 200, 350)
        else -> longArrayOf(200, 100, 200, 100, 200, 100, 200, 100, 200, 100, 200, 100, 200, 100, 200)
    }

    private fun vibratePattern(context: Context, segments: LongArray) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: run {
                Log.e("WorkAlertVibration", "Vibrator service is unavailable")
                return
            }
            if (!vibrator.hasVibrator()) return
            val timings = LongArray(segments.size + 1)
            val amplitudes = IntArray(segments.size + 1)
            for (i in segments.indices) {
                timings[i + 1] = segments[i]
                amplitudes[i + 1] = if (i % 2 == 0) 255 else 0
            }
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

    private fun playMorse(context: Context, number: Int, syncVibration: Boolean) {
        val code = when (number) {
            1 -> ".----"
            2 -> "..---"
            3 -> "...--"
            4 -> "....-"
            5 -> "....."
            6 -> "-...."
            7 -> "--..."
            8 -> "---.."
            9 -> "----."
            else -> ".---- -----"
        }
        val unitMs = 80
        val elements = ArrayList<Pair<Boolean, Int>>()
        val symbols = code.filterNot { it == ' ' }
        var symbolIndex = 0
        for (charIndex in code.indices) {
            val symbol = code[charIndex]
            if (symbol == ' ') continue
            val onMs = if (symbol == '.') unitMs else unitMs * 3
            elements += true to onMs
            symbolIndex++
            if (symbolIndex < symbols.length) {
                val nextChar = code.indexOfFirstFrom(charIndex + 1) { it != ' ' }
                val sameDigit = nextChar >= 0 && code.substring(charIndex + 1, nextChar).isEmpty()
                elements += false to if (sameDigit) unitMs else unitMs * 3
            }
        }
        val totalMs = elements.sumOf { it.second }
        Thread {
            var track: android.media.AudioTrack? = null
            try {
                val sampleCount = SAMPLE_RATE * totalMs / 1000
                val samples = ShortArray(sampleCount)
                var sampleOffset = 0
                var phase = 0.0
                for ((isOn, durationMs) in elements) {
                    val count = min(samples.size - sampleOffset, SAMPLE_RATE * durationMs / 1000)
                    if (isOn) {
                        for (i in 0 until count) {
                            val fade = min(1.0, min(i / 120.0, (count - i) / 120.0)).coerceAtLeast(0.0)
                            samples[sampleOffset + i] = (sin(phase) * AMPLITUDE * fade * Short.MAX_VALUE).toInt().toShort()
                            phase += 2.0 * PI * 2350.0 / SAMPLE_RATE
                        }
                    }
                    sampleOffset += count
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
                if (syncVibration) vibratePattern(context, elements.map { it.second.toLong() }.toLongArray())
                Thread.sleep(totalMs.toLong() + 100L)
            } catch (error: Exception) {
                Log.e("WorkAlertAudio", "Morse signal playback failed", error)
            } finally {
                try { track?.stop() } catch (_: Exception) {}
                track?.release()
            }
        }.start()
    }

    private fun String.indexOfFirstFrom(startIndex: Int, predicate: (Char) -> Boolean): Int {
        for (i in startIndex until length) if (predicate(this[i])) return i
        return -1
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


