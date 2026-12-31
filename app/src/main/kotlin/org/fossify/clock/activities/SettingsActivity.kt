package org.fossify.clock.activities

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import org.fossify.clock.R
import org.fossify.clock.databinding.ActivitySettingsBinding
import org.fossify.clock.dialogs.ExportDataDialog
import org.fossify.clock.extensions.alarmManager
import org.fossify.clock.extensions.config
import org.fossify.clock.extensions.alarmController
import org.fossify.clock.extensions.openOverOtherAppsSettings
import org.fossify.clock.extensions.dbHelper
import org.fossify.clock.extensions.timerDb
import org.fossify.clock.extensions.updateWidgets
import org.fossify.clock.helpers.ALARM_NOTIFICATION_CHANNEL_ID
import org.fossify.clock.helpers.AlarmAccess
import org.fossify.clock.helpers.AlarmReadinessSetting
import org.fossify.clock.helpers.DEFAULT_MAX_ALARM_REMINDER_SECS
import org.fossify.clock.helpers.DEFAULT_MAX_TIMER_REMINDER_SECS
import org.fossify.clock.helpers.EXPORT_BACKUP_MIME_TYPE
import org.fossify.clock.helpers.ExportHelper
import org.fossify.clock.helpers.IMPORT_BACKUP_MIME_TYPES
import org.fossify.clock.helpers.BackupImportOutcome
import org.fossify.clock.helpers.ImportHelper
import org.fossify.clock.helpers.TAB_ALARM
import org.fossify.clock.helpers.TAB_CLOCK
import org.fossify.clock.helpers.TAB_STOPWATCH
import org.fossify.clock.helpers.TAB_TIMER
import org.fossify.clock.helpers.applyDpadFocusHighlight
import org.fossify.clock.helpers.applyTouchInputSetting
import org.fossify.clock.helpers.assessAlarmReadiness
import org.fossify.clock.helpers.dpadCompactTopBar
import org.fossify.clock.helpers.applyClockCard
import org.fossify.clock.theme.shomerLook
import org.fossify.clock.theme.ShomerRecolored
import org.fossify.clock.helpers.snoozeMinutesFromPicker
import org.fossify.clock.models.AlarmTimerBackup
import org.fossify.clock.models.AlarmEvent
import org.fossify.clock.models.TimerEvent
import org.greenrobot.eventbus.EventBus
import org.fossify.commons.dialogs.RadioGroupDialog
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beGoneIf
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.formatMinutesToTimeString
import org.fossify.commons.extensions.formatSecondsToTimeString
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.isOrWasThankYouInstalled
import org.fossify.commons.extensions.showPickSecondsDialog
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.APP_ICON_IDS
import org.fossify.commons.helpers.APP_LAUNCHER_NAME
import org.fossify.commons.helpers.ExportResult
import org.fossify.commons.helpers.IS_CUSTOMIZING_COLORS
import org.fossify.commons.helpers.MINUTE_SECONDS
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.helpers.TAB_LAST_USED
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.helpers.isTiramisuPlus
import org.fossify.commons.models.RadioItem
import java.time.DayOfWeek
import java.util.Locale
import kotlin.system.exitProcess

class SettingsActivity : SimpleActivity(), ShomerRecolored {
    override val dpadRows = true

