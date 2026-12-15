# Samsung Dynamic Island (Galaxy S26 Ultra / One UI)

Native Kotlin + Jetpack Compose app that draws an iPhone-style Dynamic Island around the front camera
and fills it with real Android data: media sessions, call notifications, app notifications, timers,
progress, charging, Bluetooth, headphones and volume.

**Status: source complete, NOT compiled or run by the author.** It was written without an Android SDK, so the first
`Sync` / build may show small compile errors. Please report them (paste the Gradle output) and they get fixed quickly.
No battery or performance numbers exist yet; `scripts/measure_battery.sh` produces them on your phone.

## Build and install (≈5 minutes)
1. Install **Android Studio Ladybug (2024.2) or newer** (it bundles JDK 17).
2. `File ▸ Open` this folder. Let Gradle sync (needs internet once). If the Gradle wrapper jar is missing, Android Studio
   offers to use its own Gradle 8.9; accept.
3. Phone: enable *Developer options ▸ USB debugging* (or Wireless debugging), connect it.
4. Run the `app` configuration (▶), or build an APK:
   - Studio: `Build ▸ Build Bundle(s) / APK(s) ▸ Build APK(s)`
   - CLI: `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`
     (signed with the debug key so it installs; use your own keystore for anything you share).
   - `adb install -r app/build/outputs/apk/release/app-release.apk`
5. Unit tests: `./gradlew test`.

## First-run permissions
See [docs/PERMISSIONS.md](docs/PERMISSIONS.md). In short: Notification access + Display over other apps, then on
Samsung set Battery ▸ Unrestricted for the app and remove it from *Sleeping apps*.

## Documentation
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): modules and data flow
- [docs/BATTERY.md](docs/BATTERY.md): what keeps it cheap and how to verify
- [docs/COMPATIBILITY_AND_TESTING.md](docs/COMPATIBILITY_AND_TESTING.md): feature support matrix and test checklist

## Get the APK without installing Android Studio
1. Create a new GitHub repository and upload the contents of this folder (keep the `.github` folder).
2. Open the **Actions** tab ▸ **Build APK** ▸ **Run workflow**.
3. When it finishes (~5 min), download `dynamic-island-apk` from the run page; unzip it to get `app-release.apk`.
4. Copy it to the phone and install (allow "install unknown apps"), then follow `docs/PERMISSIONS.md`.
