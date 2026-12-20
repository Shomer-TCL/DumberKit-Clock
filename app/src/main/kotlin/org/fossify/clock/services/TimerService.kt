package org.fossify.clock.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import org.fossify.clock.R
import org.fossify.clock.extensions.getFormattedDuration
import org.fossify.clock.extensions.getOpenTimerTabIntent
import org.fossify.clock.extensions.timerHelper
import org.fossify.clock.helpers.INVALID_TIMER_ID
import org.fossify.clock.helpers.TIMER_RUNNING_NOTIFICATION_ID
import org.fossify.clock.models.Timer
import org.fossify.clock.models.TimerEvent
import org.fossify.clock.models.TimerState
import org.fossify.commons.extensions.notificationManager
import org.fossify.commons.extensions.showErrorToast
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

class TimerService : Service() {
    private val bus = EventBus.getDefault()
    private val updates = TimerNotificationRequests()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentStartId = 0

    override fun onCreate() {
        super.onCreate()
        bus.register(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        currentStartId = startId
        updates.start()
        startForeground(
            TIMER_RUNNING_NOTIFICATION_ID,
            notification(
                title = getString(R.string.app_name),
                contentText = getString(R.string.timer),
                firstRunningTimerId = INVALID_TIMER_ID
            )
        )
        if (ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            stopService()
        } else {
            updateNotification()
        }
        return START_NOT_STICKY
    }

    private fun updateNotification() {
        val request = updates.begin() ?: return
        timerHelper.readTimers { result ->
            mainHandler.post {
                if (!updates.isCurrent(request)) return@post
                if (ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    stopService()
                    return@post
                }
                // An unavailable snapshot is not proof the last running timer disappeared.
                val running = timerNotificationRows(result) ?: return@post
                val firstTimer = running.firstOrNull()
                val firstTimerId = firstTimer?.id
                val firstState = firstTimer?.state as? TimerState.Running
                if (firstTimer == null || firstTimerId == null || firstState == null) {
                    stopService()
                    return@post
                }

                val title = firstState.tick.getFormattedDuration()
                val contextText = if (firstTimer.label.isNotEmpty()) {
                    getString(R.string.timer_single_notification_label_msg, firstTimer.label)
                } else {
                    resources.getQuantityString(R.plurals.timer_notification_msg, running.size, running.size)
                }
                try {
                    startForeground(
                        TIMER_RUNNING_NOTIFICATION_ID,
                        notification(title, contextText, firstTimerId)
                    )
                } catch (e: Exception) {
                    showErrorToast(e)
                }
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(event: TimerStopService) {
        stopService()
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(event: TimerEvent.Refresh) {
        updateNotification()
    }

    private fun stopService() {
        updates.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelfResult(currentStartId)
    }

    override fun onDestroy() {
        updates.stop()
        mainHandler.removeCallbacksAndMessages(null)
        bus.unregister(this)
        super.onDestroy()
    }

    private fun notification(
        title: String,
        contentText: String,
        firstRunningTimerId: Int,
    ): Notification {
        val channelId = "simple_alarm_timer"
        val label = getString(R.string.timer)
        val importance = NotificationManager.IMPORTANCE_DEFAULT
        NotificationChannel(channelId, label, importance).apply {
            setSound(null, null)
            notificationManager.createNotificationChannel(this)
        }

        val builder = NotificationCompat.Builder(this, channelId)
            .setContentTitle(title)
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_hourglass_vector)
            .setPriority(Notification.PRIORITY_DEFAULT)
            .setSound(null)
            .setOngoing(true)
            .setAutoCancel(true)
            .setChannelId(channelId)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        builder.setContentIntent(getOpenTimerTabIntent(firstRunningTimerId))
        builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        return builder.build()
    }
}

fun startTimerService(context: Context, stillNeeded: () -> Boolean) {
    Handler(Looper.getMainLooper()).post {
        if (!stillNeeded()) return@post
        try {
            ContextCompat.startForegroundService(context, Intent(context, TimerService::class.java))
        } catch (e: Exception) {
            context.showErrorToast(e)
        }
    }
}

object TimerStopService

internal fun timerNotificationRows(result: Result<List<Timer>>): List<Timer>? =
    result.getOrNull()?.filter { (it.id ?: 0) > 0 && it.state is TimerState.Running }
