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
            val number = soundId.removePrefix("morse_").toIntOrNull()?.takeIf { it in 1..10 } ?: return
            playMorse(context.applicationContext, number)
            return
        }        val resource = when (soundId) {
                "morse_1" -> R.raw.workalert_morse_01
                "morse_2" -> R.raw.workalert_morse_02
                "morse_3" -> R.raw.workalert_morse_03
                "morse_4" -> R.raw.workalert_morse_04
                "morse_5" -> R.raw.workalert_morse_05
                "morse_6" -> R.raw.workalert_morse_06
                "morse_7" -> R.raw.workalert_morse_07
                "morse_8" -> R.raw.workalert_morse_08
                "morse_9" -> R.raw.workalert_morse_09
                "morse_10" -> R.raw.workalert_morse_10
                else -> return
            }
            playPcmWav(context.applicationContext, resource)
            return
        }        val resource = when (soundId) {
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
            "morse_1" -> R.raw.workalert_morse_01
            "morse_2" -> R.raw.workalert_morse_02
            "morse_3" -> R.raw.workalert_morse_03
            "morse_4" -> R.raw.workalert_morse_04
            "morse_5" -> R.raw.workalert_morse_05
            "morse_6" -> R.raw.workalert_morse_06
            "morse_7" -> R.raw.workalert_morse_07
            "morse_8" -> R.raw.workalert_morse_08
            "morse_9" -> R.raw.workalert_morse_09
            "morse_10" -> R.raw.workalert_morse_10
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


    /** Synthesizes Morse digits as PCM and plays them directly through AudioTrack. */
    private fun playMorse(context: Context, number: Int) {
        val code = when (number) {
            1 -> ".----"; 2 -> "..---"; 3 -> "...--"; 4 -> "....-"; 5 -> "....."
            6 -> "-...."; 7 -> "--..."; 8 -> "---.."; 9 -> "----."; else -> ".---- -----"
        }
        val sampleRate = 44100
        val dotMs = 80
        val dashMs = 240
        val gapMs = 80
        val digitGapMs = 240
        val marks = ArrayList<Pair<Boolean, Int>>()
        val symbols = code.filter { it == '.' || it == '-' }
        var symbolIndex = 0
        for (i in code.indices) {
            val symbol = code[i]
            if (symbol == ' ') continue
            marks += true to if (symbol == '.') dotMs else dashMs
            symbolIndex++
            if (symbolIndex < symbols.length) {
                val nextIndex = code.indexOfFirstFrom(i + 1) { it != ' ' }
                val acrossDigits = nextIndex >= 0 && code.substring(i + 1, nextIndex).contains(' ')
                marks += false to if (acrossDigits) digitGapMs else gapMs
            }
        }
        val sampleCount = marks.sumOf { it.second } * sampleRate / 1000
        val samples = ShortArray(sampleCount)
        var cursor = 0
        val fadeSamples = sampleRate / 2000
        for ((tone, durationMs) in marks) {
            val count = durationMs * sampleRate / 1000
            if (tone) for (i in 0 until count) {
                val fade = min(1.0, min((i + 1).toDouble() / fadeSamples, (count - i).toDouble() / fadeSamples))
                samples[cursor + i] = (sin(2.0 * PI * 1200.0 * i / sampleRate) * 0.95 * fade * Short.MAX_VALUE).toInt().toShort()
            }
            cursor += count
        }
        Thread({
            var track: android.media.AudioTrack? = null
            try {
                val format = android.media.AudioFormat.Builder().setSampleRate(sampleRate)
                    .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).build()
                val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                track = android.media.AudioTrack.Builder().setAudioAttributes(attributes)
                    .setAudioFormat(format).setTransferMode(android.media.AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * 2).build()
                val written = track.write(samples, 0, samples.size)
                check(written == samples.size) { "Could not queue complete Morse signal" }
                track.setVolume(1.0f)
                track.play()
                while (track.playbackHeadPosition < samples.size && track.playState == android.media.AudioTrack.PLAYSTATE_PLAYING) Thread.sleep(10L)
            } catch (error: Exception) {
                Log.e("WorkAlertAudio", "Morse PCM playback failed", error)
            } finally {
                try { track?.stop() } catch (_: Exception) { }
                track?.release()
            }
        }, "WorkAlert-Morse-Audio").start()
    }
    fun vibrateOnly(context: Context) {
        vibratePattern(context.applicationContext, longArrayOf(115, 385, 115, 385, 115, 385, 115))
    }

    private fun soundVibration(soundId: String): LongArray {
        if (soundId.startsWith("morse_")) {
            val number = soundId.removePrefix("morse_").toIntOrNull()?.coerceIn(1, 10) ?: 1
            return morseTimings(number)
        }
        return when (soundId) {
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
    }

    private fun morseTimings(number: Int): LongArray {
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
        val timings = ArrayList<Long>()
        val symbols = code.filter { it == '.' || it == '-' }
        var symbolIndex = 0
        for (index in code.indices) {
            val symbol = code[index]
            if (symbol == ' ') continue
            timings += if (symbol == '.') 80L else 240L
            symbolIndex++
            if (symbolIndex < symbols.length) {
                val nextIndex = code.indexOfFirstFrom(index + 1) { it != ' ' }
                val betweenDigits = nextIndex >= 0 && code.substring(index + 1, nextIndex).contains(' ')
                timings += if (betweenDigits) 240L else 80L
            }
        }
        return timings.toLongArray()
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

