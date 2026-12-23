![Fold Live](docs/banner.png)

# Fold Live 1.3.0 · Folio edition

> **Fold Live is designed to work only with [Folio](https://github.com/3n1r0pia/folio/releases/latest).**
> Folio must be installed and set as your default Home app. Download it from the [Folio releases page](https://github.com/3n1r0pia/folio/releases/latest).

A glass folding animation that plays on both screens while you open and close your foldable. By **3n1r0pia**.

> **Optimized only for the Samsung Galaxy Z Fold 8.** It is not guaranteed to work on other foldables. If you have a problem, please [open an issue](https://github.com/3n1r0pia/fold-live/issues) and tell me your device model and what happened.

## Features

**Animation**
- Two animations, chosen from the Home tab: **Classic** (one half of the inner screen folds) and **Book** (both halves open together from the hinge, like a book, while the cover screen fades out).
- Three glass styles, chosen from the Home tab: **Clear**, **Blur** and **Liquid**.
- **Liquid Glass:** refracting edge, bright glass rim and slight colour dispersion; width and intensity sliders. Its corner roundness grows with its width.
- **Blur Glass:** frosted blur with an amount slider; it spreads across the whole cover screen.
- Smooth on both screens (about 110 frames per second in our tests on the Fold 8).
- Window corners match the **rounded screen corners you set in Folio**.
- Hold the hinge still and the picture stays frozen (for up to 30 seconds). Turn on **Stop animation when held still** to return to the normal screen after a delay you choose (0.5–5 seconds); it starts again when you move the hinge.

**Folio integration**
- Uses a picture of Folio's own Home, so the incoming screen is never black.
- Uses **the same wallpaper as Folio** (your own photo or one of Folio's) as the background layer, automatically: there is nothing to choose or switch on.
- Reads Folio's screen-corner radius.
- The Home tab shows three checks: **Shizuku**, **Folio** and **Device access** (fold data and permissions). If Folio is missing, is not your Home app, or does not answer, a card at the bottom of the page gives you the matching button (download, choose Home app, or contact me).
- A notice on first start reminds you that Folio is required.

**Fine control (Effect tab)**
- Glass material, blur amount, Liquid Glass width and intensity.
- **Motion glass:** tilt the phone during the fold to change the perspective, with a sensitivity slider for each screen, smoothing and recenter.
- **Advanced** (switch on, with a warning): stretch and perspective for each screen, hinge open/closed thresholds, hinge jitter tolerance, anti-aliasing strength. Every slider has a Reset button.

**More tab and extras**
- Keep the cover screen awake when closing (optional, uses Shizuku).
- Auto-rotate recovery, in case the screen gets stuck in portrait or landscape.
- Quick Settings tile to turn the animation on and off.
- Starts again by itself after a reboot or an update.
- **Update check** (GitHub version): once a day the app asks GitHub whether a newer release exists and tells you with a notification and a card on the Home tab. One tap on **Update now** downloads the file, checks it and hands it to Android's installer. You can turn the daily check off under **More → App updates**.
- Diagnostics: status and connection reports, fold image recording and a drawing test (diagnostic logging is off by default).
- Open-source licenses and privacy notice inside the app.

## Permissions

| Permission / access | Why it is needed |
| --- | --- |
| **Shizuku** (`moe.shizuku.manager.permission.API_V23`) | Lets Fold Live read the hinge angle, capture the screens and place its windows. Start Shizuku (or Shizuku+) and allow Fold Live. After a reboot Shizuku normally needs restarting. |
| **Display over other apps** (`SYSTEM_ALERT_WINDOW`) | Draws the animation on top of your apps and launcher. |
| **Accessibility service** | Follows window changes so the animation matches the app on screen. It does not read screen content and does not take screenshots. If Android blocks it: App info → ⋮ → Allow restricted settings. |
| **Folio home snapshot** (`com.mccal.folio.permission.HOME_SNAPSHOT`) | Reads Folio's Home picture, wallpaper and corner radius. Granted by Android only if Folio and Fold Live are signed with the same key. |
| **Set wallpaper** (`SET_WALLPAPER`) | Applies the Samsung fold wallpaper that Fold Live needs for the hinge angle during setup. |
| **Foreground service** (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`) | Keeps the animation running in the background. |
| **Notifications** (`POST_NOTIFICATIONS`) | Needed by Android to show the service notification. Optional: it runs without. |
| **Start after boot** (`RECEIVE_BOOT_COMPLETED`) | Restarts the service after a reboot or an update. |
| **Keep awake** (`WAKE_LOCK`) | Keeps the cover screen on briefly while closing (optional feature). |
| **Internet** (`INTERNET`) | GitHub version only. Used once a day to ask GitHub for the newest release, and to download it when you tap Update. |
| **Network state** (`ACCESS_NETWORK_STATE`) | GitHub version only. Lets Android wait for a connection before the daily update check runs. |
| **Install unknown apps** (`REQUEST_INSTALL_PACKAGES`) | GitHub version only. Lets Fold Live hand the downloaded update to Android's installer after you approve it. Android asks you to allow it the first time. |
| **Privacy consent** | Asked once inside the app before the animation can start. |

## Setup

1. Install [Folio](https://github.com/3n1r0pia/folio/releases/latest) and set it as your default Home app.
2. Install the Fold Live APK from the [releases page](https://github.com/3n1r0pia/fold-live/releases/latest).
3. Start Shizuku or Shizuku+ and authorize Fold Live.
4. Follow the in-app guide: Samsung fold wallpaper, display over other apps, accessibility.
5. Turn on the animation.

## Known limits

- Android blanks the screens briefly while it switches displays; the animation cannot remove this.
- Opening and closing very fast, several times in a row, can skip or cut the animation.
- Folio and Fold Live must be signed with the same key for the Folio integration to work: use the APKs from the two release pages linked here. The official Folio build will not connect.

## Stuck rotation

Turn the animation off, then More → Auto-rotate recovery → Repair auto-rotate.

## Build

JDK 21, Android SDK 36: `./gradlew assembleGithubDebug`. For a signed release set `FOLD_KEYSTORE`, `FOLD_STORE_PASSWORD`, `FOLD_KEY_ALIAS` and `FOLD_KEY_PASSWORD` privately. Never commit a signing key.

## Problems and feedback

Please [open an issue](https://github.com/3n1r0pia/fold-live/issues) with your phone model, Android version and a short description.

## Support

Fold Live is free. If you enjoy it, you can [buy me a coffee on Ko-fi](https://ko-fi.com/3ntr0pia). Donations are optional and unlock nothing.

## License

MIT, copyright (c) 2026 3n1r0pia: see [LICENSE](LICENSE). Third-party components and their copyright notices: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

Provided "as is", without warranties; use it at your own risk. Not affiliated with or endorsed by Samsung.
