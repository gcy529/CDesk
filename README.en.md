<p align="center"><img src="assets/icon-512.png" width="88" alt="C桌面"></p>

# C桌面·Full-Featured Edition / CDesk Pro

[Chinese](README.md) | [English](README.en.md)

> **C = Car · Clean · Cheap**
> A clean desktop for old car head units, TV boxes, and Android TV. No ads, no recommendation feeds.

**Official website (direct access in China): [https://gcy5.cn.mt](https://gcy5.cn.mt)** —— Feature introduction, installation steps, FAQ, and group joining/feedback are all here.

> **This is the Full-Featured Edition (rolling test)**: everything from the Lite Edition, plus——📱 Phone scan-to-control (no fear of losing the physical remote), 🎬 Media page (channels / movies & TV / music, with content imported by yourself), 🎨 Theme switching and custom wallpapers. New features are first validated in the Full-Featured Edition, then merged into the Lite Edition after stabilization.
> Just need a clean desktop, prefer stability and small size? Please choose **[Lite Edition (Stable Version)](https://github.com/gcy529/CDesk/tree/main)**. Both versions share the same signature and can overwrite-install each other.

<p align="center">
  <img src="assets/monkeycode-dev-1.webp" width="420" alt="MonkeyCode 云端协作">
  &nbsp;&nbsp;
  <img src="assets/monkeycode-dev-2.webp" width="420" alt="讯飞星辰 MaaS 平台">
</p>

---

## What is this

There are a large number of car head units and TV boxes from 2015–2022 in China; their hardware is still usable, but the system desktop is laggy, ugly, and full of ads, and official updates have long ceased.

**C桌面 does only four things:**

| Capability | Description |
|---|---|
| 🖥 Replace default desktop | Three-page desktop (Recent / Apps / Media), defaulting to "Recent", with the remote's direction keys for paging |
| 🌙 Wallpaper | 4 built-in ones (Sunlight Girl / Whale Night / Morning Light / Golden Hour) + solid colors + up to 3 custom photos, with optional day-night auto-switching (6:00–18:00 uses Morning Light, the rest uses Golden Hour) |
| 📶 Real-time network speed | Floating display at the bottom left and right corners, pure `TrafficStats` differential sampling, zero wake-up cost |
| 📁 LAN file transfer | Built-in HTTP service, transfer APKs to the car head unit by scanning a QR code or entering the address from a phone |

Also: Media page (live / movies & TV / music, **14 built-in audio-source test radio stations**——for player function testing only, not content provision; click to listen. You can also import your own playlists, with favorites and recently played all recorded), in-app language switching (Simplified / Traditional, following the system by default), IP-based automatic weather location. First launch is interruption-free——usage instructions and the default desktop setup guide are both collected under "Settings", with no pop-ups on the desktop page.

> For wallpapers and update releases, bug feedback, and feature suggestions, please go to the official account "**韭菜超先生**"——you can also recover a lost APK from here.

> You can also join the QQ group "**C桌面会员群**" (group number **970805386**)——for installation help, feature wishes, and early access to new versions in the group.
> The official account QR code and one-click group joining entry are available on the [official website](https://gcy5.cn.mt).

---

## Installation

### Download APK (recommended acceleration line in China)

**You can first visit the official website [gcy5.cn.mt](https://gcy5.cn.mt) to take a look before deciding whether to install** —— there are complete download entries at the bottom of the page.

Latest version downloads:

- [Official website download page](https://gcy5.cn.mt) (direct access in China, recommended)
- [GitHub Releases](https://github.com/gcy529/CDesk/releases/latest) (overseas)

Each version comes with a SHA-256 checksum. If you cannot install or download, report the issue to the official account "韭菜超先生".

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

minSdk 16 (Android 4.1) to targetSdk 34 (Android 14+), the same APK. Every version difference has a branch:

| Pitfall | Handling |
|---|---|
| Overlay window type | `SDK >= 26 ? TYPE_APPLICATION_OVERLAY : TYPE_PHONE` |
| Foreground service | `SDK >= 26 ? startForegroundService : startService` |
| Notification channel | Create `NotificationChannel` only when `SDK >= 26` |
| `PendingIntent` mutability | Add `FLAG_IMMUTABLE` when `SDK >= 23` (mandatory on Android 12) |
| Player with request headers | Use `setVideoURI(uri, headers)` when `SDK >= 21`; fall back to the headerless overload on lower versions |
| `JSONArray.remove` | Do not use it; instead, copy while limiting length (`remove(int)` is API 19) |
| Theme | Use `Theme.NoTitleBar.Fullscreen` in `values/`, and Material only in `values-v21/` |
| App visibility | Declare `<queries>` in the manifest, so apps can be listed on Android 11+ |
| No touchscreen | `<uses-feature touchscreen required="false">`, so it can be installed on car head units/TVs |

Each of the above items is covered by corresponding tests: in `.github/workflows/test.yml`, there is a Robolectric full-component startup smoke test + two lint checks, `NewApi` / `UnspecifiedImmutableFlag`.

4K wallpaper decoding has an `inSampleSize` safety valve: 4K TVs take the full image, 1080p old screens automatically downsample, preventing OOM.

---

## Interface

In solid color mode, you can cycle through several color schemes; in wallpaper mode, text automatically inverts based on the wallpaper's brightness/darkness.
The network speed floating window's color also automatically switches between black/white based on wallpaper brightness.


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

Implemented purely with `ServerSocket`, the port searches for an empty slot in the order 8080/8081/8088/8888/9090.

---

## Directory structure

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

## Testing

`.github/workflows/test.yml`: On PR and beta push, two things are automatically run——

- **Robolectric full-component smoke test**: Reads all Activities from the manifest and launches each one for real; newly added pages are automatically included in coverage; there are also 40+ cases including list row clicks, the four-card routing of the media page, page order, completeness of Simplified/Traditional Chinese text, and effectiveness of language switching
- **lint `NewApi` + `UnspecifiedImmutableFlag`**: Blocks API misuse below minSdk 16 before merging

---

## Roadmap

- ✓ Desktop skeleton + three pages (Recent / Apps / Media) + app grid
- ✓ Network speed floating window + automatic black/white
- ✓ Built-in 4K wallpapers + day-night auto-switching
- ✓ LAN transfer + QR code
- ✓ Simplified/Traditional switching (in-app, following the system by default)
- ✓ Channel / movie & TV / music playback —— provides player capabilities, content arranged by the user
- ✓ Custom image wallpapers (up to 3, stored in the app's private directory)
- ✓ Favorites + recently played + title filtering
- ✓ Update check (GitHub Releases) + crash fallback page
- ○ Align the media page entry and homepage redesign with v2 (the visual side is handled by another team; the code side has already converged to a 3-column layout)

---

## Support / Support

If this project has helped your old car head unit live a few more years, feel free to tip. The reward code can be found on the [official website](https://gcy5.cn.mt). **Tipping does not unlock any features; all features are forever free.**

**Tipping does not unlock any features; the reward code is just a static image and does not connect to any payment SDK.**

---

## Disclaimer / Disclaimer

**1. Nature of the work.** This application is a free tool independently completed by a personal developer, provided on an "as is" basis, without any express or implied warranties, including but not limited to warranties of merchantability, fitness for a particular purpose, and non-infringement. The risk of using this application is borne by the user; to the maximum extent permitted by law, the author shall not be liable for any direct, indirect, incidental, special, or consequential damages arising from or unable to use this application.

**2. Content and player.** This application does not build in or distribute any content; the media page is only a player entry, and the played content is imported by the user and borne by the user; please comply with the laws and regulations of your location.

**3. Third-party names.** This application has no affiliation, authorization, or cooperation with any content platform, rights holder, or device manufacturer; the trademarks and names involved belong to their respective rights holders.

**4. Source code and license.** The source code is public in this repository, licensed under [CC BY-NC-ND 4.0](LICENSE); the APK is free of charge and does not connect to any payment SDK.

---

## How this was built

This project is a personal work, **technology-driven** by large models and cloud platforms, with development completed in three stages of collaboration.

**1. Startup and classic themes · DeepSeek**

The construction of C桌面 began with **DeepSeek**: the project skeleton, core architecture, and a series of classic themes including "Whale" were all completed with the assistance of DeepSeek. These classic themes, as the base of the product's visual identity, have been fully preserved and continue to be used as the version evolves.

**2. Current interface · 千问4**

The current UI interface was rewritten by **千问4**, with functions remaining connected to the classic themes; the visual style was unified during this stage.

**3. Subsequent iteration · Cloud collaboration**

The subsequent code completion and continuous development are collaboratively supported by the cloud-based **MonkeyCode** and **讯飞星辰 MaaS 平台**, used for code generation, review, and multiple rounds of iteration.

To experience the same development workflow, you can visit the MonkeyCode official website to learn more: [https://monkeycode-ai.com](https://monkeycode-ai.com)

Product judgment, trade-offs, and releases are the responsibility of the author. The above platforms are development assistance tools; this application is not their official product, nor has it received their endorsement or joint attribution.

### Services & assets

| Item | Description |
|---|---|
| Startup build | [DeepSeek](https://deepseek.com) (project skeleton and classic themes, including Whale) |
| Interface UI | [千问4](https://qwen.com) (current interface rewrite) |
| Cloud collaboration | MonkeyCode · 讯飞星辰 MaaS 平台 (subsequent code completion and iteration) |
| Wallpapers / UI | Wallpaper UI all generated by AI; 4K versions can be obtained from "韭菜超先生" |
| Color reference | Tailwind CSS v4 official color palette (MIT), color values converted to sRGB via OKLab |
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