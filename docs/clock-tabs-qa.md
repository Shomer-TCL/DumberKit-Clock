# Clock 0.1.3: regression matrix

Original 0.1.2 review: the old Home list concealed a four-screen ViewPager; Alarm, Timer,
Clock and Stopwatch engines already supported physical, state-aware controls. Keep engine
logic unchanged. Launcher starts Clock; explicit platform alarm/timer/stopwatch intents
and timer IDs take priority. Recreate retains active tab, Settings can deliberately set
the next launcher tab (or last used). Right softkey cycles, digits 1–4 jump directly,
Clock arrows change tabs, other screens retain their existing context actions. Real Back
exits; Options is anchored to the bottom footer; settings has Select and Back hints.

## Isolated Android 11 240 × 320
- Direct launcher: time/date/local timezone and accurate next alarm/no upcoming alarm.
- Right softkey, digits and Clock arrows select all four tabs; held/cancelled keys do not repeat.
- Add/rename/delete synthetic world clock; midnight date badges and 12/24h format.
- Create future synthetic alarm, cancel draft, edit, disable/enable with Left/Right, delete.
- Timer presets 1/5/10/15/30/60 open an editable normal draft; cancel must not write/start.
- Save short synthetic timer, start/pause/reset using prior actions, confirm expiry and notification.
- Stopwatch OK start/pause, right lap, left reset; lap summary counts only completed laps.
- Settings choose Light/Dark/System and default tab; restart and confirm selection; cancel dialogs.
- Launch explicit Android alarms/timers actions and Stopwatch shortcut; preserve open timer identity.
- Check theme pixel geometry and focus at 240 × 320, compare prior alarm/notification paths and
  exported backup compatibility. Never touch actual handset alarm or notification settings during CI.

## Exact release-flavor gate
CI assembles minified/shrunk FOSS release once, retains the original unsigned output and its aligned unsigned copy, validates every archive entry byte against a saved fingerprint, and signs a separate installation copy with a newly-generated disposable CI certificate. The test key is removed on exit. The test APK is checked again against the same fingerprint immediately before emulator installation. Production signing must use the verified aligned unsigned APK, not the CI test-signed APK. This workflow does not publish a release or request a production key.

## Shortcut theme regression
Actual minified APK screenshots showed a plain white Stopwatch after opening via the action shortcut, although Clock itself had correct system light/dark. Exact Fossify Commons dependency source 6.1.6 (tag commit cbee1f1385a006f9f82c1a2c8b3722b5f0a242bd), BaseSplashActivity.onCreate, explicitly writes the stock system light/dark page and text preferences immediately before invoking the application's initActivity. A previously open single-task MainActivity therefore skipped its creation-time cleanup on the next shortcut. Clock's SplashActivity now applies its existing dropFollowedColors immediately after Commons' write and before route dispatch, only when following system; explicit themes and custom accent remain untouched. The native test asserts real page colors after keypad tabs, explicit/system looks and the external shortcut, plus actual summary card pixels and two visible lap rows.
