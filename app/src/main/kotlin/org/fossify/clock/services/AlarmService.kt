package org.fossify.clock.services

import android.app.KeyguardManager
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.net.toUri
import org.fossify.clock.activities.AlarmActivity
import org.fossify.clock.extensions.alarmController
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.dbHelper
import org.fossify.clock.helpers.ALARM_ID
import org.fossify.clock.helpers.ALARM_NOTIFICATION_ID
import org.fossify.clock.helpers.AlarmNotificationHelper
import org.fossify.clock.models.Alarm
import org.fossify.commons.helpers.SILENT
import kotlin.time.Duration.Companion.seconds

/**
 * Service responsible for sounding the alarms and vibrations.
 * It also shows a notification with actions to dismiss or snooze an alarm.
 * Totally based on the previous implementation in the [AlarmActivity].
 */
class AlarmService : Service() {

    companion object {
        private const val INCREASE_VOLUME_DELAY = 300L
        private const val VIBRATION_PATTERN_TIMING = 500L

        const val ACTION_START_ALARM = "org.fossify.clock.START_ALARM"
        const val ACTION_STOP_ALARM = "org.fossify.clock.STOP_ALARM"
    }

    private var activeAlarm: Alarm? = null
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    private lateinit var notificationHelper: AlarmNotificationHelper

    private val autoDismissHandler = Handler(Looper.getMainLooper())
    private val increaseVolumeHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        notificationHelper = AlarmNotificationHelper(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val alarmId = intent?.getIntExtra(ALARM_ID, -1) ?: -1
        if (alarmId <= 0) {
            stopSelfIfIdle()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_START_ALARM -> {
                val alarm = applicationContext.dbHelper.getAlarmWithId(alarmId)
                if (alarm?.isEnabled != true) {
                    stopSelfIfIdle()
                    return START_NOT_STICKY
                }
                startNewAlarm(alarm)
            }
            // The accepted ringing ID can still be stopped after its database row was deleted.
            ACTION_STOP_ALARM -> stopActiveAlarm(alarmId, startId)
            else -> {
                stopSelfIfIdle()
                return START_NOT_STICKY
            }
        }

        return START_NOT_STICKY
    }

    private fun startNewAlarm(newAlarm: Alarm) {
        if (activeAlarm?.id == newAlarm.id) return
        try {
            startForeground(ALARM_NOTIFICATION_ID, notificationHelper.buildActiveAlarmNotification(newAlarm))
        } catch (_: Exception) {
            // Do not tear down an older ringing alarm if replacing its foreground notification fails.
            stopSelfIfIdle()
            return
        }

        val previous = activeAlarm
        activeAlarm = newAlarm
        if (previous != null) {
            stopPlayerAndCleanup()
            runCatching { notificationHelper.postReplacedAlarmNotification(previous) }
            alarmController.stopAlarm(previous.id)
        }

        startAlarmEffects(newAlarm)
        startAutoDismiss(config.alarmMaxReminderSecs)
        showAlarmScreenIfUnlocked(newAlarm)
    }

    /**
     * Locked or with the screen off, Android shows the alarm screen through the notification's full screen intent.
     * Unlocked and in use it would only show a pop-up notification, and DumberOS has those turned off: open the
     * screen directly then, allowed with "Display over other apps".
     */
    private fun showAlarmScreenIfUnlocked(alarm: Alarm) {
        val keyguard = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        val power = getSystemService(POWER_SERVICE) as PowerManager
        if (!power.isInteractive || keyguard.isKeyguardLocked || !Settings.canDrawOverlays(this)) {
            return
        }

        try {
            startActivity(Intent(this, AlarmActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(ALARM_ID, alarm.id)
            })
        } catch (ignored: Exception) {
            // the notification still shows and sounds
        }
    }

    private fun stopActiveAlarm(alarmIdToStop: Int, startId: Int) {
        if (activeAlarm?.id == alarmIdToStop) {
            activeAlarm = null
            stopPlayerAndCleanup()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelfResult(startId)
        } else {
            stopSelfIfIdle()
        }
    }

    private fun startAlarmEffects(alarm: Alarm) {
        if (alarm.soundUri != SILENT) {
            val gradual = config.increaseVolumeGradually
            val requested = alarm.soundUri.toUri()
            val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            mediaPlayer = startAlarmPlayer(requested, gradual)
                ?: fallback?.takeIf { it != requested }?.let { startAlarmPlayer(it, gradual) }
            val current = mediaPlayer
            if (gradual && current != null) rampPlayer(current, SystemClock.elapsedRealtime())
        }

        if (alarm.vibrate) {
            vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator
            runCatching {
                vibrator?.vibrate(VibrationEffect.createWaveform(
                    longArrayOf(VIBRATION_PATTERN_TIMING, VIBRATION_PATTERN_TIMING), 0
                ))
            }
        }
    }

    private fun startAlarmPlayer(uri: Uri, gradual: Boolean): MediaPlayer? = startPlaybackResource(
        create = { MediaPlayer() },
        start = { player ->
            player.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build())
            player.setDataSource(this, uri)
            player.isLooping = true
            player.prepare()
            val gain = alarmPlayerGain(0L, gradual)
            player.setVolume(gain, gain)
            player.start()
        },
        release = { it.release() },
    )

    private fun rampPlayer(player: MediaPlayer, started: Long) {
        increaseVolumeHandler.postDelayed({
            if (mediaPlayer !== player) return@postDelayed
            val gain = alarmPlayerGain(SystemClock.elapsedRealtime() - started, gradual = true)
            if (runCatching { player.setVolume(gain, gain) }.isSuccess && gain < 1f) rampPlayer(player, started)
        }, INCREASE_VOLUME_DELAY)
    }

    private fun startAutoDismiss(durationSecs: Int) {
        val owner = activeAlarm ?: return
        autoDismissHandler.postDelayed({
            if (activeAlarm === owner) {
                runCatching { notificationHelper.postMissedAlarmNotification(owner) }
                alarmController.stopAlarm(owner.id)
            }
        }, durationSecs.seconds.inWholeMilliseconds)
    }

    private fun stopPlayerAndCleanup() {
        increaseVolumeHandler.removeCallbacksAndMessages(null)
        autoDismissHandler.removeCallbacksAndMessages(null)
        val oldPlayer = mediaPlayer
        mediaPlayer = null
        runCatching { oldPlayer?.release() }
        val oldVibrator = vibrator
        vibrator = null
        runCatching { oldVibrator?.cancel() }
    }

    private fun stopSelfIfIdle() {
        if (activeAlarm == null) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        activeAlarm = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopPlayerAndCleanup()
    }

    override fun onBind(intent: Intent?) = null
}
