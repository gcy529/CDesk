<p align="center"><img src="assets/icon-512.png" width="88" alt="C桌面"></p>

# CDesk Lite / C桌面·轻享版

[中文](README.md) | [English](README.en.md) | [繁體](README.zh-TW.md)

> **C = Car · Clean · Cheap**
> A clean desktop for old car head units, TV boxes, and Android TV. No ads, no recommendation feeds.

**Official site (direct domestic access): [https://gcy5.cn.mt](https://gcy5.cn.mt)** —— Feature introduction, installation steps, FAQ, group joining/feedback are all here.

> **This is the Lite version (stable version)**: a clean desktop that does just four things — two-page desktop, 4K wallpaper, real-time network speed, and LAN file transfer. No media, no remote control, minimal size, fastest startup, most stable operation.
> Want phone-scan remote control, media page, and theme skins? Please choose **[Full-featured version (rolling test)](https://github.com/gcy529/CDesk/tree/beta)**. Both versions share the same signature and can overwrite each other for installation.

<p align="center">
  <img src="assets/monkeycode-dev-1.webp" width="420" alt="MonkeyCode 云端协作">
  &nbsp;&nbsp;
  <img src="assets/monkeycode-dev-2.webp" width="420" alt="讯飞星辰 MaaS 平台">
</p>

---

## What is this

There is a large number of car head units and TV boxes in China from 2015–2022 whose hardware is still usable, but their system desktops are laggy, ugly, ad-heavy, and the official updates have long been discontinued.

**C桌面 only does four things:**

| Capability | Description |
|---|---|
| 🖥 Replace default desktop | Two-page desktop (Apps / Recent), defaulting to "Apps"; switch via left/right swipe or remote controller direction keys |
| 🌙 Wallpaper | 4 built-in ones (Daylight Girl / Whale Night / Morning Light / Golden Hour) + solid colors + up to 3 custom photos; day/night auto switch can be enabled (use Morning Light from 6:00–18:00, Golden Hour for the rest) |
| 📶 Real-time network speed | Floating display at the bottom-left and bottom-right corners; pure `TrafficStats` differential sampling with zero wake-up cost |
| 📁 LAN file transfer | Built-in HTTP server; scan QR code or enter the address on your phone to transfer APKs to the car head unit |

Additionally: in-app language switching (Simplified / Traditional, current language highlighted), IP-based automatic weather location. First launch is zero-interruption — usage instructions and default-desktop setup guidance are all tucked into "Settings"; no pop-ups appear on the desktop page.

> For wallpapers and update releases, bug reports, and feature suggestions, please visit the official account "**韭菜超先生**" — you can also recover a lost APK from here.

> You can also join the QQ group "**C桌面会员群**" (group number **970805386**) — installation help, feature wishes, and new versions are posted in the group first.
> The official account QR code and one-click group joining entry can be found on the [official site](https://gcy5.cn.mt).

---

## Installation

### Download APK (recommended accelerated route for domestic users)

**You can first visit the official site [gcy5.cn.mt](https://gcy5.cn.mt) to take a look before deciding whether to install** —— the complete download entry is at the bottom of the page.

Latest version download:

- [Official site download page](https://gcy5.cn.mt) (direct domestic access, recommended)
- [GitHub Releases](https://github.com/gcy529/CDesk/releases/latest) (overseas)

Each version is accompanied by a SHA-256 checksum. If installation fails or download is stuck, report it to the official account "韭菜超先生".

### Local build

```bash
# 需要 JDK 17 + Android SDK
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

### After installation

After installation, press the Home key; the system will pop up "Choose desktop". Select C桌面 and set it as the default.
Some car head unit firmware locks the Home key: from the app list, tap the "C桌面" entry itself, and the selection dialog can also be brought up.

---

## Why it can run on old devices

minSdk 16 (Android 4.1) to targetSdk 34 (Android 14+), the same APK. Every version difference has branches:

| Pitfall | Handling |
|---|---|
| Overlay window type | `SDK >= 26 ? TYPE_APPLICATION_OVERLAY : TYPE_PHONE` |
| Foreground service | `SDK >= 26 ? startForegroundService : startService` |
| Notification channels | Create `NotificationChannel` only when `SDK >= 26` |
| `PendingIntent` mutability | Add `FLAG_IMMUTABLE` when `SDK >= 23` (mandatory for Android 12) |
| Player with request headers | Use `setVideoURI(uri, headers)` when `SDK >= 21`; fall back to the header-less overload on lower versions |
| `JSONArray.remove` | Do not use it; instead copy while limiting length (`remove(int)` is API 19) |
| Theme | Use `Theme.NoTitleBar.Fullscreen` in `values/`, and Material only in `values-v21/` |
| App visibility | Declare `<queries>` in the manifest so apps can still be listed on Android 11+ |
| No touchscreen | `<uses-feature touchscreen required="false">`, so it can be installed on car head units/TVs |

Each of the above is guarded by corresponding tests: `.github/workflows/test.yml` runs Robolectric full-component startup smoke tests plus two lint checks: `NewApi` and `UnspecifiedImmutableFlag`.

4K wallpaper decoding has an `inSampleSize` safety valve: 4K TVs get the full image, while 1080p old screens are automatically downsampled to prevent OOM.

---

## Interface

In solid-color mode, you can cycle through several color schemes; in wallpaper mode, text automatically inverts based on the wallpaper's brightness.
The network speed floating window's color also automatically switches between black and white based on wallpaper brightness.


---

## LAN transfer

When there is no USB and no file manager in the car:

```
手机和车机连同一个 Wi-Fi
→ 车机上打开「局域网传输」
→ 屏幕显示二维码和 http://192.168.x.x:8080
→ 手机扫码或输地址
→ 选文件，点发送
```

Pure `ServerSocket` implementation; the port scans 8080/8081/8088/8888/9090 in order to find an available slot.

---

## Directory structure

```
app/src/main/
├── java/com/c/launcher/
│   ├── MainActivity.java             桌面主界面：时钟 / 两页（应用 / 最近）/ 壁纸
│   ├── AppAdapter.java               已安装应用列表（D-pad 可导航）
│   ├── BaseShellActivity.java        影音页公共链路：导入 → 解析 → 列表 → 点击
│   ├── MusicShellActivity.java       音乐播放（M3U / TXT / JSON 歌单）
│   ├── PlayerActivity.java           播放器：倍速 / 进度 / 换 UA / 断流重连
│   ├── LibraryActivity.java          收藏 + 最近播放
│   ├── PlaylistParser.java           播放列表解析（不依赖第三方库）
│   ├── History.java / Favorites.java 最近播放与收藏（JSON 持久化）
│   ├── ContentFilter.java            标题关键词过滤（设置里可关）
│   ├── （影音扩展组件）               内容均由使用者自行导入，应用不内置、不分发任何内容源
│   ├── WPManager.java                内置壁纸 + 日夜自动 + 按屏解码
│   ├── CustomWallpapers.java         自定义图片壁纸（最多 3 张，私有目录）
│   ├── WallpaperSettingsActivity.java 壁纸选择（缩略图卡片）
│   ├── ThemeManager.java             配色兜底 + 文字/背景颜色动画
│   ├── AutoContrast.java             壁纸亮度采样 → 自动黑白
│   ├── LangManager.java              应用内简/繁/EN 切换
│   ├── WeatherManager.java           IP 定位天气（ipwho.is + open-meteo）
│   ├── SpeedService.java             前台服务，每秒采样 TrafficStats
│   ├── SpeedOverlay.java             左右下角网速悬浮胶囊（自动黑白）
│   ├── TransferActivity.java         局域网 HTTP 文件接收 + 二维码
│   ├── SetupActivity.java            设默认桌面引导（设置页入口）
│   ├── GuardianActivity.java         状态体检页（桌面/权限/网络是否就位）
│   ├── SettingsActivity.java         设置：更新 / 诊断 / 过滤开关 / 使用须知
│   ├── DisclaimerActivity.java       使用须知（设置页入口，首启不弹）
│   ├── UpdateChecker.java            GitHub Releases 更新检查
│   ├── CrashActivity.java            崩溃兜底页（复制日志发给作者）
│   ├── CLog.java                     环形日志 + 诊断报告
│   └── Screen.java                   全屏 + 刘海规避 + 系统栏隐藏
├── assets/transfer.html              手机端上传页面
└── res/                              简繁双语文案（简/繁台）+ 布局
```

---

## Tests

`.github/workflows/test.yml`: on PRs and beta pushes, two things run automatically —

- **Robolectric full-component smoke test**: reads all Activities from the manifest and launches each one for real; new pages are automatically included in coverage; there are also 40+ cases including list row clicks, media page four-card routing, page order, and Simplified/Traditional text consistency
- **lint `NewApi` + `UnspecifiedImmutableFlag`**: blocks API misuse below minSdk 16 before merging

---

## Roadmap

- ✓ Desktop skeleton + two pages (Apps / Recent) + app grid
- ✓ Network speed floating window + automatic black/white
- ✓ Built-in 4K wallpapers + day/night auto
- ✓ LAN transfer + QR code
- ✓ Simplified/Traditional/English switching (in-app, follows system by default)
- ✓ Custom image wallpapers (up to 3, stored in app private directory)
- ✓ Favorites + recently played + title filtering
- ✓ Update check (GitHub Releases) + crash fallback page

---

## Support / Support

If this project has helped your old car head unit live a few more years, you are welcome to donate; the donation QR code can be found on the [official site](https://gcy5.cn.mt). **Donations do not unlock any features; all features are forever free.**

**Donations do not unlock any features; the donation QR code is just a static image and does not connect to any payment SDK.**

---

## Disclaimer / Disclaimer

**I. Nature of the work.** This app is a free tool independently completed by a personal developer, provided "as is", without any express or implied warranties, including but not limited to warranties of merchantability, fitness for a particular purpose, and non-infringement. The risk of using this app is borne by the user; to the maximum extent permitted by law, the author shall not be liable for any direct, indirect, incidental, special, or consequential damages arising from or in connection with the use or inability to use this app.

**II. Content and player.** This app does not build in or distribute any content; the media page is merely a player entry; the content played is imported by the user and is the user's own responsibility. Please comply with the laws and regulations of your location.

**III. Third-party names.** This app has no affiliation, authorization, or partnership with any content platform, rights holder, or device manufacturer; the trademarks and names involved belong to their respective owners.

**IV. Source code and license.** The source code is public in this repository and licensed under [CC BY-NC-ND 4.0](LICENSE); the APK is free of charge and does not connect to any payment SDK.

---

## Technically driven / How this was built

This project is a personal work, **technologically driven** by large models and cloud platforms, with development completed in three phases of collaboration.

**I. Kickoff and classic themes · DeepSeek**

The construction of C桌面 began with **DeepSeek**: the project skeleton, core architecture, and a series of classic themes including "Whale"
were all completed with DeepSeek's assistance. These classic themes are fully preserved as the visual foundation of the product and continue to be carried forward with version evolution.

**II. Current interface · 千问4**

The current UI interface was rewritten by **千问4**, with features remaining connected to the classic themes, and the visual style unified during this phase.

**III. Subsequent iterations · Cloud collaboration**

Subsequent code completion and continuous development are collaboratively supported by the cloud-based **MonkeyCode** and **讯飞星辰 MaaS 平台**,
which are used for code generation, review, and multiple rounds of iteration.

To experience the same development workflow, you can visit the MonkeyCode official site to learn more: [https://monkeycode-ai.com](https://monkeycode-ai.com)

Product judgment, trade-offs, and releases are the responsibility of the author. The above platforms are development assistance tools; this app is not their official product,
and has not received their endorsement or joint attribution.

### Services & assets used / Services & assets

| Item | Description |
|---|---|
| Kickoff build | [DeepSeek](https://deepseek.com) (project skeleton and classic themes, including Whale) |
| Interface UI | [千问4](https://qwen.com) (rewrite of the current interface) |
| Cloud collaboration | MonkeyCode · 讯飞星辰 MaaS 平台 (subsequent code completion and iteration) |
| Wallpaper / UI | Wallpaper UI is entirely AI-generated; 4K versions can be obtained at "韭菜超先生" |
| Color reference | Tailwind CSS v4 official color palette (MIT); color values converted from OKLab to sRGB |
| QR code | ZXing core (Apache 2.0), pure Java, no native libraries |

---

<p align="center">
  <img src="assets/icon-512.png" width="72" alt="C桌面 logo">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/起步构建-DeepSeek-4D6BFE?style=flat-square&logo=deepseek&logoColor=white">
  <img src="https://img.shields.io/badge/界面UI-千问4-615aff?style=flat-square">
  <img src="https://img.shields.io/badge/云端协作-MonkeyCode·讯飞星辰MaaS-2EA8FF?style=flat-square">
</p>

## License

[CC BY-NC-ND 4.0](LICENSE)