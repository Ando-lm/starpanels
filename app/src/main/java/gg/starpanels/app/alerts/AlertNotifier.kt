package gg.starpanels.app.alerts

import gg.starpanels.app.ui.t

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import gg.starpanels.app.data.Alert
import gg.starpanels.app.data.NotifyConfig
import gg.starpanels.app.data.RuleConfig
import gg.starpanels.app.data.Snapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Turns host-driven alert notifications into local sound, haptics and TTS. The host owns timers
 * (debounce, reminders, snooze expiry) via [Alert.notifySeq]; this class only fires when that
 * counter grows and never decides on its own that an alert exists.
 */
class AlertNotifier(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lastSeq = ConcurrentHashMap<String, Long>()
    private val _muted = MutableStateFlow(false)
    val muted: StateFlow<Boolean> = _muted

    @Volatile
    private var toneGenerator: ToneGenerator? = null
    @Volatile
    private var ttsReady = false
    private var tts: TextToSpeech? = null
    @Volatile
    private var pendingSpeech: String? = null

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    init {
        // TTS initialisation touches the main looper on some engines; keep it on the main thread.
        mainHandler.post { initTts() }
    }

    fun setMuted(value: Boolean) {
        _muted.value = value
    }

    /** Called for every snapshot, including while muted, so unmuting never replays stale alerts. */
    fun onSnapshot(snapshot: Snapshot) {
        val now = System.currentTimeMillis()
        val activeIds = HashSet<String>()
        for (alert in snapshot.alerts.active) {
            activeIds.add(alert.id)
            if (alert.status != "active") continue
            val seen = lastSeq[alert.id]
            if (seen == null) {
                // Seed acknowledged/snoozed/zero-sequence alerts so they do not ring on connect.
                lastSeq[alert.id] = alert.notifySeq
                if (alert.notifySeq <= 0L) continue
            } else if (alert.notifySeq <= seen) {
                continue
            } else {
                lastSeq[alert.id] = alert.notifySeq
            }
            val snoozed = alert.snoozedUntilMs?.let { it > now } == true
            if (snoozed) continue
            if (_muted.value) continue
            fire(alert.notify, alert.severity, alert.title, alert.ttsText.ifBlank { alert.title })
        }
        // Keep the dedupe table small; IDs are unique per alert instance, so pruning resolved ids
        // only means a brand new alert with the same rule will ring as expected.
        if (lastSeq.size > 96) {
            lastSeq.keys.retainAll(activeIds)
        }
    }

    /** Local-only preview for the rule editor. It never sends a gameplay command or a host message. */
    fun preview(rule: RuleConfig, sampleTitle: String) {
        if (_muted.value) return
        val severity = when {
            rule.isThreshold -> "warning"
            rule.severity == "critical" -> "critical"
            else -> "warning"
        }
        fire(rule.notify, severity, sampleTitle, t("Preview. %s", rule.title))
    }

    private fun fire(notify: NotifyConfig, severity: String, title: String, speech: String) {
        // ToneGenerator/TTS are most reliable on the main looper; socket callbacks arrive on OkHttp threads.
        mainHandler.post {
            if (notify.sound) playTone(severity)
            if (notify.vibration) vibrate(severity)
            if (notify.tts && speech.isNotBlank()) speak(speech)
        }
    }

    private fun playTone(severity: String) {
        try {
            val generator = toneGenerator ?: ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90).also { toneGenerator = it }
            val tone = if (severity == "critical") {
                ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD
            } else {
                ToneGenerator.TONE_PROP_BEEP2
            }
            val duration = if (severity == "critical") 450 else 280
            generator.startTone(tone, duration)
        } catch (_: Exception) {
            // A device without a usable tone generator still gets vibration/TTS/banners.
        }
    }

    private fun vibrate(severity: String) {
        val v = vibrator ?: return
        try {
            val pattern = if (severity == "critical") {
                longArrayOf(0, 180, 90, 180, 90, 380)
            } else {
                longArrayOf(0, 140, 80, 140)
            }
            v.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (_: Exception) {
        }
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val itLocale = Locale.ITALIAN
                    val result = engine.setLanguage(itLocale)
                    if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.setLanguage(Locale.getDefault())
                    }
                    engine.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    ttsReady = true
                    pendingSpeech?.let { text ->
                        pendingSpeech = null
                        speak(text)
                    }
                }
            }
        } catch (_: Exception) {
            tts = null
        }
    }

    private fun speak(text: String) {
        if (!ttsReady) {
            pendingSpeech = text
            return
        }
        try {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "starpanels-alert-${System.currentTimeMillis()}")
        } catch (_: Exception) {
        }
    }
}
