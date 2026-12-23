package org.fossify.clock

import org.fossify.clock.helpers.keepIconColorWithThemes
import android.app.KeyguardManager
import android.os.PowerManager
import android.provider.Settings
import org.fossify.clock.extensions.getTimerFinishedIntent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.NestedScrollView
import com.google.android.material.appbar.MaterialToolbar
import org.fossify.commons.activities.CustomizationActivity
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.views.MyAppBarLayout
import org.fossify.clock.helpers.applyDpadFocusHighlight
import org.fossify.clock.helpers.dpadCompactTopBar
import android.app.Activity
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import androidx.lifecycle.ProcessLifecycleOwner
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.getOpenTimerTabIntent
import org.fossify.clock.extensions.getTimerNotification
import org.fossify.clock.extensions.hideTimerNotification
import org.fossify.clock.extensions.postFinishedTimerNotification
import org.fossify.clock.extensions.timerHelper
import org.fossify.clock.helpers.Stopwatch
import org.fossify.clock.helpers.TimerRunOwnership
import org.fossify.clock.helpers.ignoreTouches
import org.fossify.clock.helpers.Stopwatch.State
import org.fossify.clock.models.Timer
import org.fossify.clock.models.TimerEvent
import org.fossify.clock.models.TimerState
import org.fossify.clock.services.StopwatchStopService
import org.fossify.clock.services.TimerStopService
import org.fossify.clock.services.startStopwatchService
import org.fossify.clock.services.startTimerService
import org.fossify.commons.FossifyApp
import org.fossify.commons.extensions.baseConfig
import org.fossify.commons.extensions.checkAppIconColor
import org.fossify.commons.helpers.BACKGROUND_COLOR
import org.fossify.commons.helpers.IS_SYSTEM_THEME_ENABLED
import org.fossify.commons.helpers.TEXT_COLOR
import org.fossify.commons.helpers.PREFS_KEY
import org.fossify.commons.helpers.SIDELOADING_FALSE
import org.fossify.commons.extensions.showErrorToast
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import org.fossify.clock.helpers.removeModdedAppWarning

private const val PURPLE_ICON_SET = "dumberkit_purple_icon"
private const val ICON_ALIASES_RENAMED = "dumberkit_icon_aliases_renamed"
private const val OLD_DEFAULT_BACKGROUND = 0xFF161616.toInt()
private const val OLD_DEFAULT_TEXT = 0xFFEEEEEE.toInt()
private const val MODERN_DEFAULT_CHECKED_KEY = "shomer_modern_default_checked"

class App : FossifyApp(), LifecycleObserver {

    private val countDownTimers = mutableMapOf<Int, CountDownTimer>()
    private val timerRuns = TimerRunOwnership()
    private val timerMain = Handler(Looper.getMainLooper())
    private var timerCommandVersion = 0L

