# Alarm device checks (pending)

Run these against an installed build before release; the JVM readiness tests cover status decisions, not real alarm delivery.
Use a test alarm a few minutes ahead. Restore any settings changed for the checks afterward.

| Device or API | Check | Expected |
| --- | --- | --- |
| TCL Flip 2, Android 11, 240×320 | Open Settings using only keys. Read all three readiness lines and the separate overlay row. | Exact and full-screen alerts show no separate permission. The existing overlay row still works, and focus and text fit the screen. |
| TCL Flip 2, Android 11 | Set an alarm, allow app notifications, and let it ring with the screen locked. Then repeat while unlocked using the existing overlay setting. | The existing alarm screen, audible alert, keypad snooze and dismiss still work as before. |
| Android 12/12L | Turn off exact-alarm special access; return to readiness, select its first setting, and restore access. Set a fresh test alarm. | It shows blocked, OK opens the exact-alarm settings, and status refreshes after returning. The fresh alarm rings after restoration. |
| Android 13 or newer | Disable app notifications, then restore them. After letting an alarm create its channel, disable and restore that channel separately. | The status shows blocked. OK opens app notification settings when the app is blocked and channel settings when only the alarm channel is blocked. |
| Android 14 or newer | With notifications allowed, turn full-screen alert access off and on. Test a new alarm while locked after restoring access. | Status refreshes after returning, and the row opens the full-screen alert setting only when blocked. Validate the actual locked alarm separately. |
| Supported Android version; existing alarms | Open and leave Settings without using the readiness action. Verify a previously enabled alarm and an active timer. | Alarm/timer settings and schedules are unchanged. No extra permission prompt appears just by opening Settings. |

Readiness only reports access. It is not a guarantee of delivery, volume, DND behavior, or firmware behavior.
