# Compatibility and testing report

**Test status:** not yet run on a device. The code was written without an Android SDK. Fill the "Result" columns yourself.

## Feature support (by design)
| Feature | Mechanism | Limit |
|---|---|---|
| Island around camera | overlay + cutout insets | hidden in landscape by default; not drawn on keyguard/AOD (system overlays are not allowed there) |
| Media (Spotify, YT Music, Samsung Music…) | MediaSession | needs notification access; players without a session do not appear |
| Calls (incl. WhatsApp/Telegram) | call-category notification | answer/decline use the notification's own buttons; no dialer role |
| Messages (WhatsApp, Telegram, Gmail, Messages, Instagram…) | notification | no inline reply (RemoteInput actions are skipped) |
| Navigation | ongoing navigation notification | text only, no live route data |
| Timers / alarm / stopwatch / screen recording | ongoing chronometer or alarm notification | mirrored, not controlled |
| Downloads / transfers / delivery / rides / sports | progress or Android 16 Live Updates notifications | only what the app publishes |
| Charging, battery low/full, Bluetooth, headphones, volume | broadcasts | volume uses an undocumented-but-stable broadcast; may differ on some builds |
| Clipboard | **not implemented** | background clipboard reads are blocked on Android 10+ without an accessibility workaround |
| Real iOS-style Live Activities | does not exist on Android | |

## Manual test checklist
| # | Test | Expected | Result |
|---|---|---|---|
| 1 | Grant both permissions, press "Show a real test banner" | pill grows around the camera, collapses after ~5 s | |
| 2 | Play Spotify, tap island | expands with artwork, scrubber, prev/play/next | |
| 3 | Pause 30 s | island disappears; playing again brings it back | |
| 4 | Receive WhatsApp message | banner for the chosen duration, tap opens the chat | |
| 5 | Incoming call | Decline/Answer buttons; ongoing call shows timer | |
| 6 | Start a Samsung Clock timer | countdown in compact view | |
| 7 | Plug in / unplug charger, charge to 100 % | charging banner, then "Fully charged" | |
| 8 | Connect Bluetooth earbuds, wired headphones, change volume | banners appear | |
| 9 | Two activities at once (music + timer) | higher priority shown, swipe left/right switches | |
| 10 | Long press | Open / Dismiss / Mute app row | |
| 11 | Rotate to landscape | island hidden (or shown if enabled) | |
| 12 | Screen off / on | no overlay while off; restored on if still active | |
| 13 | Revoke overlay permission while running | no crash; status card shows "Not granted" | |
| 14 | Rapid notification burst (adb: 50 `cmd notification post`) | no crash, no flicker | |
| 15 | Battery saver on | animations snap, no artwork | |
| 16 | `measure_battery.sh` A/B | record numbers below | |

## Measurements (to be filled)
| Case | Battery drop / 60 min | App CPU time | PSS | Wake locks | Alarms |
|---|---|---|---|---|---|
| Island disabled | | | | | |
| Enabled, idle (screen off) | | | | | |
| Enabled, active (media expanded) | | | | | |
