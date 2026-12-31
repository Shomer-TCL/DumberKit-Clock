package org.fossify.clock.activities

import org.fossify.clock.helpers.recolorPickers
import org.fossify.clock.theme.ShomerRecolored
import org.fossify.clock.theme.shomerLook
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Icon
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.view.KeyEvent
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.core.widget.NestedScrollView
import org.fossify.clock.BuildConfig
import org.fossify.clock.R
import org.fossify.clock.adapters.ViewPagerAdapter
import org.fossify.clock.databinding.ActivityMainBinding
import org.fossify.clock.dpad.OkPressKey
import org.fossify.clock.dpad.ReleaseAction
import org.fossify.clock.extensions.alarmController
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.getEnabledAlarms
import org.fossify.clock.helpers.dpadCompactTopBar
import org.fossify.clock.helpers.nextClockTab
import org.fossify.clock.helpers.dpadPopupMenu
import org.fossify.clock.extensions.handleFullScreenNotificationsPermission
import org.fossify.clock.extensions.updateWidgets
import org.fossify.clock.helpers.INVALID_TIMER_ID
import org.fossify.clock.helpers.OPEN_TAB
import org.fossify.clock.helpers.PICK_AUDIO_FILE_INTENT_ID
import org.fossify.clock.helpers.STOPWATCH_SHORTCUT_ID
import org.fossify.clock.helpers.STOPWATCH_TOGGLE_ACTION
import org.fossify.clock.helpers.TABS_COUNT
import org.fossify.clock.helpers.TAB_ALARM
import org.fossify.clock.helpers.TAB_ALARM_INDEX
import org.fossify.clock.helpers.TAB_CLOCK
import org.fossify.clock.helpers.TAB_CLOCK_INDEX
import org.fossify.clock.helpers.TAB_STOPWATCH
import org.fossify.clock.helpers.TAB_STOPWATCH_INDEX
import org.fossify.clock.helpers.TAB_TIMER
import org.fossify.clock.helpers.TAB_TIMER_INDEX
import org.fossify.clock.helpers.TIMER_ID
import org.fossify.clock.helpers.TOGGLE_STOPWATCH
import org.fossify.commons.extensions.appLaunched
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.convertToBitmap
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.onPageChangeListener
import org.fossify.commons.extensions.shortcutManager
import org.fossify.commons.extensions.storeNewYourAlarmSound
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.ensureBackgroundThread
import java.time.temporal.WeekFields
import java.util.Locale

class MainActivity : SimpleActivity(), ShomerRecolored {
    override val dpadRows = true
    private val screenKeyPress = ReleaseAction()
    private var pendingScreenAction: (() -> Unit)? = null
    private val footerFocusListener = ViewTreeObserver.OnGlobalFocusChangeListener { _, _ -> refreshFooter() }
    private var focusFallbackToken = Any()
    private val tabLabels = listOf(R.string.clock, org.fossify.commons.R.string.alarm, R.string.stopwatch, R.string.timer)
    private val tabs by lazy { listOf(binding.tabClock, binding.tabAlarm, binding.tabStopwatch, binding.tabTimer) }
    private var storedTextColor = 0
    private var storedBackgroundColor = 0
    private var storedPrimaryColor = 0
    private val binding: ActivityMainBinding by viewBinding(ActivityMainBinding::inflate)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        appLaunched(BuildConfig.APPLICATION_ID)

        setupEdgeToEdge(moveBottomSystem = listOf(binding.mainHolder))

