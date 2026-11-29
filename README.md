# iOSDroid Launcher

An iOS-style home screen for Android (Kotlin + Jetpack Compose) with a **Dynamic Island** overlay.

## Features
- Home screen: big clock widget, paged 4-column app grid with rounded icons, glass dock (Phone, Messages, Browser, Camera)
- Dynamic Island pill that grows out of the camera cutout with spring animation
  - **Charging**: green ring fills to your battery level with a bolt and percentage
  - **Earbuds / Bluetooth audio connected**: earbuds icon with the device name
  - **Unplugged**: battery ring and percentage
- Chime sounds for each event (synthesized, original)
- "Test" buttons on the home screen to preview every animation without a charger or earbuds

## New: iOS status bar + time widgets
- **iOS status bar**: time on the left; Wi-Fi or signal bars and a battery with the percentage inside (green while charging, red at 20% or less) on the right. It is drawn as an overlay, so it also covers the status bar in other apps. In the launcher it is transparent over the wallpaper. Use the "iOS bar" chip to turn it on or off.
- **Today page** (swipe right from the first home page): analog clock, digital clock + date, and a 4-city world clock.
- **Real Android widgets** you can add on any launcher: "iOS Clock (digital)" and "iOS Clock (analog)" from the widget picker.

## Build
**Android Studio:** open this folder, let it sync, press Run (phone with USB debugging).

**GitHub:** push to a repo; the included workflow builds `app-debug.apk` under Actions > Artifacts.

## First run
1. Open the app and tap **Grant permissions**: allow "Display over other apps", notifications, and Nearby devices (Bluetooth).
2. Settings > Apps > Default apps > Home app > **iOSDroid**.
3. Use the Test buttons to preview.

## Customize
- Island position: `TOP_MARGIN_DP` in `IslandView.kt` (match your camera hole).
- Island size: `COMPACT_DP`, `WIDE_DP`, `TALL_DP`.
- Tones: add `tone_charge.ogg`, `tone_earbuds.ogg`, `tone_unplug.ogg` to `app/src/main/res/raw/`.
- Wallpaper: gradient in `LauncherActivity.kt`.

## Notes
- The status bar overlay depends on the phone maker. On some phones the real status bar still draws over it, and the notification shade can show beneath or above it. If it misbehaves, switch it off with the "iOS bar" chip.
- The signal icon is shown when the active connection is mobile data; it does not show real signal strength (that needs the phone-state permission).
- Apple's real iOS tones, icons and wallpapers are copyrighted and are not included. Use your own files.
- Some phones (Xiaomi, Oppo, Vivo, Samsung) kill background services; set battery to "Unrestricted" for this app.
- Earbud battery level is not available to normal apps, so only the name is shown.
