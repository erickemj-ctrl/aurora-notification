# Tester guide — Aurora Ring `v0.3.1 · Colors painting the morning`

## 0. If you're coming from 0.2.0
Install the new APK over the old one (same beta signature): **all your
settings are kept**. The app is now called **Aurora Ring**, but it's the same app.

## 1. Install and grant permissions
On first launch you'll see the permission screen. Aurora needs:
- **Display over other apps**: to draw the ring above everything.
- **Aurora — app detection** (accessibility): only used to know which app is in
  the foreground, hide the ring in the apps you choose (e.g. your bank) and
  adapt its colors to the background. **It never reads your screens or notifications.**
- **Service notifications**: a silent notice that keeps the ring alive.
- **Notification access (optional)**: only the icon of the notifying app.
- **Phone state**: signal strength and network type (4G/5G).
- **Camera (optional)**: for the torch in the quick-actions panel.
- **Location + Internet (only if you enable weather)**: solely to fetch the
  forecast from Open-Meteo. The rest of the app is 100% offline.

## 2. The basics in2 minutes
- **Tap the ring** → opens settings · **Long-press** → quick actions
  (▶/⏸, torch and timer ⏱).
- In **Customize** you'll find the **live preview**: change theme, size and
  animation and see it instantly. Try the random combination 🎲 and save your
  favorite as a **Scene**.
- In **At a glance**: clock/alarm every so often, weather (optional),
  special moments (charger, 100%, low battery) and a countdown timer.
- In **Behavior**: apps where it hides, "Do not disturb" schedule, hide in
  landscape, gestures on/off (decorative mode) and autostart.
- **Quick Settings**: add the **"Aurora Ring"** tile — one tap shows/hides the ring.
- **Home screen**: 3 widgets — mini ring (🎲 theme / scenes), switch
  (show/hide) and actions (media/torch).
- **Language**: in **Information** you can pick System / Español / English
  (applies instantly).

## 3. What we'd love you to test
1. Does the ring look good on **your** screen (size, colors, covering nothing)?
   And over **white apps** (it darkens to stay readable)?
2. Do the gestures feel right? Does decorative mode really pass touches through?
3. Does it hide where it should (banking apps, camera…) and come back after?
4. **At a glance**: do the clock/weather flashes arrive? Does the timer shout «Done!»?
5. Animations: do you like the new styles (Spin, Slide, Wave, Pop)? Does **super slow**
   feel right or too much?
6. Do the tile and widgets work on your launcher?
7. **Battery**: how much does it use per day in your normal usage? (Settings → Battery)
8. On Xiaomi/MIUI: does it survive reboots and MIUI's "cleaner"?
   Do permissions need re-enabling after an update?

## 4. Known things (not bugs)
- On **MIUI**, the overlay permission and accessibility can reset after
  install/update/reboot. The **Permissions** section warns you and takes you to the setting.
- Battery %, the "Do not disturb" schedule and weather are **off** on purpose.
- Theme names (Neon, Violet, Sun…) are proper names and stay the same in English.
- On first launch, the ring shows its status with an entry animation.

## 5. Privacy (for real)
- ❌ No internet by default · ❌ no analytics · ❌ no accounts
- ❌ Notification **contents** are never read (only the sender package name)
- ✅ Weather (optional) uses Open-Meteo keyless; location is only requested if you enable it
- ✅ Everything is stored **on your phone** (local preferences)

## 6. Questions or reports?
Testers group on Telegram: **https://t.me/+aqNAxPRv4L0wZWIx**

In the app: **Information → Report a problem** copies a minimal diagnostic
(version, Android and model) ready to paste into the group. No telemetry: you
send the report by hand.

Thanks for building Aurora with us! 🌠