        storeStateVariables()
        val timerToOpen = if (intent.getIntExtra(OPEN_TAB, -1) == TAB_TIMER) {
            intent.getIntExtra(TIMER_ID, INVALID_TIMER_ID)
        } else {
            INVALID_TIMER_ID
        }
        initFragments()
        setupTabs()
        val restoredTab = savedInstanceState?.getInt("clock_visible_tab", binding.viewPager.currentItem)
        showScreen(restoredTab ?: binding.viewPager.currentItem, timerToOpen <= 0)
        if (timerToOpen > 0) getViewPagerAdapter()?.updateTimerPosition(timerToOpen)
        binding.softOptions.setOnClickListener { showScreenMenu() }
        binding.softCenter.setOnClickListener {
            val now = android.os.SystemClock.uptimeMillis()
            dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 0))
            dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER, 0))
        }
        binding.softContext.setOnClickListener { getCurrentScreen()?.secondaryAction()?.second?.invoke() }
        binding.root.viewTreeObserver.addOnGlobalFocusChangeListener(footerFocusListener)
        refreshFooter()
        updateWidgets()
        migrateFirstDayOfWeek()
        ensureBackgroundThread {
            alarmController.rescheduleEnabledAlarms()
        }

        getEnabledAlarms { enabledAlarms ->
            // the first start asks for everything an alarm needs (notifications, full screen, over other apps),
            // later only when there are alarms switched on
            val firstStart = !config.dpadPermissionsAsked
            config.dpadPermissionsAsked = true
            if (firstStart || !enabledAlarms.isNullOrEmpty()) {
                handleFullScreenNotificationsPermission {
                    if (!it) {
                        toast(org.fossify.commons.R.string.notifications_disabled)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateColors()
        if (config.preventPhoneFromSleeping) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        checkShortcuts()
    }

    /** The phone went from light to dark or back: nothing running, typed or listed is started anew. */
    override fun onShomerLookChanged() {
        updateColors()
        storeStateVariables()
        getViewPagerAdapter()?.onShomerLookChanged()
        recolorPickers()
    }

    private fun updateColors() {
        setupTopAppBar(binding.mainAppbar)
        dpadCompactTopBar(binding.mainAppbar, null)
        val look = shomerLook()
        binding.mainHolder.setBackgroundColor(look.page)
        binding.mainTabsHolder.setBackgroundColor(look.page)
        binding.mainSoftkeys.setBackgroundColor(look.bar)
        listOf(binding.softOptions, binding.softCenter, binding.softContext).forEach { it.setTextColor(look.barText) }
        binding.mainToolbar.setBackgroundColor(look.bar)
        binding.mainToolbar.setTitleTextColor(look.barText)
        updateTabs()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("clock_visible_tab", binding.viewPager.currentItem)
        super.onSaveInstanceState(outState)
    }

    @SuppressLint("NewApi")
    private fun checkShortcuts() {
        val appIconColor = config.appIconColor
        if (config.lastHandledShortcutColor != appIconColor) {
            val stopWatchShortcutInfo = getLaunchStopwatchShortcut(appIconColor)

            try {
                shortcutManager.dynamicShortcuts = listOf(stopWatchShortcutInfo)
                config.lastHandledShortcutColor = appIconColor
            } catch (ignored: Exception) {
            }
        }
    }

    @SuppressLint("NewApi")
    private fun getLaunchStopwatchShortcut(appIconColor: Int): ShortcutInfo {
        val newEvent = getString(R.string.start_stopwatch)
        val drawable = resources.getDrawable(R.drawable.shortcut_stopwatch)
        (drawable as LayerDrawable)
            .findDrawableByLayerId(R.id.shortcut_stopwatch_background)
            .applyColorFilter(appIconColor)
        val bmp = drawable.convertToBitmap()

        val intent = Intent(this, SplashActivity::class.java).apply {
            putExtra(OPEN_TAB, TAB_STOPWATCH)
            putExtra(TOGGLE_STOPWATCH, true)
            action = STOPWATCH_TOGGLE_ACTION
        }

        return ShortcutInfo.Builder(this, STOPWATCH_SHORTCUT_ID)
            .setShortLabel(newEvent)
            .setLongLabel(newEvent)
            .setIcon(Icon.createWithBitmap(bmp))
            .setIntent(intent)
            .build()
    }

    override fun onPause() {
        cancelScreenInput()
        getCurrentScreen()?.cancelDpadPress()
        super.onPause()
        storeStateVariables()
        if (config.preventPhoneFromSleeping) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        config.lastUsedViewPagerPage = binding.viewPager.currentItem
    }

    override fun onNewIntent(intent: Intent) {
        if (intent.extras?.containsKey(OPEN_TAB) == true) {
            val tabToOpen = intent.getIntExtra(OPEN_TAB, TAB_CLOCK)
            showScreen(getTabIndex(tabToOpen), tabToOpen != TAB_TIMER || intent.getIntExtra(TIMER_ID, INVALID_TIMER_ID) <= 0)
            if (tabToOpen == TAB_TIMER) {
                val timerId = intent.getIntExtra(TIMER_ID, INVALID_TIMER_ID)
                (binding.viewPager.adapter as ViewPagerAdapter).updateTimerPosition(timerId)
            }
            if (tabToOpen == TAB_STOPWATCH) {
                if (intent.getBooleanExtra(TOGGLE_STOPWATCH, false)) {
                    (binding.viewPager.adapter as ViewPagerAdapter).startStopWatch()
                }
            }
        }
        super.onNewIntent(intent)
    }

    private fun storeStateVariables() {
        storedTextColor = getProperTextColor()
        storedBackgroundColor = getProperBackgroundColor()
        storedPrimaryColor = getProperPrimaryColor()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, resultData: Intent?) {
        super.onActivityResult(requestCode, resultCode, resultData)
        when {
            requestCode == PICK_AUDIO_FILE_INTENT_ID && resultCode == RESULT_OK && resultData != null -> {
                storeNewAlarmSound(resultData)
            }
        }
    }

    private fun storeNewAlarmSound(resultData: Intent) {
        val newAlarmSound = storeNewYourAlarmSound(resultData)

        when (binding.viewPager.currentItem) {
            TAB_ALARM_INDEX -> getViewPagerAdapter()?.updateAlarmTabAlarmSound(newAlarmSound)
            TAB_TIMER_INDEX -> getViewPagerAdapter()?.updateTimerTabAlarmSound(newAlarmSound)
        }
    }

    internal fun showingAlarm(): Boolean = binding.viewPager.currentItem == TAB_ALARM_INDEX
    internal fun showingTimer(): Boolean = binding.viewPager.currentItem == TAB_TIMER_INDEX

    internal fun showingClock(): Boolean =
        binding.viewPager.currentItem == TAB_CLOCK_INDEX

    internal fun showingStopwatch(): Boolean =
        binding.viewPager.currentItem == TAB_STOPWATCH_INDEX

    fun updateClockTabAlarm() {
        getViewPagerAdapter()?.updateClockTabAlarm()
    }

    private fun getViewPagerAdapter() = binding.viewPager.adapter as? ViewPagerAdapter

    private fun initFragments() {
        val viewPagerAdapter = ViewPagerAdapter(supportFragmentManager)
        binding.viewPager.adapter = viewPagerAdapter
        binding.viewPager.onPageChangeListener {
            cancelScreenInput()
            updateTabs()
        }

        val tabToOpen = intent.getIntExtra(OPEN_TAB, config.startClockTab)
        intent.removeExtra(OPEN_TAB)
        if (tabToOpen == TAB_STOPWATCH) {
            config.toggleStopwatch = intent.getBooleanExtra(TOGGLE_STOPWATCH, false)
        }

        binding.viewPager.offscreenPageLimit = TABS_COUNT - 1
        binding.viewPager.currentItem = getTabIndex(tabToOpen)
    }

    private fun setupTabs() {
        tabs.forEachIndexed { index, tab ->
            tab.setText(tabLabels[index])
            tab.setOnClickListener { showScreen(index) }
        }
        updateTabs()
    }

    private fun updateTabs() {
        val look = shomerLook()
        val active = binding.viewPager.currentItem
        tabs.forEachIndexed { index, tab ->
            val selected = index == active
            tab.isSelected = selected
            tab.setTextColor(if (selected) look.focusText else look.text)
            tab.background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 6 * resources.displayMetrics.density
                setColor(if (selected) look.focusFill else look.card)
                if (selected) setStroke((2 * resources.displayMetrics.density).toInt().coerceAtLeast(1), look.accent)
            }
        }
        binding.mainToolbar.title = getString(R.string.dpad_clock_tab_title, getString(tabLabels[active]))
        refreshFooter()
    }

    internal fun refreshFooter() {
        val screen = getCurrentScreen()
        val center = getString(screen?.primaryActionLabel() ?: R.string.dpad_clock_select)
        val right = screen?.secondaryAction()?.first?.let { getString(it) }.orEmpty()
        if (binding.softCenter.text.toString() != center) binding.softCenter.text = center
        if (binding.softContext.text.toString() != right) binding.softContext.text = right
    }

    override fun onDestroy() {
        if (binding.root.viewTreeObserver.isAlive) binding.root.viewTreeObserver.removeOnGlobalFocusChangeListener(footerFocusListener)
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            cancelScreenInput()
            getCurrentScreen()?.cancelDpadPress()
        } else if (currentFocus == null || currentFocus is NestedScrollView || currentFocus === binding.viewPager) {
            if (getCurrentScreen()?.focusFirst() != true) binding.viewPager.requestFocus()
        }
    }

    private fun cancelScreenInput() {
        screenKeyPress.cancel()
        pendingScreenAction = null
        focusFallbackToken = Any()
    }

    private fun nextTab(step: Int) = showScreen(nextClockTab(binding.viewPager.currentItem, step))

    private fun showScreen(index: Int, focusPage: Boolean = true) {
        if (index !in 0 until TABS_COUNT) return
        cancelScreenInput()
        if (binding.viewPager.currentItem != index) getCurrentScreen()?.rememberFocus()
        getCurrentScreen()?.cancelDpadPress()
        binding.viewPager.setCurrentItem(index, false)
        updateTabs()
        // After ViewPager layout, request focus only for the current page and only if no newer input arrived.
        if (!focusPage) return
        val ticket = focusFallbackToken
        binding.viewPager.post {
            if (ticket === focusFallbackToken && binding.viewPager.currentItem == index && hasWindowFocus()) {
                if (getCurrentScreen()?.focusFirst() != true) binding.viewPager.requestFocus()
            }
        }
    }

    private fun showScreenMenu() {
        val items = getCurrentScreen()?.getDpadMenuItems().orEmpty() +
            (org.fossify.commons.R.string.settings to ::launchSettings)
        dpadPopupMenu(binding.softOptions).apply {
            items.forEachIndexed { index, (title, _) -> menu.add(0, index, index, title) }
            setOnMenuItemClickListener {
                items[it.itemId].second()
                true
            }
            show()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        interruptOkHoldForOtherKey(event)
        val freshDown = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
        if (freshDown) {
            cancelScreenInput()
            if (event.keyCode != KeyEvent.KEYCODE_DPAD_CENTER &&
                event.keyCode != KeyEvent.KEYCODE_ENTER &&
                event.keyCode != KeyEvent.KEYCODE_NUMPAD_ENTER
            ) getCurrentScreen()?.cancelDpadPress()
        }
        val action: (() -> Unit)? = when (event.keyCode) {
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_SOFT_LEFT -> ::showScreenMenu
            KeyEvent.KEYCODE_SOFT_RIGHT -> getCurrentScreen()?.secondaryAction()?.second ?: {}
            in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_4 -> { { showScreen(event.keyCode - KeyEvent.KEYCODE_1) } }
            KeyEvent.KEYCODE_DPAD_LEFT -> { { nextTab(-1) } }
            KeyEvent.KEYCODE_DPAD_RIGHT -> { { nextTab(1) } }
            else -> null
        }
        if (action != null) {
            val key = OkPressKey(event.keyCode, event.deviceId, event.downTime)
            // Context actions own their original focus and callback, not a
            // replacement row that happened to receive focus on key release.
            val owner = if (event.keyCode == KeyEvent.KEYCODE_SOFT_RIGHT) currentFocus ?: binding.viewPager else binding.viewPager
            when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (freshDown) pendingScreenAction = action
                    screenKeyPress.down(key, owner, hasWindowFocus(), event.isCanceled, !freshDown)
                }
                KeyEvent.ACTION_UP -> {
                    val pending = pendingScreenAction
                    pendingScreenAction = null
                    if (screenKeyPress.up(key, owner, hasWindowFocus(), event.isCanceled)) pending?.invoke()
                    refreshFooter()
                }
            }
            return true
        }
        if (getCurrentScreen()?.onDpadKey(event) == true) return true
        return super.dispatchKeyEvent(event)
    }

    private fun getCurrentScreen() = getViewPagerAdapter()?.getScreen(binding.viewPager.currentItem)

    private fun launchSettings() {
        startActivity(Intent(applicationContext, SettingsActivity::class.java))
    }

    @Deprecated("Remove this method in future releases")
    private fun migrateFirstDayOfWeek() {
        if (config.migrateFirstDayOfWeek) {
            config.migrateFirstDayOfWeek = false
            config.firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek.value
        }
    }

    private fun getTabIndex(tabId: Int): Int {
        return when (tabId) {
            TAB_CLOCK -> TAB_CLOCK_INDEX
            TAB_ALARM -> TAB_ALARM_INDEX
            TAB_STOPWATCH -> TAB_STOPWATCH_INDEX
            TAB_TIMER -> TAB_TIMER_INDEX
            else -> config.lastUsedViewPagerPage
        }
    }
}
