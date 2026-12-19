# Aurora Ring — `v0.3.1 · Colors painting the morning` (stable)

Thanks for being one of the first to try Aurora Ring! 🌌 Everything you need for the release.

## Contents
| File | What it is |
|---|---|
| `CHANGELOG.md` | What each version includes |
| `GUIA_TESTER.md` | How to install it, the permissions and what to test |
| `README.md` | Folder overview and quick install |

> **APKs are not stored in the repo** — download them from
> [Releases](https://github.com/erickemj-ctrl/aurora-notification/releases/latest).

## Quick install
1. Download the `.apk` to your phone (or grab it from the release page).
2. Open it and allow **"Install unknown apps"** for your browser/file manager.
   If you're coming from 0.2.0, it updates keeping your settings.
3. On first launch, follow the permission wizard (overlay + accessibility + notifications).
4. Done! The ring appears in the top-right corner.

> **Xiaomi/MIUI:** after installing or restarting, go to Settings → Apps → Aurora Ring →
> "Draw over other apps" and re-enable it if the ring doesn't show; and confirm in
> Settings → Accessibility that "Aurora — app detection" is still enabled.
> Allowing **autostart** is recommended.

## Building the APK (for the developer)
```bash
./gradlew :app:assembleRelease
# APK at app/build/outputs/apk/release/app-release.apk
```
Signing uses `keystore/keystore.properties` (not versioned). **⚠ The key
`keystore/aurora-beta.jks` is unrecoverable if lost** (backup in
`backups/keystore_respaldo/`): keep it somewhere safe — without it you cannot
publish updates for this app.

## Reporting problems
Write them in the **beta Telegram group**: https://t.me/+aqNAxPRv4L0wZWIx
- Your phone model and Android version
- What happened and what you expected
- A screenshot if you can

Or use **Information → Report a problem** inside the app: it copies a minimal
diagnostic ready to paste.

Aurora Ring **collects no data** and has no internet connection by default
(only the optional weather uses the network): your reports are the only thing
that helps us improve. 🙏
