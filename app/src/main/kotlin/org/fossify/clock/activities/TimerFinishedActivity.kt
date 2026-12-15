package org.fossify.clock.activities

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.view.animation.AnimationUtils
import org.fossify.clock.R
import org.fossify.clock.databinding.ActivityTimerFinishedBinding
import org.fossify.clock.dpad.OkPress
import org.fossify.clock.dpad.OkPressKey
import org.fossify.commons.extensions.getFormattedDuration
import org.fossify.clock.extensions.hideTimerNotification
import org.fossify.clock.extensions.secondsToMillis
import org.fossify.clock.extensions.timerHelper
import org.fossify.clock.helpers.INVALID_TIMER_ID
import org.fossify.clock.helpers.TIMER_ID
import org.fossify.clock.models.Timer
import org.fossify.clock.models.TimerEvent
import org.fossify.clock.models.TimerState
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.isOreoMr1Plus
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * Full screen "time expired" for keypad phones, like the ringing alarm: a finished timer otherwise only rings through
 * its notification, hard to reach with keys. Left starts the timer again, right (or OK, or Back) stops it.
 */
class TimerFinishedActivity : SimpleActivity() {
    private val binding by viewBinding(ActivityTimerFinishedBinding::inflate)
    private val selection = TimerFinishedSelection()
    private val actionPress = OkPress()
    private var timer: Timer? = null
    private var handled = false
    private var sawFinished = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        showOverLockscreen()
        updateTextColors(binding.root)
        setupViews()
        EventBus.getDefault().register(this)
        loadTimer()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        loadTimer()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) actionPress.cancel()
    }

    override fun onDestroy() {
        super.onDestroy()
        EventBus.getDefault().unregister(this)
    }

    private fun setupViews() {
        val textColor = getProperTextColor()
        listOf(
            binding.timerFinishedRestart,
            binding.timerFinishedIcon,
            binding.timerFinishedStop,
            binding.timerFinishedLeftHint,
            binding.timerFinishedRightHint
        ).forEach { it.applyColorFilter(textColor) }
        binding.timerFinishedIconBackground.applyColorFilter(getProperPrimaryColor())
        binding.timerFinishedIconBackground.startAnimation(AnimationUtils.loadAnimation(this, R.anim.pulsing_animation))
    }

    private fun loadTimer() {
        val request = selection.replace(intent.getIntExtra(TIMER_ID, INVALID_TIMER_ID))
        actionPress.cancel()
        timer = null
        handled = false
        sawFinished = false
        binding.timerFinishedTime.text = ""
        binding.timerFinishedLabel.text = getString(R.string.time_expired)
        timerHelper.tryGetTimer(request.id) { timer ->
            runOnUiThread {
                if (!canApply(request)) return@runOnUiThread
                // The finished state may still be on its way to the database; idle is really over.
                if (timer == null || timer.state is TimerState.Idle) {
                    finishActivity()
                    return@runOnUiThread
                }
                if (timer.id != request.id) return@runOnUiThread
                this.timer = timer
                sawFinished = sawFinished || timer.state is TimerState.Finished
                binding.timerFinishedTime.text = timer.seconds.getFormattedDuration()
                binding.timerFinishedLabel.text = timer.label.ifEmpty { getString(R.string.time_expired) }
            }
        }
    }

    private fun canApply(request: TimerFinishedSelection.Request): Boolean =
        !isDestroyed && !isFinishing && !handled && selection.isCurrent(request)

    /** Act on the matching key-up for the timer that owned this physical press. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val restart = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> true
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BACK -> false
            else -> {
                if (event.action == KeyEvent.ACTION_DOWN) actionPress.cancel()
                return super.dispatchKeyEvent(event)
            }
        }

        val request = selection.current?.takeIf { canApply(it) && hasWindowFocus() }
        val pressBinding = selection.binding(timer?.id, event.keyCode == KeyEvent.KEYCODE_BACK)
        val key = OkPressKey(event.keyCode, event.deviceId, event.downTime)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            actionPress.cancel()
            if (request != null && pressBinding != null && !event.isCanceled) actionPress.begin(key, request, pressBinding)
        } else if (event.action == KeyEvent.ACTION_UP && actionPress.release(key, request, pressBinding, event.isCanceled)) {
            if (pressBinding == TimerFinishedSelection.Binding.CLOSE_ONLY) {
                finishActivity() // Never issue a timer command until the current timer was ready on key-down.
                return true
            }
            val currentTimer = timer ?: return true
            val currentId = currentTimer.id ?: return true
            handled = true
            if (restart) {
                EventBus.getDefault().post(TimerEvent.Start(currentId, currentTimer.seconds.secondsToMillis))
            } else {
                EventBus.getDefault().post(TimerEvent.Reset(currentId))
            }
            hideTimerNotification(currentId)
            finishActivity()
        }
        return true
    }

    /** Stopped some other way (the notification, the timer screen, auto silence): nothing left to show. */
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(@Suppress("unused") event: TimerEvent.Refresh) {
        val request = selection.current ?: return
        if (request.id == INVALID_TIMER_ID || !canApply(request)) return
        timerHelper.tryGetTimer(request.id) { timer ->
            runOnUiThread {
                if (!canApply(request) || (timer != null && timer.id != request.id)) return@runOnUiThread
                when {
                    timer == null || timer.state is TimerState.Idle || timer.state is TimerState.Paused -> finishActivity()
                    timer.state is TimerState.Finished -> sawFinished = true
                    // Started again elsewhere after it finished.
                    sawFinished -> finishActivity()
                }
            }
        }
    }

    private fun showOverLockscreen() {
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )

        if (isOreoMr1Plus()) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
    }

    private fun finishActivity() {
        if (!isFinishing) {
            finish()
            overridePendingTransition(0, 0)
        }
    }
}