    private val binding: ActivitySettingsBinding by viewBinding(ActivitySettingsBinding::inflate)
    private var exportPreflightRunning = false
    private val exportActivityResultLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument(EXPORT_BACKUP_MIME_TYPE)) { uri ->
            if (uri == null) return@registerForActivityResult
            ensureBackgroundThread {
                exportData(uri)
            }
        }

    private val importActivityResultLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            ensureBackgroundThread {
                importData(uri)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        // a margin, not padding: Android's scroll views ignore their padding when they scroll to the focused row, the
        // last rows ended up under the navigation bar
        setupEdgeToEdge(moveBottomSystem = listOf(binding.settingsBody))
        binding.settingsSoftBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.settingsSoftSelect.setOnClickListener { currentFocus?.performClick() }
        setupMaterialScrollListener(binding.settingsNestedScrollview, binding.settingsAppbar)
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.settingsAppbar, NavigationIcon.None)
        dpadCompactTopBar(binding.settingsAppbar, binding.settingsNestedScrollview)

        setupCustomizeColors()
        setupUseEnglish()
        setupLanguage()
        setupHourFormat()
        setupDefaultTab()
        setupPreventPhoneFromSleeping()
        setupStartWeekOn()
        setupAlarmMaxReminder()
        setupUseSameSnooze()
        setupSnoozeTime()
        setupTimerMaxReminder()
        setupIncreaseVolumeGradually()
        setupCustomizeWidgetColors()
        setupExportData()
        setupImportData()
        setupTouchInput()
        setupAlarmReadiness()
        setupAlarmOverApps()
        updateTextColors(binding.settingsHolder)

        arrayOf(
            binding.settingsColorCustomizationSectionLabel,
            binding.settingsGeneralSettingsLabel,
            binding.settingsAlarmTabLabel,
            binding.settingsTimerTabLabel,
            binding.settingsMigratingLabel
        ).forEach {
            it.setTextColor(getProperPrimaryColor())
        }

        setupDpadNavigation()
        colorFooter()
    }

    override fun onShomerLookChanged() {
        colorFooter()
        setupDpadNavigation()
    }

    private fun colorFooter() {
        val look = shomerLook()
        binding.settingsSoftkeys.setBackgroundColor(look.bar)
        binding.settingsSoftSelect.setTextColor(look.barText)
        binding.settingsSoftBack.setTextColor(look.barText)
        binding.settingsToolbar.setTitleTextColor(look.barText)
        binding.settingsToolbar.setBackgroundColor(look.bar)
    }

    /** Keypad phones: clear focus highlight on every row, the first one focused on open. */
    private fun setupDpadNavigation() {

        val items = ArrayList<View>()
        fun collect(view: View) {
            if (view.isClickable && view.id != View.NO_ID && resources.getResourceEntryName(view.id).endsWith("_holder")) {
                items.add(view)
                return
            }
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    collect(view.getChildAt(i))
                }
            }
        }
        collect(binding.settingsHolder)
        items.forEach {
            it.isFocusable = true
            it.applyClockCard()
            it.applyDpadFocusHighlight()
        }

        binding.settingsHolder.post {
            val focused = currentFocus
            if (focused == null || focused == binding.settingsNestedScrollview) {
                items.firstOrNull { it.isShown }?.requestFocusFromTouch()
            }
        }
    }

    private fun setupTouchInput() {
        binding.settingsTouchInput.isChecked = config.dpadTouchEnabled
        binding.settingsTouchInputHolder.setOnClickListener {
            binding.settingsTouchInput.toggle()
            config.dpadTouchEnabled = binding.settingsTouchInput.isChecked
            applyTouchInputSetting()
        }
    }

    /** Status only; never asks for a permission or changes an alarm. */
    private fun setupAlarmReadiness() {
        val notifications = getSystemService(NotificationManager::class.java) ?: return
        val readiness = assessAlarmReadiness(
            sdk = Build.VERSION.SDK_INT,
            exactAlarmsAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms(),
            notificationsAllowed = notifications.areNotificationsEnabled(),
            alarmChannelBlocked = notifications.getNotificationChannel(ALARM_NOTIFICATION_CHANNEL_ID)?.importance ==
                NotificationManager.IMPORTANCE_NONE,
            fullScreenAlertsAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || notifications.canUseFullScreenIntent(),
        )
        fun label(access: AlarmAccess) = getString(
            when (access) {
                AlarmAccess.ALLOWED -> R.string.dpad_allowed
                AlarmAccess.BLOCKED -> R.string.dpad_alarm_access_blocked
                AlarmAccess.NOT_REQUIRED -> R.string.dpad_alarm_no_separate_permission
            }
        )
        binding.settingsAlarmReadiness.text = buildList {
            add(getString(R.string.dpad_alarm_exact_status, label(readiness.exactAlarms)))
            add(getString(R.string.dpad_alarm_notification_status, label(readiness.notifications)))
            add(getString(R.string.dpad_alarm_full_screen_status, label(readiness.fullScreenAlerts)))
            if (readiness.nextSetting != null) add(getString(R.string.dpad_alarm_readiness_open_settings))
        }.joinToString("\n")

        val row = binding.settingsAlarmReadinessHolder
        val nextSetting = readiness.nextSetting
        if (nextSetting != null) {
            row.setOnClickListener { openAlarmReadinessSetting(nextSetting) }
        } else {
            row.setOnClickListener(null)
        }
        row.isClickable = nextSetting != null
        row.isFocusable = nextSetting != null
    }

    private fun openAlarmReadinessSetting(setting: AlarmReadinessSetting) {
        val packageUri = Uri.fromParts("package", packageName, null)
        val intent = when (setting) {
            AlarmReadinessSetting.EXACT_ALARMS -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri)
            AlarmReadinessSetting.APP_NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            AlarmReadinessSetting.ALARM_CHANNEL -> Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, ALARM_NOTIFICATION_CHANNEL_ID)
            AlarmReadinessSetting.FULL_SCREEN_ALERTS -> Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri)
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            toast(org.fossify.commons.R.string.no_app_found)
        } catch (_: SecurityException) {
            toast(org.fossify.commons.R.string.no_app_found)
        }
    }

    /** Whether a ringing alarm may open its screen on an unlocked phone; OK opens the system setting. */
    private fun setupAlarmOverApps() {
        binding.settingsAlarmOverApps.setText(
            if (Settings.canDrawOverlays(this)) R.string.dpad_allowed else R.string.dpad_not_allowed
        )
        binding.settingsAlarmOverAppsHolder.setOnClickListener { openOverOtherAppsSettings() }
    }

    private fun setupCustomizeColors() {
        binding.settingsColorCustomizationHolder.setOnClickListener {
            openColorCustomization()
        }
    }

    /**
     * Commons' own way in locks the customization behind a "get the Pro version" dialog for apps with a package name
     * not its own; this app has its own name on purpose, so the screen is opened directly.
     */
    private fun openColorCustomization() {
        Intent(applicationContext, org.fossify.commons.activities.CustomizationActivity::class.java).apply {
            putExtra(APP_ICON_IDS, getAppIconIDs())
            putExtra(APP_LAUNCHER_NAME, getAppLauncherName())
            startActivity(this)
        }
    }

    private fun setupUseEnglish() {
        binding.settingsUseEnglishHolder.beVisibleIf((config.wasUseEnglishToggled || Locale.getDefault().language != "en") && !isTiramisuPlus())
        binding.settingsUseEnglish.isChecked = config.useEnglish
        binding.settingsUseEnglishHolder.setOnClickListener {
            binding.settingsUseEnglish.toggle()
            config.useEnglish = binding.settingsUseEnglish.isChecked
            exitProcess(0)
        }
    }

    private fun setupLanguage() {
        binding.settingsLanguage.text = Locale.getDefault().displayLanguage
        if (isTiramisuPlus()) {
            binding.settingsLanguageHolder.beVisible()
            binding.settingsLanguageHolder.setOnClickListener {
                launchChangeAppLanguageIntent()
            }
        } else {
            binding.settingsLanguageHolder.beGone()
        }
    }

    private fun setupDefaultTab() {
        binding.settingsDefaultTab.text = getDefaultTabText()
        binding.settingsDefaultTabHolder.setOnClickListener {
            val items = arrayListOf(
                RadioItem(TAB_CLOCK, getString(R.string.clock)),
                RadioItem(TAB_ALARM, getString(org.fossify.commons.R.string.alarm)),
                RadioItem(TAB_STOPWATCH, getString(R.string.stopwatch)),
                RadioItem(TAB_TIMER, getString(R.string.timer)),
                RadioItem(TAB_LAST_USED, getString(org.fossify.commons.R.string.last_used_tab))
            )

            RadioGroupDialog(this@SettingsActivity, items, config.startClockTab) {
                config.startClockTab = it as Int
                binding.settingsDefaultTab.text = getDefaultTabText()
            }
        }
    }

    private fun setupHourFormat() = binding.apply {
        settingsHourFormat.isChecked = config.use24HourFormat
        settingsHourFormatHolder.setOnClickListener {
            settingsHourFormat.toggle()
            config.use24HourFormat = settingsHourFormat.isChecked
            updateWidgets()
        }
    }

    private fun getDefaultTabText() = getString(
        when (config.startClockTab) {
            TAB_CLOCK -> R.string.clock
            TAB_ALARM -> org.fossify.commons.R.string.alarm
            TAB_STOPWATCH -> R.string.stopwatch
            TAB_TIMER -> R.string.timer
            else -> org.fossify.commons.R.string.last_used_tab
        }
    )

    private fun setupPreventPhoneFromSleeping() {
        binding.settingsPreventPhoneFromSleeping.isChecked = config.preventPhoneFromSleeping
        binding.settingsPreventPhoneFromSleepingHolder.setOnClickListener {
            binding.settingsPreventPhoneFromSleeping.toggle()
            config.preventPhoneFromSleeping = binding.settingsPreventPhoneFromSleeping.isChecked
        }
    }

    private fun setupStartWeekOn() {
        binding.settingsStartWeekOn.text = resources.getStringArray(
            org.fossify.commons.R.array.week_days
        )[config.firstDayOfWeek - 1]

        val weekDays = arrayListOf(
            RadioItem(DayOfWeek.SUNDAY.value, getString(org.fossify.commons.R.string.sunday)),
            RadioItem(DayOfWeek.MONDAY.value, getString(org.fossify.commons.R.string.monday)),
            RadioItem(DayOfWeek.TUESDAY.value, getString(org.fossify.commons.R.string.tuesday)),
            RadioItem(DayOfWeek.WEDNESDAY.value, getString(org.fossify.commons.R.string.wednesday)),
            RadioItem(DayOfWeek.THURSDAY.value, getString(org.fossify.commons.R.string.thursday)),
            RadioItem(DayOfWeek.FRIDAY.value, getString(org.fossify.commons.R.string.friday)),
            RadioItem(DayOfWeek.SATURDAY.value, getString(org.fossify.commons.R.string.saturday)),
        )

        binding.settingsStartWeekOnHolder.setOnClickListener {
            RadioGroupDialog(
                activity = this,
                items = weekDays,
                checkedItemId = config.firstDayOfWeek
            ) { day ->
                val firstDayOfWeek = day as Int
                config.firstDayOfWeek = firstDayOfWeek
                binding.settingsStartWeekOn.text = resources.getStringArray(
                    org.fossify.commons.R.array.week_days
                )[config.firstDayOfWeek - 1]
            }
        }
    }

    private fun setupAlarmMaxReminder() {
        updateAlarmMaxReminderText()
        binding.settingsAlarmMaxReminderHolder.setOnClickListener {
            showPickSecondsDialog(
                curSeconds = config.alarmMaxReminderSecs,
                isSnoozePicker = true,
                showSecondsAtCustomDialog = true
            ) {
                config.alarmMaxReminderSecs = if (it != 0) it else DEFAULT_MAX_ALARM_REMINDER_SECS
                updateAlarmMaxReminderText()
            }
        }
    }

    private fun setupUseSameSnooze() {
        binding.settingsSnoozeTimeHolder.beVisibleIf(config.useSameSnooze)
        binding.settingsUseSameSnooze.isChecked = config.useSameSnooze
        binding.settingsUseSameSnoozeHolder.setOnClickListener {
            binding.settingsUseSameSnooze.toggle()
            config.useSameSnooze = binding.settingsUseSameSnooze.isChecked
            binding.settingsSnoozeTimeHolder.beVisibleIf(config.useSameSnooze)
        }
    }

    private fun setupSnoozeTime() {
        updateSnoozeText()
        binding.settingsSnoozeTimeHolder.setOnClickListener {
            showPickSecondsDialog(
                curSeconds = config.snoozeTime * MINUTE_SECONDS,
                isSnoozePicker = true
            ) {
                config.snoozeTime = snoozeMinutesFromPicker(it)
                updateSnoozeText()
            }
        }
    }

    private fun setupTimerMaxReminder() {
        updateTimerMaxReminderText()
        binding.settingsTimerMaxReminderHolder.setOnClickListener {
            showPickSecondsDialog(
                curSeconds = config.timerMaxReminderSecs,
                isSnoozePicker = true,
                showSecondsAtCustomDialog = true
            ) {
                config.timerMaxReminderSecs = if (it != 0) it else DEFAULT_MAX_TIMER_REMINDER_SECS
                updateTimerMaxReminderText()
            }
        }
    }

    private fun setupIncreaseVolumeGradually() {
        binding.settingsIncreaseVolumeGradually.isChecked = config.increaseVolumeGradually
        binding.settingsIncreaseVolumeGraduallyHolder.setOnClickListener {
            binding.settingsIncreaseVolumeGradually.toggle()
            config.increaseVolumeGradually = binding.settingsIncreaseVolumeGradually.isChecked
        }
    }

    private fun updateSnoozeText() {
        binding.settingsSnoozeTime.text = formatMinutesToTimeString(config.snoozeTime)
    }

    private fun updateAlarmMaxReminderText() {
        binding.settingsAlarmMaxReminder.text =
            formatSecondsToTimeString(config.alarmMaxReminderSecs)
    }

    private fun updateTimerMaxReminderText() {
        binding.settingsTimerMaxReminder.text =
            formatSecondsToTimeString(config.timerMaxReminderSecs)
    }

    private fun setupCustomizeWidgetColors() {
        binding.settingsWidgetColorCustomizationHolder.setOnClickListener {
            Intent(this, WidgetDigitalConfigureActivity::class.java).apply {
                putExtra(IS_CUSTOMIZING_COLORS, true)
                startActivity(this)
            }
        }
    }

    private fun setupExportData() {
        binding.settingsExportDataHolder.setOnClickListener {
            tryExportData()
        }
    }

    private fun setupImportData() {
        binding.settingsImportDataHolder.setOnClickListener {
            tryImportData()
        }
    }

    private fun readBackupSnapshot(): AlarmTimerBackup? =
        runCatching { AlarmTimerBackup(dbHelper.getAlarms(), timerDb.getTimers()) }.getOrNull()

    private fun exportData(outputUri: Uri) {
        val snapshot = readBackupSnapshot()
        if (snapshot == null) {
            toast(org.fossify.commons.R.string.exporting_failed)
            return
        }
        // The provider has already created the document. If rows disappeared while
        // the picker was open, write a valid empty backup rather than leaving an empty file.
        ExportHelper(this).exportData(backup = snapshot, outputUri = outputUri) {
            toast(
                when (it) {
                    ExportResult.EXPORT_OK -> org.fossify.commons.R.string.exporting_successful
                    else -> org.fossify.commons.R.string.exporting_failed
                }
            )
        }
    }

    private fun tryExportData() {
        if (exportPreflightRunning) return
        exportPreflightRunning = true
        ensureBackgroundThread {
            val snapshot = readBackupSnapshot()
            runOnUiThread {
                exportPreflightRunning = false
                if (isFinishing || isDestroyed || !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                    return@runOnUiThread
                }
                when {
                    snapshot == null -> toast(org.fossify.commons.R.string.exporting_failed)
                    snapshot.alarms.isEmpty() && snapshot.timers.isEmpty() ->
                        toast(org.fossify.commons.R.string.no_entries_for_exporting)
                    else -> launchExportDialog()
                }
            }
        }
    }

    private fun launchExportDialog() {
        ExportDataDialog(this) { suggestedName ->
            try {
                exportActivityResultLauncher.launch(suggestedName)
            } catch (@Suppress("SwallowedException") _: ActivityNotFoundException) {
                toast(
                    id = org.fossify.commons.R.string.system_service_disabled,
                    length = Toast.LENGTH_LONG
                )
            }
        }
    }

    private fun tryImportData() {
        try {
            importActivityResultLauncher.launch(IMPORT_BACKUP_MIME_TYPES.toTypedArray())
        } catch (@Suppress("SwallowedException") _: ActivityNotFoundException) {
            toast(org.fossify.commons.R.string.system_service_disabled, Toast.LENGTH_LONG)
        }
    }

    private fun importData(uri: Uri) {
        val result = ImportHelper(
            context = this,
            dbHelper = dbHelper,
            timerDao = timerDb,
            scheduleImportedAlarm = { alarmController.scheduleNextOccurrence(it) },
        ).importData(uri)

        if (result == BackupImportOutcome.IMPORTED || result == BackupImportOutcome.PARTIAL) {
            EventBus.getDefault().post(AlarmEvent.Refresh)
            EventBus.getDefault().post(TimerEvent.Refresh)
        }
        toast(
            when (result) {
                BackupImportOutcome.IMPORTED -> org.fossify.commons.R.string.importing_successful
                BackupImportOutcome.NO_NEW_ENTRIES -> org.fossify.commons.R.string.no_new_entries_for_importing
                BackupImportOutcome.PARTIAL -> R.string.backup_import_partial
                BackupImportOutcome.FAILED -> R.string.backup_import_failed
            }
        )
    }
}
