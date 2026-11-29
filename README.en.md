<p align="center"><img src="assets/icon-512.png" width="88" alt="C桌面"></p>

# CDesk Pro / C桌面·全功能版

[中文](README.md) | [English](README.en.md) | [繁體](README.zh-TW.md)

> **C = Car · Clean · Cheap**
> A clean desktop for old car units, TV boxes, and Android TV. No ads, no recommendation feeds.

**Official Website (Direct access in China): [https://gcy5.cn.mt](https://gcy5.cn.mt)** —— Feature introductions, installation steps, FAQs, group joining/feedback are all here.

> **This is the Full-featured Version (Rolling Test)**: Everything in the Lite version, plus——📱 Mobile scan-to-control (no fear even if the physical remote is lost), 🎬 Media Page (Channels / Movies & TV / Music, content imported by yourself), 🎨 Theme skinning and custom wallpapers. New features are verified in the Full-featured Version first and merged into the Lite version after stabilization.
> Just want a clean desktop, seeking stability and compactness? Please choose **[Lite Version (Stable)](https://github.com/gcy529/CDesk/tree/main)**. Both versions have unified signatures and can overwrite each other for installation.

<p align="center">
  <img src="assets/monkeycode-dev-1.webp" width="420" alt="MonkeyCode Cloud Collaboration">
  &nbsp;&nbsp;
  <img src="assets/monkeycode-dev-2.webp" width="420" alt="讯飞星辰 MaaS 平台">
</p>

---

## What is this

China has a large number of car units and TV boxes from 2015–2022. The hardware is still usable, but the system desktop is laggy, ugly, and full of ads, and the official updates have long ceased.

**C桌面 does only four things:**

| Capability | Description |
|---|---|
| 🖥 Replace Default Desktop | Three-page desktop (Recent / Apps / Media), defaults to "Recent", navigate pages with the remote's directional keys |
| 🌙 Wallpaper | Built-in 4 images (Daylight Girl / Whale Night / Morning Light / Golden Hour) + Solid colors + Up to 3 custom photos, supports automatic day/night switching (uses Morning Light during 6:00–18:00, Golden Hour for the rest) |
| 📶 Real-time Network Speed | Floating display at the bottom left and right corners, pure `TrafficStats` differential sampling, zero wake-up cost |
| 📁 LAN File Transfer | Built-in HTTP service, transfer APKs to the car unit via mobile scan or address input |

Additionally: Media Page (Live streaming / Movies & TV / Music, **built-in 14 audio source test radio stations**——for player function testing only, not content provision, click to listen; you can also import playlists yourself, favorites and recent plays are recorded), In-app language switching (Simplified / Traditional, follows system by default), IP automatic weather location. Zero interruption on first launch——usage instructions and default desktop setting guides are all tucked away in "Settings", no pop-ups on the desktop page.

> For wallpapers and update releases, bug feedback, and feature suggestions, please go to the Official Account "**韭菜超先生**"——you can also retrieve a lost APK from here.

> You can also join the QQ group "**C桌面会员群**" (Group number **970805386**)——installation help, feature wishes, and new versions are released in the group first.
> The Official Account QR code and one-click group joining entry can be found on the [Official Website](https://gcy5.cn.mt).

---

## Installation

### Download APK (Recommended acceleration line in China)

**You can go to the official website [gcy5.cn.mt](https://gcy5.cn.mt) to take a look before deciding whether to install** —— There are complete download entries at the bottom of the page.

Latest version download:

- [Official Website Download Page](https://gcy5.cn.mt) (Direct access in China, recommended)
- [GitHub Releases](https://github.com/gcy529/CDesk/releases/latest) (Overseas)

Each version includes a SHA-256 checksum. If you cannot install or download, report it to the Official Account "韭菜超先生".

### Local Build

```bash
# 需要 JDK 17 + Android SDK
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

### After Installation

After installation, press the Home key. The system will pop up "Choose Home", select C桌面 and set it as the default.
Some car unit firmwares have locked the Home key: You can also tap the "C桌面" entry in the app list yourself to bring up the selection box.

---

## Why it can run on old devices

minSdk 16 (Android 4.1) to targetSdk 34 (Android 14+), the same APK. Every version difference has a branch:

| Pitfall | Handling Method |
|---|---|
| Overlay Window Type | `SDK >= 26 ? TYPE_APPLICATION_OVERLAY : TYPE_PHONE` |
| Foreground Service | `SDK >= 26 ? startForegroundService : startService` |
| Notification Channel | Create `NotificationChannel` only for `SDK >= 26` |
| `PendingIntent` Mutability | Add `FLAG_IMMUTABLE` for `SDK >= 23` (Mandatory for Android 12) |
| Player with Headers | Use `setVideoURI(uri, headers)` for `SDK >= 21`, fallback to headerless overload for lower versions |
| `JSONArray.remove` | Do not use it, change to copying while limiting length (`remove(int)` is API 19) |
| Theme | Use `Theme.NoTitleBar.Fullscreen` in `values/`, use Material only in `values-v21/` |
| App Visibility | Declare `<queries>` in manifest, can list apps on Android 11+ |
| No Touchscreen | `<uses-feature touchscreen required="false">`, so it installs on car units/TVs |

Each of the above items is guarded by corresponding tests: In `.github/workflows/test.yml`, Robolectric performs full-component startup smoke tests + lint checks for `NewApi` / `UnspecifiedImmutableFlag`.

4K wallpaper decoding has an `inSampleSize` safety valve: 4K TVs load the full image, 1080p old screens automatically downsample, preventing OOM.

---

## Interface

In solid color mode, you can cycle through several color schemes; in wallpaper mode, text automatically inverts based on the wallpaper's brightness and darkness.
The network speed floating window color also automatically switches between black/white based on wallpaper brightness.


---

## LAN Transfer

When there is no USB and no file manager in the car:

```
手机和车机连同一个 Wi-Fi
→ 车机上打开「局域网传输」
→ 屏幕显示二维码和 http://192.168.x.x:8080
→ 手机扫码或输地址
→ 选文件，点发送
```

Pure `ServerSocket` implementation, the port searches for an empty slot sequentially from 8080/8081/8088/8888/9090.

---

## Directory Structure

```
app/src/main/
├── java/com/c/launcher/
│   ├── MainActivity.java             桌面主界面：时钟 / 三页 / 壁纸 / Dock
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
│   ├── LangManager.java              应用内简/繁切换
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
└── res/                              简繁两语文案（简/繁台/繁港）+ 布局
```

---

## Tests

`.github/workflows/test.yml`: PR and beta push automatically run two things——

- **Robolectric Full-component Smoke Test**: Reads all Activities from the manifest and launches them one by one, newly added pages are automatically included in coverage; also includes 40+ test cases such as list row clicks, media page four-card routing, page order, completeness of Simplified/Traditional text, and language switching effectiveness.
- **lint `NewApi` + `UnspecifiedImmutableFlag`**: Blocks API misuse below minSdk 16 before merging.

---

## Roadmap

- ✓ Desktop skeleton + Three pages (Recent / Apps / Media) + App grid
- ✓ Network speed floating window + Automatic black/white
- ✓ Built-in 4K wallpapers + Automatic day/night
- ✓ LAN transfer + QR code
- ✓ Simplified/Traditional switching (In-app, follows system by default)
- ✓ Channels / Movies & TV / Music playback —— Provides player capabilities, content arranged by the user
- ✓ Custom image wallpapers (Up to 3, stored in the app's private directory)
- ✓ Favorites + Recent plays + Title filtering
- ✓ Update check (GitHub Releases) + Crash fallback page
- ○ Align Media page entry and home page redesign with v2 (Visuals handled by another party, code side has converged to 3 columns)

---

## Support / Support

If this project helps your old car unit live a few more years, donations are welcome. The donation code can be found on the [Official Website](https://gcy5.cn.mt). **Donations do not unlock any features; all features are forever free.**

**Donations do not unlock any features; the donation code is just a static image, not connected to any payment SDK.**

---

## Disclaimer / Disclaimer

**I. Nature of the Work.** This application is a free tool independently completed by a personal developer, provided "as is", without any express or implied warranty, including but not limited to warranties of merchantability, fitness for a particular purpose, and non-infringement. The risk of using this application is borne by the user; to the maximum extent permitted by law, the author shall not be liable for any direct, indirect, incidental, special, or consequential damages arising from or unable to use this application.

**II. Content and Player.** This application does not built-in or distribute any content; the Media Page is only a player entry, the content played is imported by the user and the user is responsible for it. Please comply with the laws and regulations of your location.

**III. Third-party Names.** This application has no affiliation, authorization, or cooperation relationship with any content platform, copyright owner, or device manufacturer; the trademarks and names involved belong to their respective owners.

**IV. Source Code and License.** The source code is public in this repository, authorized under [CC BY-NC-ND 4.0](LICENSE); the APK is free of charge and does not connect to any payment SDK.

---

## Technical Drive / How this was built

This project is a personal work, **technology-driven** by large models and cloud platforms, with development completed in three stages of collaboration.

**I. Startup and Classic Themes · DeepSeek**

The construction of C桌面 began with **DeepSeek**: The project skeleton, core architecture, and a series of classic themes including "Whale" were completed with the assistance of DeepSeek. These classic themes are completely preserved as the base color of the product's visuals and continue to be used as the version evolves.

**II. Current Interface · 千问4**

The current UI interface was rewritten by **千问4**, maintaining continuity with the functions and classic themes, and the visual style was unified during this stage.

**III. Subsequent Iterations · Cloud Collaboration**

Subsequent code completion and continuous development are supported by the cloud-based **MonkeyCode** and **讯飞星辰 MaaS 平台**, used for code generation, review, and multi-round iterations.

To experience the same development workflow, you can visit the MonkeyCode official website to learn more: [https://monkeycode-ai.com](https://monkeycode-ai.com)

Product judgment, trade-offs, and releases are the responsibility of the author. The above platforms are development assistance tools; this application is not their official product, nor has it obtained their endorsement or joint attribution.

### Services & assets used / Services & assets

| Item | Description |
|---|---|
| Startup Construction | [DeepSeek](https://deepseek.com) (Project skeleton and classic themes, including Whale) |
| Interface UI | [千问4](https://qwen.com) (Current interface rewrite) |
| Cloud Collaboration | MonkeyCode · 讯飞星辰 MaaS 平台 (Subsequent code completion and iteration) |
| Wallpapers / UI | Wallpaper UI entirely generated by AI, 4K versions can be claimed at "韭菜超先生" |
| Color Reference | Tailwind CSS v4 official color palette (MIT), color values converted to sRGB via OKLab |
| QR Code | ZXing core (Apache 2.0), pure Java, no native libraries |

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