# Permission setup

| Permission | Why | How to grant |
|---|---|---|
| Notification access | Read notifications (messages, calls, progress, timers) and media sessions. Processed in memory, never stored or sent anywhere. | App ▸ Permissions ▸ Grant, then switch **Dynamic Island** on |
| Display over other apps | Draw the island window around the camera | App ▸ Permissions ▸ Grant ▸ allow |
| Bluetooth (nearby devices), optional | Show the name of a connecting Bluetooth device | App ▸ Permissions ▸ Allow. Without it the banner says "Bluetooth device" |

Not requested: INTERNET, foreground service, wake lock, location, accessibility, phone state, all-apps visibility.

## Installed from an APK (not Play Store)?
Android 13+ blocks notification access for sideloaded apps until you allow it:
Settings ▸ Apps ▸ Dynamic Island ▸ ⋮ ▸ **Allow restricted settings**, then grant notification access again.

## Samsung One UI: keep the listener alive
Samsung may stop listener services of apps it considers idle.
1. Settings ▸ Battery ▸ Background usage limits ▸ remove Dynamic Island from **Sleeping apps / Deep sleeping apps**; add to **Never sleeping apps**.
2. Settings ▸ Apps ▸ Dynamic Island ▸ Battery ▸ **Unrestricted**.
3. If the status in the app says "access granted but the service is not connected", tap **Reconnect service**.

## If permission is denied
The app keeps working as far as possible: without overlay permission nothing is drawn (the status card says so);
without notification access there are no notification/media activities and only the settings UI runs.
