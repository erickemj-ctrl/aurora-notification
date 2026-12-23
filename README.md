# Aurora Ring

> 🇬🇧 English | [Español](README.es.md)

**Inspired by iPhone · Designed for Android**

**An elegant status ring for Android: battery, signal, music, notifications and
useful at-a-glance info, in one ring.** Personal use, open source (Apache-2.0).

The ring is a permanent overlay drawn on top of your apps, in the top-right
corner, featuring:

- **Battery arc** (241.6°, like the reference) with semantic color by level and
  a blue **charging animation** (pulse, traveling segment and a flash each lap).
- **4 mobile-signal dots** in the bottom opening (how many light up = strength).
- **Contextual center** with a transform animation (crossfade + scale):
  1. **Icon of the app** that notified (~4 s), e.g. WhatsApp.
  2. **Lightning bolt** while charging.
  3. **Music note** while media is playing.
  4. **Wi‑Fi / 4G / 5G** depending on connectivity (the default state).
- **At a glance**: clock/alarm flashes, weather (optional), special moments
  (charger, 100%, low battery) and a countdown timer in the center.
- **8 entry/exit animations** and 4 speeds (up to super slow), 10 themes +
  random combinations, named Scenes, optional gestures, a "Do not disturb"
  schedule, per-app hiding, a Quick Settings tile and 3 widgets.
- **Adapts to the background**: it darkens its colors over light apps.
- **Spanish and English** throughout the app (selector in Information).

🌐 **Web:** https://erickemj-ctrl.github.io/aurora-notification/

☕ **Support the project:** https://ko-fi.com/emjapps/donate — Aurora Ring will
always be free (no paid features, no subscriptions). If it helps you, you can
buy me a coffee from **$1**; every contribution, big or small, counts.

## Requirements

- Android 12 (API 31) or newer.
- Tested on: Pixel 7 Pro and Xiaomi Redmi Note 9 Pro (Android 12, MIUI 14).

## Permissions and why

| Permission | What it's for |
|---|---|
| `SYSTEM_ALERT_WINDOW` | Draw the ring over other apps |
| `FOREGROUND_SERVICE` + `SPECIAL_USE` | Keep the ring alive in the background |
| `POST_NOTIFICATIONS` | Silent service notification |
| `READ_PHONE_STATE` / `READ_BASIC_PHONE_STATE` | Signal strength and network type (4G/5G) |
| `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` | Detect Wi‑Fi vs mobile data |
| Notification access | Detect which app notified to show **only its icon** |
| Accessibility | Know which app is in the foreground (hiding) and measure the brightness behind the ring (adaptation). It never reads content (`canRetrieveWindowContent=false`) |
| `RECEIVE_BOOT_COMPLETED` | Resume the ring after a phone reboot |
| `CAMERA` (optional) | Torch in the quick-actions panel |
| `INTERNET` + location (optional) | Only if you enable weather (`At a glance`); the rest of the app works offline |

## Privacy

- **Offline by default**: the app works without internet. Only the optional
  weather uses the network (Open-Meteo, keyless) and location, only if you turn it on.
- Notification content (title, body) is **never read, never stored and never
  leaves the process**: only the package name is used to draw its icon.
- The screenshot taken to measure background brightness is processed in memory
  and destroyed instantly; it's never saved or sent.
- Settings are stored in the app's private SharedPreferences.
- No analytics, no accounts, no tracking.

## Notes for MIUI / Xiaomi

- After **installing, updating or rebooting** the phone, the "Draw over other
  apps" permission can reset; re-enable it or the ring won't appear.
  Accessibility may unbind after an update: confirm it in
  Settings → Accessibility (the app's Permissions section warns you).
- If notification access doesn't take effect, close and reopen the app.
- Allowing **autostart** is recommended. If MIUI blocks autostart after a
  reboot, just open the app and press "Start ring".

## Installation

**From the release (recommended for testers):** download the APK from the
[latest release](https://github.com/erickemj-ctrl/aurora-notification/releases/latest),
allow installs from unknown sources in your browser/file manager, open it and
follow the permission wizard. If you're coming from 0.2.0-beta, it updates
keeping your settings.

**From source:**

1. Build: `gradlew :app:assembleRelease` (JDK 21, Android SDK with platform 37).
   Signing uses `keystore/keystore.properties` (not versioned).
2. Install: `adb install -r app/build/outputs/apk/release/app-release.apk`.
3. Open **Aurora Ring**, grant the permissions and press **Start ring**.

## Project structure

```
app/src/main/java/com/auroranotification/ring/
├── MainActivity.kt             # Settings (search, live preview, sections)
├── RingOverlayService.kt       # Foreground service + status sources
├── RingView.kt                 # Ring drawing, glyphs and animations
├── RingTheme.kt / RingSettings.kt / RingStatus.kt / RingEvents.kt
├── AuroraNotificationListener.kt  # Notification listener (package name only)
├── ForegroundAppService.kt     # Foreground-app detection (accessibility)
├── WeatherNow.kt               # Optional weather (Open-Meteo)
└── BootReceiver.kt             # Resumes the ring after boot
docs/                           # Website (GitHub Pages) + per-phase reports
beta/                           # Tester guide, changelog and release notes
```

## Credits

- Icon and banner: designs by the project author.
- Visual reference: the circular status indicator presented by Apple for the
  iPhone Duo (2026). The implementation and glyphs are original; no Apple assets
  are used. Aurora Ring is not affiliated with Apple.

## License

Apache License 2.0 — see `LICENSE`.
