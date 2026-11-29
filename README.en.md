<p align="center"><img src="assets/icon-512.png" width="88" alt="CDesk"></p>

# C桌面·全功能版 / CDesk Pro

[中文](README.md) | [English](README.en.md) | [繁體](README.zh-TW.md)

> **C = Car · Clean · Cheap**
> A clean home screen for old car head units, TV boxes, and Android TV. No ads, no recommendation feeds.

**Official site (direct access from mainland China): [https://gcy5.cn.mt](https://gcy5.cn.mt)** — feature overview, install steps, FAQ, and group/feedback links all live there.

> **This is the Pro build (rolling test)**: everything in the Lite build, plus — 📱 phone-scan remote control (no panic if you lose the physical remote), 🎬 media page (live / movies / music, import your own content), 🎨 theme skins and custom wallpapers. New features are validated in the Pro build first, then folded into Lite once stable.
> Just want a clean home screen, preferring stability and a small install? Pick the **[Lite build (stable)](https://github.com/gcy529/CDesk/tree/main)**. Both builds share one signature and can overwrite-install each other.

<p align="center">
  <img src="assets/monkeycode-dev-1.webp" width="420" alt="MonkeyCode cloud collaboration">
  &nbsp;&nbsp;
  <img src="assets/monkeycode-dev-2.webp" width="420" alt="iFLYTEK Spark MaaS platform">
</p>

---

## What is this

Millions of car head units and TV boxes made in China between 2015–2022 still work fine, but their stock launchers are slow, ugly, and ad-heavy, and the vendors stopped updating them long ago.

**CDesk does four things:**

| Feature | Notes |
|---|---|
| 🖥 Home replacement | Three pages (Recent / Apps / Media), defaults to "Recent", D-pad navigation |
| 🌙 Wallpapers | 4 built-in (Daylight Girl / Whale Night / Morning Light / Golden Hour) + solid color + up to 3 custom photos, with day/night auto (Morning Light 6:00–18:00, Golden Hour otherwise) |
| 📶 Live network speed | Floating display in both bottom corners, pure `TrafficStats` delta sampling, zero wake cost |
| 📁 LAN file transfer | Built-in HTTP server — scan a QR code or type the address from your phone to send APKs to the unit |

Also: media page (live / movies / music — **14 built-in audio-source test radio streams**, for testing the player only, not content provision; one tap to listen. You can also import your own playlists; favorites and recent plays are recorded), in-app language switch (Simplified / Traditional, following the system by default), and IP-based auto weather. First launch is interruption-free — the usage notes and the default-launcher guide both live under Settings, and the home screen never pops up dialogs.

> Wallpapers and updates, bug reports, and feature suggestions: WeChat official account **韭菜超先生 (JiuCai Chao)** — if you lost your APK, you can get it back there too.

> You can also join the QQ group **「C桌面会员群」** (group number **970805386**) — installation help, feature wishes, and new builds are posted to the group first.
> The official-account QR code and a one-tap group-join link are on the [official site](https://gcy5.cn.mt).

---

## Install

### Download the APK (faster route recommended for mainland China)

**Take a look at the [official site gcy5.cn.mt](https://gcy5.cn.mt) before deciding whether to install** — the full download entry is at the bottom of the page.

Latest version downloads:

- [Official site download page](https://gcy5.cn.mt) (direct from mainland China, recommended)
- [GitHub Releases](https://github.com/gcy529/CDesk/releases/latest) (overseas)

Each release ships with a SHA-256 checksum. If you can't install or download, report it to the official account 「韭菜超先生」.

### Local build

```bash
# JDK 17 + Android SDK required
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

### After installing

Press Home after installation; the system shows a "choose launcher" dialog — pick C桌面 and set it as default.
Some head-unit firmware locks the Home key: tap the "C桌面" entry in the app list yourself to bring up the same dialog.

---

## Why it runs on old devices

minSdk 16 (Android 4.1) up to targetSdk 34 (Android 14+), one APK. Every version gap is branch-handled:

| Gotcha | How it's handled |
|---|---|
| Overlay window type | `SDK >= 26 ? TYPE_APPLICATION_OVERLAY : TYPE_PHONE` |
| Foreground service | `SDK >= 26 ? startForegroundService : startService` |
| Notification channels | `NotificationChannel` created only on `SDK >= 26` |
| `PendingIntent` mutability | `FLAG_IMMUTABLE` added on `SDK >= 23` (mandatory on Android 12) |
| Player request headers | `SDK >= 21` uses `setVideoURI(uri, headers)`, older versions fall back to the headerless overload |
| `JSONArray.remove` | Not used; replaced with copy-with-length-cap (`remove(int)` is API 19) |
| Themes | `values/` uses `Theme.NoTitleBar.Fullscreen`, `values-v21/` uses Material |
| App visibility | `<queries>` declared in the manifest, so apps list correctly on Android 11+ |
| No touchscreen | `<uses-feature touchscreen required="false">`, so head units/TVs can install it |

Every item above is guarded by a test: `.github/workflows/test.yml` runs Robolectric all-component launch smoke plus two lint checks, `NewApi` and `UnspecifiedImmutableFlag`.

4K wallpaper decoding carries an `inSampleSize` safety valve: 4K TVs take the full image, 1080p old panels auto downsample, preventing OOM.

---

## Interface

In solid-color mode you can cycle through several color schemes; in wallpaper mode text auto-inverts against the wallpaper's brightness.
The speed-overlay color also auto-switches black/white by wallpaper brightness.

---

## LAN transfer

When there's no USB and no file manager in the car:

```
Phone and the unit on the same Wi-Fi
→ open "LAN transfer" on the unit
→ the screen shows a QR code and http://192.168.x.x:8080
→ scan the QR or type the address from the phone
→ pick a file and tap send
```

Implemented in pure `ServerSocket`, scanning ports 8080/8081/8088/8888/9090 for the first free one.

---

## Directory structure

```
app/src/main/
├── java/com/c/launcher/
│   ├── MainActivity.java             Home: clock / three pages / wallpaper / Dock
│   ├── AppAdapter.java               Installed-app list (D-pad navigable)
│   ├── BaseShellActivity.java        Media-page shared path: import → parse → list → click
│   ├── MusicShellActivity.java       Music playback (M3U / TXT / JSON playlists)
│   ├── PlayerActivity.java           Player: speed / seek / UA switch / reconnect on stall
│   ├── LibraryActivity.java          Favorites + recent plays
│   ├── PlaylistParser.java          Playlist parsing (no third-party deps)
│   ├── History.java / Favorites.java Recent plays and favorites (JSON persistence)
│   ├── ContentFilter.java            Title keyword filter (can be turned off in Settings)
│   ├── (media extension components)  All content is imported by the user; the app ships and distributes no content source
│   ├── WPManager.java                Built-in wallpapers + day/night auto + per-panel decoding
│   ├── CustomWallpapers.java         Custom image wallpapers (up to 3, private directory)
│   ├── WallpaperSettingsActivity.java Wallpaper picker (thumbnail cards)
│   ├── ThemeManager.java             Color fallback + text/background color animation
│   ├── AutoContrast.java             Wallpaper brightness sampling → auto black/white
│   ├── LangManager.java              In-app Simplified/Traditional switch
│   ├── WeatherManager.java           IP-based weather (ipwho.is + open-meteo)
│   ├── SpeedService.java             Foreground service, sampling TrafficStats every second
│   ├── SpeedOverlay.java             Speed capsule in both bottom corners (auto black/white)
│   ├── TransferActivity.java         LAN HTTP file receiver + QR code
│   ├── SetupActivity.java            Default-launcher setup guide (entry from Settings)
│   ├── GuardianActivity.java         Status check page (home/permissions/network ready?)
│   ├── SettingsActivity.java         Settings: updates / diagnostics / filter toggle / usage notes
│   ├── DisclaimerActivity.java       Usage notes (entry from Settings, no first-run pop-up)
│   ├── UpdateChecker.java            GitHub Releases update check
│   ├── CrashActivity.java            Crash fallback page (copy logs and send to the author)
│   ├── CLog.java                     Ring buffer log + diagnostic report
│   └── Screen.java                   Fullscreen + notch avoidance + system-bar hiding
├── assets/transfer.html              Phone-side upload page
└── res/                              Two-locale strings (Simplified / Traditional-TW / Traditional-HK) + layouts
```

---

## Tests

`.github/workflows/test.yml` runs on every PR and beta push:

- **Robolectric all-component smoke** — every Activity declared in the manifest is launched for real; new screens are covered automatically, plus row-click, media-page four-card routing, page order, two-locale string parity, and locale-switch effectiveness — 40+ cases
- **lint `NewApi` + `UnspecifiedImmutableFlag`** — blocks minSdk-16 API misuse before merge

---

## Roadmap

- ✓ Home skeleton + three pages (Recent / Apps / Media) + app grid
- ✓ Speed overlay + auto black/white
- ✓ Built-in 4K wallpapers + day/night auto
- ✓ LAN transfer + QR code
- ✓ Simplified/Traditional switch (in-app, follows the system by default)
- ✓ Live / movies / music playback — player capability provided, content arranged by the user
- ✓ Custom image wallpapers (up to 3, stored in the app's private directory)
- ✓ Favorites + recent plays + title filter
- ✓ Update check (GitHub Releases) + crash fallback page
- ○ Media-page entry and home redesign aligned with v2 (visuals handled elsewhere; the code side is settled at 3 columns)

---

## Support

If this project gives your old head unit a few more years of life, tips are welcome — the tip code is on the [official site](https://gcy5.cn.mt). **Tips unlock nothing; every feature stays free forever.**

**Tips unlock nothing; the tip code is just a static image and no payment SDK is wired up.**

---

## Disclaimer

**1. Nature of the work.** This app is a free tool completed independently by a personal developer, provided "as is" without any express or implied warranty, including but not limited to warranties of merchantability, fitness for a particular purpose, and non-infringement. Use of this app is at the user's own risk; to the fullest extent permitted by law, the author is not liable for any direct, indirect, incidental, special, or consequential damages arising from or related to the use or inability to use this app.

**2. Content and player.** The app ships and distributes no content; the media page is only a player entry. Whatever is played is imported by the user and is the user's responsibility — follow the laws and regulations of your location.

**3. Third-party names.** This app has no affiliation, authorization, or partnership with any content platform, rights holder, or device vendor; all trademarks and names referenced belong to their respective owners.

**4. Source and license.** The source is public in this repo under [CC BY-NC-ND 4.0](LICENSE); the APK is free and no payment SDK is wired up.

---

## How this was built

This is a personal project, technically driven by large models and cloud platforms, developed in three collaborative stages.

**1. Origins and classic themes · DeepSeek**

CDesk began with **DeepSeek**: the project skeleton, core architecture, and a series of classic themes including "Whale" were all built with DeepSeek's help. These classic themes remain the visual foundation of the product, carried forward across versions.

**2. Current interface · Qwen 4**

The current UI was rewritten with **Qwen 4**, keeping functionality connected to the classic themes and unifying the visual style in this stage.

**3. Ongoing iteration · Cloud collaboration**

The subsequent code completion and continuous development are supported by **MonkeyCode** and the **iFLYTEK Spark MaaS platform**, used for code generation, review, and multi-round iteration.

To try the same development workflow, see MonkeyCode's official site: [https://monkeycode-ai.com](https://monkeycode-ai.com)

Product judgment, trade-offs, and release are the author's own. The platforms above are development-assistant tools; this app is not their official product and carries no endorsement or co-branding from them.

### Services & assets

| Item | Notes |
|---|---|
| Origin build | [DeepSeek](https://deepseek.com) (project skeleton and classic themes, including Whale) |
| Interface UI | [Qwen 4](https://qwen.com) (current interface rewrite) |
| Cloud collaboration | MonkeyCode · iFLYTEK Spark MaaS platform (follow-up code completion and iteration) |
| Wallpapers / UI | Wallpaper UI fully AI-generated; 4K versions can be collected from 「韭菜超先生」 |
| Color reference | Tailwind CSS v4 official palette (MIT), color values converted to sRGB via OKLab |
| QR code | ZXing core (Apache 2.0), pure Java, no native libs |

---

<p align="center">
  <img src="assets/icon-512.png" width="72" alt="CDesk logo">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Origin-DeepSeek-4D6BFE?style=flat-square&logo=deepseek&logoColor=white">
  <img src="https://img.shields.io/badge/UI-Qwen4-615aff?style=flat-square">
  <img src="https://img.shields.io/badge/Cloud-MonkeyCode·iFLYTEKSparkMaaS-2EA8FF?style=flat-square">
</p>

## License

[CC BY-NC-ND 4.0](LICENSE)
