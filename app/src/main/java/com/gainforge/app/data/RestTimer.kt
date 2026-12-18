package com.gainforge.app.data

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

/** 2-minute rest timer between sets. Vibrates (and beeps) when rest is over. */
object RestTimer {
    private val scope = MainScope()
    private var job: Job? = null
    private var ctx: Context? = null

    var endAt by mutableLongStateOf(0L); private set
    var now by mutableLongStateOf(SystemClock.elapsedRealtime()); private set

    val active: Boolean get() = endAt != 0L
    val remainingMs: Long get() = if (active) max(0, endAt - now) else 0

    fun init(context: Context) { ctx = context.applicationContext }

    fun start(sec: Int = Plan.REST_SEC) {
        now = SystemClock.elapsedRealtime()
        endAt = now + sec * 1000L
        job?.cancel()
        job = scope.launch {
            while (active) {
                now = SystemClock.elapsedRealtime()
                if (now >= endAt) { endAt = 0L; alert(); break }
                delay(200)
            }
        }
    }

    fun add(sec: Int) { if (active) endAt += sec * 1000L }

    fun skip() { endAt = 0L; job?.cancel() }

    private fun alert() {
        val c = ctx ?: return
        runCatching {
            val v = if (Build.VERSION.SDK_INT >= 31) c.getSystemService(VibratorManager::class.java)?.defaultVibrator
            else @Suppress("DEPRECATION") c.getSystemService(Vibrator::class.java)
            v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 150, 400, 150, 600), -1))
        }
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
            scope.launch { delay(600); tone.release() }
        }
    }
}

fun fmtSec(ms: Long): String {
    val s = (ms + 999) / 1000
    return "%d:%02d".format(s / 60, s % 60)
}
