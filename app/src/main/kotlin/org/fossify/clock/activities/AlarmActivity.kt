package org.fossify.clock.activities

import org.fossify.clock.helpers.recolorPickers
import org.fossify.clock.theme.ShomerRecolored
import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.view.MotionEvent
import android.view.WindowManager
import android.view.animation.AnimationUtils
import org.fossify.clock.R
import org.fossify.clock.databinding.ActivityAlarmBinding
import org.fossify.clock.dpad.OkPressKey
import org.fossify.clock.dpad.ReleaseAction
import org.fossify.clock.extensions.alarmController
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.dbHelper
import org.fossify.clock.extensions.getFormattedTime
import org.fossify.clock.helpers.ALARM_ID
import org.fossify.clock.helpers.getPassedSeconds
import org.fossify.clock.helpers.snoozeMinutesFromPicker
import org.fossify.clock.models.Alarm
import org.fossify.clock.models.AlarmEvent
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.onGlobalLayout
import org.fossify.commons.extensions.performHapticFeedback
import org.fossify.commons.extensions.showPickSecondsDialog
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.MINUTE_SECONDS
import org.fossify.commons.helpers.isOreoMr1Plus
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import kotlin.math.max
import kotlin.math.min

class AlarmActivity : SimpleActivity(), ShomerRecolored {
    companion object {
        private const val REMINDER_DRAGGABLE_BACKGROUND_ALPHA = 0.2f
        private const val REMINDER_GUIDE_SHOW_DURATION = 2000L
        private const val DRAG_ACTION_THRESHOLD_PX = 50f
    }

    private val swipeGuideFadeHandler = Handler(Looper.getMainLooper())
    private var alarm: Alarm? = null
    private var didVibrate = false
    private var snoozePickerOwner: Alarm? = null
    private var listeningForStop = false
    private val alarmKeyPress = ReleaseAction()
    private var dragDownX = 0f

    private val binding by viewBinding(ActivityAlarmBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        showOverLockscreen()
        updateTextColors(binding.root)

        if (!showAlarm(intent)) return
        setupAlarmButtons()
        setupKeys()
        EventBus.getDefault().register(this)
        listeningForStop = true
    }

    private fun showAlarm(request: Intent): Boolean {
        val id = request.getIntExtra(ALARM_ID, -1)
        val row = dbHelper.getAlarmWithId(id)?.takeIf { it.isEnabled }
        if (row == null) {
            finishActivity()
            return false
        }
        if (alarm?.id != id) {
            alarm = row
            snoozePickerOwner = null
            didVibrate = false
            dragDownX = 0f
        }
        binding.reminderTitle.text = row.label.ifEmpty { getString(org.fossify.commons.R.string.alarm) }
        binding.reminderText.text = getFormattedTime(
            passedSeconds = getPassedSeconds(),
            showSeconds = false,
            makeAmPmSmaller = false
        )
        return true
    }

    /** Keypad phones can't swipe: left / OK snooze and right dismisses, like the pictograms; no swipe hint. */
    private fun setupKeys() {
        binding.snoozeLabel.setText(R.string.dpad_alarm_snooze)
        binding.dismissLabel.setText(R.string.dpad_alarm_dismiss)
        binding.reminderGuide.visibility = View.GONE
        binding.reminderTitle.visibility = View.GONE
        colorHints()
    }

    /** The phone went from light to dark or back: the alarm keeps ringing as it is, only its colors change. */
    override fun onShomerLookChanged() {
        updateTextColors(binding.root)
        colorButtons()
        colorHints()
        recolorPickers()
    }

    private fun colorHints() {
        val textColor = getProperTextColor()
        binding.reminderLeftHint.applyColorFilter(textColor)
        binding.reminderRightHint.applyColorFilter(textColor)
    }

