# Battery design

## What the app does NOT have
No foreground service · no wake locks · no alarms/WorkManager · no polling loops · no network permission ·
no location · no accessibility service · no continuous animation.

## How idle stays idle
| Rule | Implementation |
|---|---|
| Nothing resident but the system-bound listener | `NotificationListenerService` is bound by the system; the app adds no service of its own |
| No overlay while idle | `OverlayController` adds the window only for a non-empty activity list and removes it (and disposes Compose) afterwards |
| Screen off ⇒ nothing | `ACTION_SCREEN_OFF` removes the window; `SCREEN_ON` restores it only if something is active |
| Expiry without timers | one coroutine sleeps until the earliest deadline; none exists when nothing expires |
| Media progress | stored as position + timestamp + speed; extrapolated in the UI at 1 Hz **only** while expanded, playing and visible |
| Call/timer clocks | 1 Hz tick only while such an activity is on screen |
| Charging | `BATTERY_CHANGED` is registered only while plugged in and dropped after "fully charged" |
| Bitmaps | artwork scaled to ≤192 px once per track; app icons 96 px in an 8-entry LRU; large icons decoded only for messages/calls |
| Window size | touch window is only as big as the pill, resized once per state change (not per frame) |
| Battery-saver mode (manual, or follows system) | no springs (snap), no progress ticking, no artwork, no indeterminate animation |

## How to measure (nothing here is a claim; run it)
1. `scripts/measure_battery.sh island_off 60` with the master switch **off**, then `island_on 60` with it **on**, same apps and brightness, device unplugged.
2. Compare `batterystats_pkg.txt` (estimated power, CPU time), `meminfo.txt` (PSS), `wakelocks.txt` (expect empty), `alarm_count.txt` (expect 0).
3. Active case: use the Perfetto command printed by the script, then check frame pacing with `gfxinfo`.
4. Record results in `docs/COMPATIBILITY_AND_TESTING.md`.