    override fun onCreate() {
        super.onCreate()
        // every activity, Commons' too: TCL's MenuBar never shows
        org.fossify.clock.helpers.TclMenuBar.install(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        EventBus.getDefault().register(this)
        usePurpleIconByDefault()
        migrateRenamedIconAliases()
        useSystemThemeByDefault()
        dropOldDefaultColors()
        // Commons calls any build without one of its unused images (removed by the release shrinker) a "fake version"
        // and sends people to its website; this app is built from its own source on purpose
        baseConfig.appSideloadingStatus = SIDELOADING_FALSE
        // Commons warns about launchers losing the icon (and tells to restore the green one) before the first theme
        // pick; the icon colors work here, and the warning stopped the first pick
        baseConfig.wasAppIconCustomizationWarningShown = true
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                // keys only: touches are ignored in every screen of the app
                activity.ignoreTouches()
                // Commons' screens we can't change directly: clear focus highlight and a focused first row
                if (activity is CustomizationActivity) {
                    activity.window.decorView.post {
                        setupCustomizationForKeys(activity)
                        prepareForKeys(activity)
                    }
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                // runs inside the screen's own onCreate, before it sets up its themes
                if (activity is CustomizationActivity) {
                    activity.keepIconColorWithThemes()
                }
            }

            override fun onActivityStarted(activity: Activity) {
                // shown by Commons in the screen's onCreate, see ModdedAppWarning.kt
                activity.removeModdedAppWarning()
            }
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    /** Compact always-colored top bar, and Cancel / Save rows at the end instead of the toolbar's check icon. */
    private fun setupCustomizationForKeys(activity: CustomizationActivity) {
        val appBar = activity.findViewById<MyAppBarLayout>(org.fossify.commons.R.id.app_bar)
        val scrollView = activity.findViewById<NestedScrollView>(org.fossify.commons.R.id.customization_nested_scrollview)
        if (appBar != null) {
            activity.dpadCompactTopBar(appBar, scrollView)
        }

        val holder = activity.findViewById<ViewGroup>(org.fossify.commons.R.id.customization_holder) ?: return
        if (holder.findViewById<View>(R.id.dpad_save_cancel_rows) == null) {
            val rows = LayoutInflater.from(activity).inflate(R.layout.dpad_save_cancel_rows, holder, false)
            holder.addView(rows)

            val toolbar = activity.findViewById<MaterialToolbar>(org.fossify.commons.R.id.customization_toolbar)
            rows.findViewById<View>(R.id.dpad_save_row_holder).setOnClickListener {
                toolbar?.menu?.performIdentifierAction(org.fossify.commons.R.id.save, 0)
            }
            // cancel = leave without saving, like choosing "discard" when going back
            rows.findViewById<View>(R.id.dpad_cancel_row_holder).setOnClickListener { activity.finish() }

            // Commons puts the back arrow and the check icon back after every color change, hide them again each time;
            // the hidden save item still works for the Save row (menus only check if an item is enabled)
            toolbar?.viewTreeObserver?.addOnGlobalLayoutListener {
                if (toolbar.navigationIcon != null) {
                    toolbar.navigationIcon = null
                }
                toolbar.menu.findItem(org.fossify.commons.R.id.save)?.takeIf { it.isVisible }?.isVisible = false
            }

            // a theme picked here (not saved yet) recolors only Commons' own labels, follow them
            val themeLabel = activity.findViewById<TextView>(org.fossify.commons.R.id.customization_theme_label)
            val labels = listOf(R.id.dpad_save_row_label, R.id.dpad_cancel_row_label).mapNotNull { rows.findViewById<TextView>(it) }
            holder.viewTreeObserver.addOnPreDrawListener {
                val color = themeLabel?.currentTextColor
                if (color != null) {
                    labels.filter { it.currentTextColor != color }.forEach { it.setTextColor(color) }
                }
                true
            }
        }

        holder.findViewById<ImageView>(R.id.dpad_save_row_icon)?.applyColorFilter(ContextCompat.getColor(activity, R.color.dpad_save_green))
        holder.findViewById<ImageView>(R.id.dpad_cancel_row_icon)?.applyColorFilter(ContextCompat.getColor(activity, R.color.dpad_cancel_red))
    }

    private fun prepareForKeys(activity: Activity) {
        val rows = ArrayList<View>()
        fun collect(view: View) {
            // hidden rows too: some only show up after picking a theme (text, background, primary color)
            if (view !is EditText && view.isClickable && view.id != View.NO_ID &&
                activity.resources.getResourceEntryName(view.id).endsWith("_holder")
            ) {
                rows.add(view)
                return
            }
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    collect(view.getChildAt(i))
                }
            }
        }
        collect(activity.window.decorView)

        rows.forEach {
            it.isFocusable = true
            it.applyDpadFocusHighlight()
        }

        val focused = activity.currentFocus
        if (focused == null || focused is ScrollView || focused is NestedScrollView) {
            rows.firstOrNull { it.isShown }?.requestFocusFromTouch()
        }
    }

    /**
     * The purple launcher entry is the default one (see the manifest), so Commons' icon color setting starts as purple
     * too, otherwise its color picker and the launcher icon wouldn't match. Done once, the user's own choice later stays.
     */
    private fun usePurpleIconByDefault() {
        // Commons' check for old installs with an orange icon switches the icon to green, never wanted here
        baseConfig.wasOrangeIconChecked = true

        val prefs = getSharedPreferences(PREFS_KEY, MODE_PRIVATE)
        if (prefs.getBoolean(PURPLE_ICON_SET, false)) {
            return
        }

        val purple = ContextCompat.getColor(this, org.fossify.commons.R.color.md_purple_700)
        baseConfig.appIconColor = purple
        prefs.edit().putBoolean(PURPLE_ICON_SET, true).apply()
        if (baseConfig.appId.isEmpty()) {
            // fresh install: the purple launcher entry is already the enabled one (see the manifest)
            baseConfig.lastIconColor = purple
        } else {
            // another entry is enabled: let Commons switch the launcher entries over to the purple one
            baseConfig.lastIconColor = 0
            checkAppIconColor()
        }
    }