    /**
     * Left arrow or soft key (or OK, Back, or a volume key) snoozes; right arrow or soft key dismisses. Back and OK snooze rather than
     * dismiss so a half-asleep key press never turns the alarm off. Acted on key up: the snooze picker dialog
     * would otherwise get the key up and stop reacting to keys.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val snooze = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_SOFT_LEFT, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> true
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_SOFT_RIGHT -> false
            else -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) alarmKeyPress.cancel()
                return super.dispatchKeyEvent(event)
            }
        }

        val owner = alarm?.takeUnless { didVibrate || isFinishing }
        val key = OkPressKey(event.keyCode, event.deviceId, event.downTime)
        val focused = hasWindowFocus()
        when (event.action) {
            KeyEvent.ACTION_DOWN -> alarmKeyPress.down(key, owner, focused, event.isCanceled, event.repeatCount != 0)
            KeyEvent.ACTION_UP -> if (alarmKeyPress.up(key, owner, focused, event.isCanceled)) {
                didVibrate = true
                if (snooze) snoozeAlarm() else dismissAlarmAndFinish()
            }
        }
        return true
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        if (!hasFocus) alarmKeyPress.cancel()
        super.onWindowFocusChanged(hasFocus)
    }

    override fun onPause() {
        alarmKeyPress.cancel()
        super.onPause()
    }

    private fun colorButtons() {
        binding.reminderDraggableBackground.applyColorFilter(getProperPrimaryColor())

        val textColor = getProperTextColor()
        binding.reminderDismiss.applyColorFilter(textColor)
        binding.reminderDraggable.applyColorFilter(textColor)
        binding.reminderSnooze.applyColorFilter(textColor)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupAlarmButtons() {
        binding.reminderDraggableBackground.startAnimation(
            AnimationUtils.loadAnimation(this, R.anim.pulsing_animation)
        )
        colorButtons()

        var minDragX = 0f
        var maxDragX = 0f
        var initialDraggableX = 0f

        binding.reminderDismiss.onGlobalLayout {
            minDragX = binding.reminderSnooze.left.toFloat()
            maxDragX = binding.reminderDismiss.left.toFloat()
            initialDraggableX = binding.reminderDraggable.left.toFloat()
        }

        binding.reminderDraggable.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    alarmKeyPress.cancel()
                    dragDownX = event.x
                    binding.reminderDraggableBackground.animate().alpha(0f)
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragDownX = 0f
                    if (!didVibrate) {
                        binding.reminderDraggable.animate().x(initialDraggableX).withEndAction {
                            binding.reminderDraggableBackground
                                .animate()
                                .alpha(REMINDER_DRAGGABLE_BACKGROUND_ALPHA)
                        }

                        binding.reminderGuide.animate().alpha(0f).start()
                        swipeGuideFadeHandler.removeCallbacksAndMessages(null)
                        swipeGuideFadeHandler.postDelayed({
                            binding.reminderGuide.animate().alpha(0f).start()
                        }, REMINDER_GUIDE_SHOW_DURATION)
                    }
                }

                MotionEvent.ACTION_MOVE -> {
                    if (maxDragX <= minDragX) return@setOnTouchListener true
                    binding.reminderDraggable.x = min(
                        a = maxDragX,
                        b = max(minDragX, event.rawX - dragDownX)
                    )

                    if (binding.reminderDraggable.x >= maxDragX - DRAG_ACTION_THRESHOLD_PX) {
                        if (!didVibrate) {
                            binding.reminderDraggable.performHapticFeedback()
                            didVibrate = true
                            dismissAlarmAndFinish()
                        }
                    } else if (binding.reminderDraggable.x <= minDragX + DRAG_ACTION_THRESHOLD_PX) {
                        if (!didVibrate) {
                            binding.reminderDraggable.performHapticFeedback()
                            didVibrate = true
                            snoozeAlarm()
                        }
                    }
                }
            }
            true
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        alarmKeyPress.cancel()
        super.onConfigurationChanged(newConfig)
        setupAlarmButtons()
    }

    override fun onNewIntent(intent: Intent) {
        alarmKeyPress.cancel()
        super.onNewIntent(intent)
        setIntent(intent)
        if (!showAlarm(intent)) return
        when (intent.action) {
            AlarmClock.ACTION_DISMISS_ALARM -> dismissAlarmAndFinish()
            AlarmClock.ACTION_SNOOZE_ALARM -> {
                val durationMinutes = intent.getIntExtra(AlarmClock.EXTRA_ALARM_SNOOZE_DURATION, -1)
                if (durationMinutes == -1) {
                    snoozeAlarm()
                } else {
                    snoozeAlarm(durationMinutes)
                }
            }

            else -> {
                // no-op. user probably clicked the notification
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        swipeGuideFadeHandler.removeCallbacksAndMessages(null)
        if (listeningForStop) EventBus.getDefault().unregister(this)
    }

    private fun snoozeAlarm(overrideSnoozeDuration: Int? = null) {
        val owner = alarm ?: return
        if (overrideSnoozeDuration != null || config.useSameSnooze) {
            requestSnooze(owner, overrideSnoozeDuration ?: config.snoozeTime.coerceAtLeast(1))
            return
        }
        if (snoozePickerOwner != null) return
        snoozePickerOwner = owner
        fun choose(minutes: Int, remember: Boolean) {
            if (snoozePickerOwner !== owner || alarm !== owner || isFinishing || isDestroyed) return
            snoozePickerOwner = null
            if (remember) config.snoozeTime = minutes
            requestSnooze(owner, minutes)
        }
        showPickSecondsDialog(
            curSeconds = config.snoozeTime.coerceAtLeast(1) * MINUTE_SECONDS,
            isSnoozePicker = true,
            cancelCallback = { choose(config.snoozeTime.coerceAtLeast(1), false) },
            callback = { choose(snoozeMinutesFromPicker(it), true) }
        )
    }

    private fun requestSnooze(owner: Alarm, minutes: Int) {
        alarmController.snoozeAlarm(owner.id, minutes) { succeeded ->
            if (alarm !== owner || isFinishing || isDestroyed) return@snoozeAlarm
            if (succeeded) finishActivity() else didVibrate = false
        }
    }

    private fun dismissAlarmAndFinish() {
        alarm?.let { alarmController.stopAlarm(it.id) }
        finishActivity()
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

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onAlarmStoppedEvent(event: AlarmEvent.Stopped) {
        if (event.alarmId == alarm?.id && !isFinishing) {
            finishActivity()
        }
    }

    private fun finishActivity() {
        finish()
        overridePendingTransition(0, 0)
    }
}
