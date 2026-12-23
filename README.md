# DailyTap — Fast Daily Money Tracker (Android APK)

Minimalist **Black & White OLED** Android expense tracker with a **live home screen widget**, **daily date**, **7-day & monthly bar graphs**, and **built-in online updates** via GitHub Releases.

## Share Link for Friends (Always Latest APK!)
Send friends this single permanent link (no GitHub login, no `.zip` to extract):
```
https://github.com/rishab-maker/DailyTap/releases/latest
```

## How Online Updates Work
1. Whenever a new version is pushed to `main` (with a bumped `versionCode` + `versionName` in `app/build.gradle.kts`), GitHub Actions automatically builds **`DailyTap-vX.Y.Z.apk`** and publishes it to **Releases**.
2. Every friend who already has DailyTap gets a gentle **Update Available** popup automatically (at most once every 24 hours) — or they can tap **Settings → Check Updates** anytime.
3. Tapping **Download** downloads the newest `.apk` straight to their phone.
4. Tap **Settings → Share App Link** to send the latest download link on WhatsApp / Telegram in one tap.

## Privacy
- All payment records stay **100% local on the phone** (no login, no ads, no cloud database).
- Internet permission is used **only** to check GitHub Releases for newer app versions.

## Optional: Permanent Signing Key (Smooth In-Place Updates Forever)
Without a permanent key, GitHub Actions creates a fresh debug signing key on each cloud build (which makes Android reject updating over an older version unless uninstalled first).

To enable seamless **"Update"** over old versions with **zero data loss**, generate one keystore once (keep it safe & never commit it!) and add these 4 GitHub **Repository Secrets** (*Settings → Secrets and variables → Actions*):
- `KEYSTORE_BASE64` — base64 text of your `release.jks`
- `KEYSTORE_PASSWORD` — keystore password
- `KEY_ALIAS` — key alias
- `KEY_PASSWORD` — key password

The workflow automatically detects those secrets and switches to signed release builds!

## Preview on PC
Open `preview/index.html` in Chrome or Edge to preview the Black & White UI, live date, and graphs.

## Credits
- **Developer:** Rishab
- **Team:** [elavanX (`@_elavanx_`)](https://www.instagram.com/_elavanx_/)