    /**
     * Commons looks the launcher entries up by the app id (com.shomer.clock.activities.SplashActivity.Red…), they
     * were named after the code package before, so picking another icon color failed. After the rename an update
     * starts with the default entry enabled: switch once to the color the user had picked.
     */
    private fun migrateRenamedIconAliases() {
        val prefs = getSharedPreferences(PREFS_KEY, MODE_PRIVATE)
        if (prefs.getBoolean(ICON_ALIASES_RENAMED, false)) {
            return
        }

        prefs.edit().putBoolean(ICON_ALIASES_RENAMED, true).apply()
        if (baseConfig.appId.isNotEmpty()) {
            baseConfig.lastIconColor = 0
            checkAppIconColor()
        }
    }

    /** The "System" color theme unless one was chosen; Commons only defaults to it on Android 12+. */
    /**
     * Shomer modern look (Dec 2026): the defaults are now the dark slate ones in shomer_colors.xml. Colors saved
     * earlier that are exactly Commons' old dark defaults were never picked by hand, so they are dropped once and the
     * new defaults show; any other saved colors stay.
     */
    private fun dropOldDefaultColors() {
        val prefs = getSharedPreferences(PREFS_KEY, MODE_PRIVATE)
        if (prefs.getBoolean(MODERN_DEFAULT_CHECKED_KEY, false)) {
            return
        }

        val editor = prefs.edit().putBoolean(MODERN_DEFAULT_CHECKED_KEY, true)
        if (prefs.getInt(BACKGROUND_COLOR, 0) == OLD_DEFAULT_BACKGROUND && prefs.getInt(TEXT_COLOR, OLD_DEFAULT_TEXT) == OLD_DEFAULT_TEXT) {
            editor.remove(BACKGROUND_COLOR).remove(TEXT_COLOR)
        }
        editor.apply()
    }

    private fun useSystemThemeByDefault() {
        val prefs = getSharedPreferences(PREFS_KEY, MODE_PRIVATE)
        if (!prefs.contains(IS_SYSTEM_THEME_ENABLED)) {
            baseConfig.isSystemThemeEnabled = true
        }
    }

    override fun onTerminate() {
        EventBus.getDefault().unregister(this)
        super.onTerminate()
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_STOP)
    private fun onAppBackgrounded() {
        timerHelper.readTimers { result ->
            if (result.getOrNull()?.any { it.state is TimerState.Running } == true) {
                startTimerService(this) {
                    !ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                }
            }
        }
        if (Stopwatch.state == State.RUNNING) {
            startStopwatchService(this)
        }
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_START)
    private fun onAppForegrounded() {
        EventBus.getDefault().post(TimerStopService)
        val requestedAt = timerCommandVersion
        timerHelper.readTimers { result ->
            val timers = result.getOrNull() ?: return@readTimers
            timerMain.post {
                // If an action arrived while reading, get a fresh snapshot after its ordered write.
                restoreTimers(timers, requestedAt)
            }
        }
        EventBus.getDefault().post(StopwatchStopService)
    }

