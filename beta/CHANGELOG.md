# Changelog

## v0.4.0 · *Golden hour over the hills* — 2026-12-22
The fourth verse of the series. 🌄

### Highlights
- **Master widget (4×3)**: every Aurora function on your home screen in a
  single widget — theme, scenes, show/hide, play/pause, flashlight, timer,
  compass, weather, favorite app, Do Not Disturb, camera and settings, with a
  live header (mini ring, theme, battery % and state).
- **Widgets that keep themselves fresh**: battery % refreshes the widget the
  moment it changes, they redraw after a reboot or after updating the app, and
  they repaint when you resize them. The compact ring now shows the **% inside
  the arc**, the scene button shows the **active scene**, and the switch turns
  **amber** when the ring is hidden.
- **Anti burn-in**: the ring drifts a few pixels on a schedule so it never
  parks the same pixels for hours (with a switch in Settings).
- **Calls at a glance**: an incoming call shows the caller's name in a pill
  above the ring, with the same behavior as the notification bubble.
- **Hang up from the ring**: while the phone rings, the pill shows a red ✕
  that rejects the call with one tap, and the caller's name is always fully
  visible (the pill widens to fit it).
- **Sensor alerts that fit the design**: the camera/microphone badge now
  detaches from a ring dot, drops down and unfolds into the bubble — with
  animated dots while the sensor is in use.
- **Flashlight brightness**: a slider to pick the torch level (Android 13+;
  older phones get full brightness).
- **Heat protection**: a thermometer flash when the battery passes 40 °C and a
  *heat mode* that calms the notification glow while it's hot.
- **Anti-kill guide**: a new screen with the exact steps for your brand
  (Xiaomi, Samsung, Huawei, OPPO, Vivo or stock) so the ring survives
  background restrictions — the #1 reason the ring disappears.
- **Quieter service**: the foreground notification is now invisible on the
  lock screen, never badges and never makes a sound.
- **Status bar (optional, Shizuku)**: hide the Wi‑Fi, signal and battery icons
  or the clock, so only Aurora's ring shows. Third-party, optional, fully
  local.
- **Landscape**: the ring, the quick-action cascade and the call pill now lay
  out correctly in horizontal, and touches near the status bar work again.
- **Welcome video** with soft music (plays once, replayable from About) and a
  new banner across the app.

### Fixed
- The call pill could show only its status dot: the text had no room (the pill
  was as wide as the ring), so the caller's name never appeared. The pill now
  sizes itself to the text and the ring stays anchored in place.
- The ring broke its shape after answering a call: the arc was drawn at more
  than twice its size and the bubbles lost their alignment (the arc radius was
  derived from the window center instead of the ring size).
- Ring gestures no longer miss taps near the edge of the screen in landscape.
- The compact widget mixed languages when the app language differed from the
  phone's (e.g. «Tema» next to «Scene»): every label is now resolved by the
  app itself.
- Only the first button of the compact widget responded to taps (stale
  immutable PendingIntents).
- Battery % read as 0 on Xiaomi/MIUI (falls back to the sticky broadcast).

### Privacy
No Internet permission, no analytics, no accounts. Weather remains the only
network feature and it's optional. Everything is local.

## v0.3.1 · *Colors painting the morning* — 2026-12-19 (stable; the beta was promoted)
The third verse of the series. 🎨

### Highlights
- **Welcome video**: on first install a centered popup appears with the animated
  aurora, "Welcome to Aurora Ring" and soft music — it plays **once and the
  window closes by itself**; a "Start the guided tour" button jumps straight
  to the tour. It's also replayable from About.
- **Percentage on top**: battery % above the ring with a split arc and a number
  that rolls into place (optional) + a slider to move it horizontally.
- **New icon sets**: Sets 3-6 (81 icons + a button kit for the hub).
- **About Aurora Ring** with the EMJ Apps identity and a collapsible version
  series (with the features of each version).
- **Clearer settings**: unified "Adapt to background" (Fixed · Smooth · Off),
  "Hide in landscape" next to the Ambient rules and a reordered preview
  (chips no longer get cut off).
- **Reposition** with visible coordinates and X/Y sliders (reaches the edge of
  the status bar).
