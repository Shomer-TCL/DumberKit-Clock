> **Shomer copy for the TCL Flip 2.** This is a copy of [DumberKit: Clock](https://github.com/lbockaj/DumberKit-Clock)
> by lbockaj (itself built on Fossify Clock), changed for the TCL Flip 2 (4058G: 240x320, no touch, no Menu key).
> The licence is unchanged (GPL-3.0, see LICENSE). Changes in this copy:
> - App id `com.shomer.clock` (debug `com.shomer.clock.debug`), so it installs beside the original.
> - The left soft key opens the screen's menu, like the Menu key below.
> - OK clicks on release and a held OK runs the row's hold action once; Up/Down move one row at a time on every
>   scrolling page (home list, Clock, Alarm, Timer, Settings, About) and scroll in fixed steps where no row is near.
> - No new number-key shortcuts; the home list keeps its 1-5.

# DumberKit: Clock
<img alt="Logo" src="graphics/icon.png" width="120" />

[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20Me%20a%20Coffee-ffdd00?style=for-the-badge&logo=buy-me-a-coffee&logoColor=black)](https://ko-fi.com/lbockaj)

A clock, alarm, stopwatch and timer for **keypad phones** – this copy is for the TCL Flip 2 (240x320, no touch);
the original targets the Qin F21, Dumber Mini and other small Android phones with a D-pad and a T9 keypad. Clock apps
are made for fingers: round dials to drag, switches to tap, alarms you swipe away. Here every screen, list and dialog
works with the keys alone, and there are no floating buttons and nothing to swipe.

It's built on [Fossify Clock](https://github.com/FossifyOrg/Clock), so it keeps its alarms, timers, stopwatch, time
zones and themes. Touch is switched off inside the app, so nothing gets pressed by accident in your pocket.

<div align="center">
<img alt="Home list" src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="19%">
<img alt="Alarms" src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="19%">
<img alt="Editing an alarm" src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="19%">
<img alt="Picking a time" src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="19%">
<img alt="Ringing alarm" src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="19%">
</div>

## Using it with the keys

The app opens on a list: **Clock**, **Alarm**, **Stopwatch**, **Timer** and, under a line, **Settings**. Next to
them you see the time, the next alarm and a running stopwatch or timer. **↑ / ↓** and **OK** open a screen, or press
**1–5** to open one straight away. **Back** in a screen returns to the list, Back on the list closes the app.

The **Menu** key shows the other actions of the screen you're on (delete, add, sort…), and lists end with a
**+** row to add a new item.

### Alarm

| Key | What it does |
| --- | --- |
| **OK** | Open the alarm's settings |
| **← / →** | Switch the alarm off / on – the switch on the right shows an arrow in the same direction |
| **Hold OK** | Switch on / off, delete |
| **Menu** | Delete the alarm, add one, sort the alarms |
| **+ Add alarm** | The last row of the list |

An alarm's settings are rows you go through with **↑ / ↓**: the time, *Repeat* (a list of the days to tick),
vibration, the sound and a label. The form ends with **Cancel** and **Save** rows.

**Picking a time** – type it on the keypad: **0730** sets 07:30. **↑ / ↓** change the selected number, **← / →**
move between hours and minutes, and **OK** goes to the next column; from the last one it moves on to *Save*.

**When the alarm rings**, the screen shows the time with *Snooze* on the left and *Dismiss* on the right, the arrows
being the keys:

| Key | What it does |
| --- | --- |
| **←**, **OK** or **Back** | Snooze |
| **→** | Turn the alarm off |

OK and Back snooze rather than dismiss, so a half-asleep key press never turns the alarm off. If the app asks how
long to snooze for, Back snoozes for the usual time.

<div align="center">
<img alt="Stopwatch with laps" src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="19%">
<img alt="Timers" src="fastlane/metadata/android/en-US/images/phoneScreenshots/7.png" width="19%">
<img alt="Time is up" src="fastlane/metadata/android/en-US/images/phoneScreenshots/8.png" width="19%">
<img alt="Clock with time zones" src="fastlane/metadata/android/en-US/images/phoneScreenshots/9.png" width="19%">
<img alt="About" src="fastlane/metadata/android/en-US/images/phoneScreenshots/10.png" width="19%">
</div>

### Stopwatch

| Key | What it does |
| --- | --- |
| **OK** | Start / pause |
| **→** | Add a lap while it's running |
| **←** | Reset while it's paused |
| **Menu** | The same actions, and sorting the laps |

Small arrows between the buttons show which of ← / → works at the moment.

### Timer

| Key | What it does |
| --- | --- |
| **→** | Start the timer |
| **←** | Pause it, or silence a finished one |
| **OK** | Edit, reset or delete the timer |
| **Menu** | Sort the timers |
| **+ New timer** | The last row of the list: duration, vibration, sound and label |

**When a timer is up**, a full screen shows its duration and *Time expired*: **←** starts it again, **→**, **OK** or
**Back** stop it. It shows up on a locked phone too.

### Clock

The big clock, the date, your own time zone and the next alarm, then the time zones you've added.

| Key | What it does |
| --- | --- |
| **OK** | Rename the time zone |
| **Hold OK** | Rename, delete |
| **Menu** | Delete the time zone, add time zones |
| **+ Add time zone** | The last row of the list |

The list of time zones opens at the first one you've added, or at a zone with the same time as yours, so you don't
have to scroll from the top. **OK** ticks a zone, **→** jumps to the green check (save) and the red cross (cancel) on
the right.

### Settings

Every option is a row you can reach with the arrows; the dialogs start on the option that's currently picked.

- **Colors** – *System* (follows Android), light, dark, dark red and other themes, or your own colors. Screens where
  changes need confirming end with **Cancel** / **Save** rows.
- **App icon** – purple by default, any other color can be picked; switching the theme doesn't change it.
- **Allow touch input** – off by default. Turn it on if you'd like to use the touchscreen in the app too.
- **24-hour format**, **first day of the week**, keeping the screen on while the app is open.
- **Alarms** – how long they ring, the volume rising gradually, one snooze time for all of them.
- **Alarm readiness** – shows whether Android allows exact alarms, alarm notifications and full-screen alerts. When a
  setting needs attention, select the row and press OK to open Android settings. It does not request permissions on its own.
- **Alarm over other apps** – shows whether the app may open the ringing alarm over other apps (see below).
- **Export / import** your alarms and timers to a file.
- **About** – the version and the full list of keys for every screen.

## What else it does

- **Works on DumberOS** – DumberOS shows no pop-up notifications, so on an unlocked phone a ringing alarm or a
  finished timer could only be heard, not stopped with the keys. The app asks once for *Display over other apps* and
  then opens the alarm screen itself. (The system page for this permission needs one touch on DumberOS.)
- No ads, no tracking and no internet access.
- Small (5 MB). Portrait only, sized for small screens. The clock's own texts come with Fossify's translations into
  many languages; the keypad texts are in English and Slovak for now.

## Install

1. Download `dumberkit-clock.apk` from the [latest release](../../releases/latest).
2. Open it on the phone and allow installing apps from that source when Android asks.
3. Start **Clock** with the purple icon and allow what it asks for: notifications, full-screen alarms and display
   over other apps.

Requires Android 8.0 or newer.

## ROM requirements

- Install identity: `com.shomer.clock` on API 26+. No specific privileged permission grant, `privapp-permissions` XML entry, platform signing, or default role is required for basic clock and stopwatch use. The Kotlin namespace `org.fossify.clock` and the existing exported stopwatch intent are not different install identities.
- Keep the Android alarm and notification services available. Keypad apps can route standard Android alarm/timer intents to the Clock app. A widget requires a launcher that hosts Android widgets; the Clock app does not replace the launcher or SystemUI.
- For alarms and timers, leave the notification channels enabled. On newer Android versions, check the app's notification, exact-alarm and full-screen access where applicable; these are Android version-specific rules or special access settings, not `privapp-permissions` entries. The existing lock-screen overlay path separately depends on Android's display-over-other-apps setting. The Settings → Alarm readiness screen reports these states.
- The TCL Flip 2 has no touch screen, and Android 11 opens the full app list for *Display over other apps*, so the
  app's own request can't be finished with the keys. Grant it ahead in the ROM, or once over adb:
  `adb shell appops set com.shomer.clock SYSTEM_ALERT_WINDOW allow`. Without it, an alarm that rings while the phone
  is in use can only be heard.
  In the ROM, an init `.rc` can set it once the phone has booted:

  ```
  on property:sys.boot_completed=1
      exec - system system -- /system/bin/cmd appops set com.shomer.clock SYSTEM_ALERT_WINDOW allow
  ```
- Stock clock: the AOSP clock (`DeskClock`, `com.android.deskclock`) also handles `SET_ALARM`, `SET_TIMER` and
  `SHOW_ALARMS`, so with both installed Android asks which app to use, and two apps can ring. Leave it out of the
  image: drop `DeskClock` from `PRODUCT_PACKAGES`, or add `overrides: ["DeskClock"]` to the Clock module
  (`android_app_import` for the `com.shomer.clock` APK). Use the stock module's name on the target build if it differs.
- No power-save (Doze) allowlist is needed: alarms are set with `setAlarmClock`, which Android lets through Doze and
  app standby, and the upcoming-alarm notice uses `setExactAndAllowWhileIdle`. A `<allow-in-power-save>` entry
  would not change either.
- Check scheduled delivery, lock-screen alarms, permission denial and physical D-pad/flip behavior using the [device checklist](docs/alarm-device-checks.md) on the target ROM.

## Build

Use JDK 17 and Android SDK platform 36. Build with the checked-in Gradle wrapper.

```bash
./gradlew assembleFossRelease
```

The APK ends up in `app/build/outputs/apk/foss/release/`. If release signing is not configured, the APK is unsigned.

See [alarm device checks](docs/alarm-device-checks.md) for the deferred keypad and permission checks to run before release.

## Test workflow

**Android end-to-end checks** runs the FOSS debug unit suite, installs the debug APK on a fresh Android 11 AOSP emulator, starts the stopwatch, records a lap, pauses and resets via injected D-pad keys. Open **Actions → Android end-to-end checks → Run workflow** for a manual run. The workflow has read-only repository permissions and does not sign release APKs, upload artifacts, publish, or touch a physical phone. It does not replace Flip 2 hardware acceptance.

## License

DumberKit: Clock is free software under the [GNU General Public License v3.0](LICENSE).

## Credits

The core of the app is [Fossify Clock](https://github.com/FossifyOrg/Clock) and its
[Commons](https://github.com/FossifyOrg/Commons) library (GPL-3.0) – alarms, timers, the stopwatch, time zones, themes
and translations come from there. DumberKit: Clock is a modified version, reworked in 2026 for keypad navigation and
small screens. Thanks to the Fossify team and its translators.