    private fun restoreTimers(timers: List<Timer>, requestedAt: Long) {
        if (!ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        if (requestedAt != timerCommandVersion) {
            val retryAt = timerCommandVersion
            timerHelper.readTimers { result ->
                val fresh = result.getOrNull() ?: return@readTimers
                timerMain.post { restoreTimers(fresh, retryAt) }
            }
            return
        }
        for (timer in timers) {
            val id = timer.id ?: continue
            val state = timer.state as? TimerState.Running ?: continue
            if (timerRuns.current(id) == null) onMessageEvent(TimerEvent.Start(id, state.tick))
        }
    }

    private fun clearTimerRun(timerId: Int) {
        timerCommandVersion++
        timerRuns.clear(timerId)
        countDownTimers.remove(timerId)?.cancel()
        hideTimerNotification(timerId)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(event: TimerEvent.Reset) {
        if (event.timerId <= 0) return
        clearTimerRun(event.timerId)
        updateTimerState(event.timerId, TimerState.Idle)
    }

    private fun ifStillFinished(id: Int, action: () -> Unit) {
        if (id <= 0 || timerRuns.current(id)?.finished == false) return
        val checkpoint = timerRuns.checkpoint(id)
        timerHelper.readTimer(id) { result ->
            timerMain.post {
                if (!timerRuns.isCurrent(id, checkpoint)) return@post
                if (result.isFailure) {
                    result.exceptionOrNull()?.let { showErrorToast(it.message ?: it.javaClass.simpleName) }
                    return@post
                }
                if (result.getOrNull()?.state is TimerState.Finished && timerRuns.current(id)?.finished != false) action()
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(event: TimerEvent.DismissFinished) {
        ifStillFinished(event.timerId) { onMessageEvent(TimerEvent.Reset(event.timerId)) }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(event: TimerEvent.RestartFinished) {
        ifStillFinished(event.timerId) { onMessageEvent(TimerEvent.Start(event.timerId, event.duration)) }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(event: TimerEvent.Delete) {
        if (event.timerId <= 0) return
        timerHelper.deleteTimer(event.timerId) { result ->
            timerMain.post {
                result.fold(
                    onSuccess = {
                        clearTimerRun(event.timerId)
                        EventBus.getDefault().post(TimerEvent.Refresh)
                    },
                    onFailure = { showErrorToast(it.message ?: it.javaClass.simpleName) },
                )
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(event: TimerEvent.Start) {
        val id = event.timerId
        if (id <= 0 || event.duration <= 0L) return
        clearTimerRun(id)
        val run = timerRuns.begin(id, event.duration, SystemClock.elapsedRealtime())
        updateTimerState(id, TimerState.Running(run.duration, run.duration)) { timer ->
            if (timer == null && timerRuns.owns(id, run)) clearTimerRun(id)
        }
        val countdown = object : CountDownTimer(run.duration, 1000) {
            override fun onTick(tick: Long) {
                if (timerRuns.owns(id, run)) updateTimerState(id, TimerState.Running(run.duration, tick))
            }

            override fun onFinish() {
                if (!timerRuns.owns(id, run)) return
                run.elapsed()
                countDownTimers.remove(id)
                updateTimerState(id, TimerState.Finished) { timer ->
                    if (!timerRuns.owns(id, run)) return@updateTimerState
                    if (timer == null) {
                        timerRuns.clear(id)
                        return@updateTimerState
                    }
                    try {
                        postFinishedTimerNotification(id, getTimerNotification(timer, getOpenTimerTabIntent(id)))
                    } catch (e: Exception) {
                        showErrorToast(e)
                    }
                    showTimerFinishedScreen(id)
                    timerMain.postDelayed({
                        if (timerRuns.owns(id, run)) {
                            hideTimerNotification(id)
                            timerRuns.forgetRun(id, run)
                        }
                    }, config.timerMaxReminderSecs * 1000L)
                }
            }
        }
        countDownTimers[id] = countdown
        countdown.start()
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageEvent(event: TimerEvent.Pause) {
        val id = event.timerId
        val run = timerRuns.current(id)?.takeUnless { it.finished } ?: return
        val remaining = run.remaining(SystemClock.elapsedRealtime())
        if (remaining == 0L) return // The active countdown still owns expiration.
        clearTimerRun(id)
        updateTimerState(id, TimerState.Paused(run.duration, remaining))
    }

    /**
     * Locked or with the screen off, the notification's full screen intent opens the "time expired" screen. Unlocked
     * it would only be a pop-up notification, and DumberOS has those turned off: open the screen directly when the
     * app is in use, or from the background with "Display over other apps", like the alarm (see AlarmService).
     */
    private fun showTimerFinishedScreen(timerId: Int) {
        val keyguard = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        val power = getSystemService(POWER_SERVICE) as PowerManager
        val inForeground = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        if (!power.isInteractive || keyguard.isKeyguardLocked || !(inForeground || Settings.canDrawOverlays(this))) {
            return
        }

        try {
            startActivity(getTimerFinishedIntent(timerId))
        } catch (ignored: Exception) {
            // the notification still shows and sounds
        }
    }

    private fun updateTimerState(
        timerId: Int,
        state: TimerState,
        afterWrite: (Timer?) -> Unit = {},
    ) {
        timerHelper.changeState(timerId, state) { result ->
            timerMain.post {
                if (result.isSuccess) EventBus.getDefault().post(TimerEvent.Refresh)
                else result.exceptionOrNull()?.let { showErrorToast(it.message ?: it.javaClass.simpleName) }
                afterWrite(result.getOrNull())
            }
        }
    }
}
