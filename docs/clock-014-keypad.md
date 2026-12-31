# Clock 0.1.4 keypad contract
All four home tabs: Left/Right cycle both ways; Up/Down select rows. Left softkey Options. OK and right softkey are labelled according to selection/state. The editors retain their own directional entry and Save/Cancel controls.

| Home tab | OK | Right softkey |
| --- | --- | --- |
| Clock | Edit selected zone or add | Add zone |
| Alarm | Toggle selected ON/OFF or add | Edit selected or add |
| Timer | Start/Pause/Resume selected or add | Reset active/finished or edit ready/add |
| Stopwatch | Start/Pause/Resume | Lap running / Reset paused |

Ordinary tab changes, alarm toggles, timer start/pause/resume and stopwatch lap are one key each. Existing Options retain secondary management, presets and settings.

The scheduler, persisted models, alarm channels, permissions and receiver/service code are unchanged. Warm tabs retain their existing rows and refresh only after data invalidation. Hidden tabs stop UI listeners; live stopwatch lap projection is limited to 250ms without changing precision of the recorded times. Actual device responsiveness remains a handset acceptance check; emulator UI selector timings are not hardware benchmarks.