- **New banner** across the app (WebP, much lighter).
- **Renovated website**: tabs, background video, self-hosted fonts and
  visit/download counters.

### Fixed
- The message bubble stays **tappable with ring gestures turned off** (the
  ring still passes touches to the app below).
- Presets no longer switch the battery % off.
- The % no longer overflows the screen when rotating the phone.
- The preview no longer overflows on Xiaomi/MIUI.

### Privacy
No Internet permission, no analytics, no accounts. Weather remains the only
network feature and it's optional. Everything is local.

## v0.3.0-beta · *First light over the horizon* — 2026-12-16
The second verse of the series. 🌅 Now Aurora Ring.

### Highlights
- **New identity**: the app is now **Aurora Ring** (panoramic dawn banner
  uncropped on black, new icon and the phrase «Inspired by iPhone ·
  Designed for Android»). The `applicationId` doesn't change: update without
  losing your settings.
- **Redesigned settings**: settings search, **live preview** of the ring (with
  charging and low-battery simulations), modern switches, reordered sections
  (Customize, Behavior, At a glance, Permissions, Position & control,
  Information) and cards tinted with your theme color.
- **At a glance** (new): brief flashes in the ring center — clock and alarm
  every 15 min–2 h, **weather** with Open-Meteo (only if you enable it: it
  asks for internet and location just for that), special moments (charger,
  100%, battery ≤20%) and a visible **timer** (1/5/10/15 min).
- **Animations**: 8 styles (Folding, Soft, Circle, Bounce, **Spin, Slide,
  Wave, Pop**), 4 speeds (Fast, Normal, Slow and **Super slow**) plus master
  and charging-animation switches.
- **Background adaptation**: the ring darkens its colors over light apps
  (it only measures the brightness behind the ring, no screenshots saved).
- **Softer charging**: blue glow and a flash when the lap completes.
- **Full English in the app**: **System / Español / English** selector in
  Information, applied instantly (the site already was).
- **Refreshed widgets** (gradient background, halo and new pills).
- **QA on Pixel and Xiaomi (MIUI 14)** with fixes: settings scroll jumping,
  stuck "Ring: active" status, reinforced adaptive sampling and a looped crash
  in app detection (inherited) resolved.

### Privacy
Offline by default, no analytics, no accounts. Weather is the only network
feature and it's **optional** (Open-Meteo, keyless; location only if you enable
it). Notification contents are never read: only the sender package (for its
icon). Everything local.

### Known in this beta
- MIUI may reset "Draw over other apps" and unbind accessibility after
  install/update: if the ring doesn't show or adapt, re-enable it in
  Settings → Accessibility (the app warns you in Permissions).
- Battery %, the "Do not disturb" schedule and weather are **off** on purpose.
- Requires Android 12+ (API 31).

## v0.2.0-beta · *Lights dancing in the sky* — 2026-12-15
First public beta. 🌅

### Highlights
- **Status ring** in the corner of the screen: battery (arc with per-level
  color), signal, network (Wi‑Fi/4G/5G), playing music and the notifying app icon.
- **10 themes + random combinations** 🎲 and named **Scenes**.
- **Optional ring gestures**: tap = settings · long-press = quick actions
  (▶/⏸ and torch). "Decorative" mode if you don't want gestures.
- **Optional battery %** inside the ring.
- **"Do not disturb" schedule** to hide the ring automatically.
- **Per-app hiding** (e.g. banking) with animation and no window trace.
- **Configurable entry animation** (4 styles × 3 speeds).
- **Quick Settings tile**: one tap shows/hides the ring.
- **3 home-screen widgets**: mini ring (theme/scenes), switch and quick
  actions (media/torch).
- **Safe zone**: the ring never covers the status bar or the camera cutout.
- **Configurable haptic feedback**.
- **"About" screen** with the poetic version series.

### Privacy
No Internet permission, no analytics, no accounts. Notification contents are
never read: only the sender package (for its icon). Everything local.

### Known in this beta
- MIUI may reset "Draw over other apps" on reboot/update.
- Requires Android 12+ (API 31).

## v0.1.0 · *Lights dancing in the sky*
First internal version (base ring, themes, app hiding, animations).
