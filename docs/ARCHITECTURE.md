# Architecture

Single Gradle module, eight independent packages (kept in one module so that a build error cannot hide in module wiring;
each package only talks to the others through the small interfaces listed here).

| Module (package) | Responsibility | Key types |
|---|---|---|
| `ui` | Dynamic Island composables, settings dashboard, live preview | `IslandContent`, `IslandMetrics`, `SettingsApp` |
| `animation` | Spring specs, fade specs, exit delay; snaps when battery policy forbids animation | `AnimationEngine` |
| `notification` | NotificationListenerService, notification → activity mapping | `IslandNotificationListener`, `NotificationMapper` |
| `media` | MediaSession discovery + callbacks (play/pause/next/previous/seek) | `MediaIntegration` |
| `core` | Activity model, priority queue, expiry scheduling | `IslandActivity`, `IslandActivityManager` |
| `gesture` | tap, long-press, swipe left/right, swipe up | `Modifier.islandGestures` |
| `battery` | Policy: what optional work is allowed (settings + system battery saver) | `PowerPolicy`, `Policy` |
| `settings` | Preferences (StateFlow), category/app filters | `SettingsStore`, `IslandSettings` |
| `overlay` / `system` | Overlay window lifecycle + cutout geometry / system broadcasts | `OverlayController`, `CutoutGeometry`, `SystemEventsIntegration` |

## Data flow
```
Notifications ─┐
MediaSessions ─┼─► IslandActivityManager (StateFlow<List<IslandActivity>>, sorted by priority)
System events ─┘                │
                                ▼
   OverlayController: adds the window only when list ≠ empty and screen on
                                ▼
                  ComposeView ► IslandContent (compact ⇄ expanded, springs)
```

## Priorities (high → low)
incoming call 100 · ongoing call 80 · timer/alarm 70 · system banner 65 · message 60 · progress 50 · navigation 45 · live update 40 · media 30 (+1 while playing).
A user-selected activity (tap or swipe) is pinned while expanded and for 8 s after, so new arrivals never yank the island away.

## Positioning
The camera rectangle comes from `WindowMetrics.windowInsets.displayCutout` at runtime (re-read on every configuration change),
so no S26 Ultra pixel values are hard-coded. Landscape is hidden by default.
