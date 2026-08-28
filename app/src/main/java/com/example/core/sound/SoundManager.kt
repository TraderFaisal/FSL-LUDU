package com.example.core.sound

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SoundManager(private val context: Context) {

    private val scope = CoroutineScope(Dispatchers.Default)

    var isSoundEnabled: Boolean = true
    var isVibrationEnabled: Boolean = true

    private var toneGen: ToneGenerator? = null
    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    init {
        try {
            toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 85)
        } catch (_: Exception) {
            toneGen = null
        }
    }

    fun playDiceRoll() {
        if (isVibrationEnabled) vibrate(40)
        if (!isSoundEnabled) return
        scope.launch {
            try {
                for (i in 0..3) {
                    toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP, 30)
                    delay(70)
                }
            } catch (_: Exception) {}
        }
    }

    fun playTokenMove() {
        if (isVibrationEnabled) vibrate(25)
        if (!isSoundEnabled) return
        try {
            toneGen?.startTone(ToneGenerator.TONE_DTMF_D, 45)
        } catch (_: Exception) {}
    }

    fun playTokenCapture() {
        if (isVibrationEnabled) vibratePattern(longArrayOf(0, 50, 50, 100))
        if (!isSoundEnabled) return
        scope.launch {
            try {
                toneGen?.startTone(ToneGenerator.TONE_SUP_ERROR, 150)
                delay(160)
                toneGen?.startTone(ToneGenerator.TONE_CDMA_HIGH_L, 100)
            } catch (_: Exception) {}
        }
    }

    fun playVictory() {
        if (isVibrationEnabled) vibratePattern(longArrayOf(0, 100, 100, 200, 100, 300))
        if (!isSoundEnabled) return
        scope.launch {
            try {
                val notes: List<Pair<Int, Long>> = listOf(
                    ToneGenerator.TONE_DTMF_0 to 120L,
                    ToneGenerator.TONE_DTMF_3 to 120L,
                    ToneGenerator.TONE_DTMF_6 to 150L,
                    ToneGenerator.TONE_DTMF_9 to 350L
                )
                for (note in notes) {
                    val tone = note.first
                    val dur = note.second
                    toneGen?.startTone(tone, dur.toInt())
                    delay(dur + 40)
                }
            } catch (_: Exception) {}
        }
    }

    fun playTurnAlert() {
        if (isVibrationEnabled) vibrate(50)
        if (!isSoundEnabled) return
        try {
            toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP2, 80)
        } catch (_: Exception) {}
    }

    fun playButtonClick() {
        if (isVibrationEnabled) vibrate(15)
        if (!isSoundEnabled) return
        try {
            toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP, 25)
        } catch (_: Exception) {}
    }

    private fun vibrate(durationMs: Long) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        } catch (_: Exception) {}
    }

    private fun vibratePattern(timings: LongArray) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(timings, -1)
            }
        } catch (_: Exception) {}
    }
}
