<p align="center"><img src="assets/icon-512.png" width="88" alt="C桌面"></p>

# C桌面·全功能版 / CDesk Pro

[中文](README.md) | [English](README.en.md) | [繁體](README.zh-TW.md)

> **C = Car · Clean · Cheap**
> 給老車機、電視盒子、Android TV 用的一塊乾淨桌面。沒有廣告，沒有推薦流。

**官網（國內直連）：[https://gcy5.cn.mt](https://gcy5.cn.mt)** —— 功能介紹、安裝步驟、常見問題、加群/回報都在這。

> **這是全功能版（滾動測試）**：輕享版的一切，再加——📱 手機掃碼遙控（物理遙控器丟了也不怕）、🎬 影音頁（頻道 / 影視 / 音樂，內容自行導入）、🎨 主題換膚與自訂桌布。新功能先到全功能版驗證，穩定後併入輕享版。
> 只要乾淨桌面、求穩求小？請選 **[輕享版（穩定版）](https://github.com/gcy529/CDesk/tree/main)**。兩版簽章統一，可互相覆蓋安裝。

<p align="center">
  <img src="assets/monkeycode-dev-1.webp" width="420" alt="MonkeyCode 雲端協作">
  &nbsp;&nbsp;
  <img src="assets/monkeycode-dev-2.webp" width="420" alt="訊飛星辰 MaaS 平台">
</p>

---

## 這是什麼

中國有大量 2015–2022 年的車機、電視盒子，硬體還能用，但系統桌面卡、醜、廣告多，官方早就不更新了。

**C桌面 只做四件事：**

| 能力 | 說明 |
|---|---|
| 🖥 替換預設桌面 | 三頁桌面（最近 / 應用 / 影音），預設落在「最近」，遙控器方向鍵翻頁 |
| 🌙 桌布 | 內建 4 張（日光少女 / 鯨夜 / 晨光 / 金色時刻）+ 純色 + 最多 3 張自訂照片，可開日夜自動（6:00–18:00 用晨光，其餘用金色時刻） |
| 📶 即時網速 | 左右下角懸浮顯示，純 `TrafficStats` 差值採樣，零喚醒代價 |
| 📁 區域網路傳檔案 | 內建 HTTP 服務，手機掃碼/輸地址就能往車機傳 APK |

另有：影音頁（直播 / 影視 / 音樂，**內建 14 條音源測試電台**——僅供播放器功能測試用，非內容提供，點一下就聽；也可自行導入歌單，收藏與最近播放都會記錄）、應用內語言切換（簡 / 繁，跟隨系統為預設）、IP 自動定位天氣。首次啟動零打斷——使用須知與設預設桌面引導都收在「設定」裡，桌面頁不彈窗。

> 桌布與更新發布、bug 回報、功能建議，請到公眾號「**韭菜超先生**」——遺失了 APK 也從這裡找回。

> 也可以進 QQ 群「**C桌面會員群**」（群號 **970805386**）——安裝求助、功能許願、新版本先發群裡。
> 公眾號二維碼與一鍵加群入口見[官網](https://gcy5.cn.mt)。

---

## 安裝

### 下載 APK（國內推薦加速線路）

**可以先去官網 [gcy5.cn.mt](https://gcy5.cn.mt) 看一眼再決定裝不裝** —— 頁面底部有完整下載入口。

最新版本下載：

- [官網下載頁](https://gcy5.cn.mt)（國內直連，推薦）
- [GitHub Releases](https://github.com/gcy529/CDesk/releases/latest)（海外）

每個版本附 SHA-256 校驗值。裝不上、下不動，到公眾號「韭菜超先生」回報。

### 本地建置

```bash
# 需要 JDK 17 + Android SDK
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

### 裝上之後

安裝後按 Home 鍵，系統彈出「選擇桌面」，選 C桌面 並設為預設。
部分車機韌體鎖死了 Home 鍵：從應用列表裡點「C桌面」自己那一項，也能喚出選擇框。

---

## 為什麼它能跑在老設備上

minSdk 16（Android 4.1）到 targetSdk 34（Android 14+），同一個 APK。每一處版本差異都有分支：

| 坑 | 處理方式 |
|---|---|
| 懸浮視窗類型 | `SDK >= 26 ? TYPE_APPLICATION_OVERLAY : TYPE_PHONE` |
| 前台服務 | `SDK >= 26 ? startForegroundService : startService` |
| 通知管道 | `SDK >= 26` 才建立 `NotificationChannel` |
| `PendingIntent` 可變性 | `SDK >= 23` 加 `FLAG_IMMUTABLE`（Android 12 強制） |
| 播放器帶請求頭 | `SDK >= 21` 用 `setVideoURI(uri, headers)`，更低版本退回無頭重載 |
| `JSONArray.remove` | 不用它，改為邊拷貝邊限長（`remove(int)` 是 API 19） |
| 主題 | `values/` 用 `Theme.NoTitleBar.Fullscreen`，`values-v21/` 才用 Material |
| 應用可見性 | manifest 宣告 `<queries>`，Android 11+ 也能列出應用 |
| 無觸控螢幕 | `<uses-feature touchscreen required="false">`，車機/TV 才裝得上 |

以上每一條都有對應測試守著：`.github/workflows/test.yml` 裡 Robolectric 全元件啟動冒煙 + lint `NewApi` / `UnspecifiedImmutableFlag` 兩個檢查。

4K 桌布解碼帶 `inSampleSize` 安全閥：4K 電視吃全圖，1080p 老螢幕自動降解析度，防 OOM。

---

## 介面

純色模式下可在幾組配色間循環；桌布模式下文字按桌布明暗自動反色。
網速懸浮視窗顏色同樣按桌布亮度自動黑/白。


---

## 區域網路傳輸

車裡沒有 USB、沒有檔案管理器的時候：

```
手机和车机连同一个 Wi-Fi
→ 车机上打开「局域网传输」
→ 屏幕显示二维码和 http://192.168.x.x:8080
→ 手机扫码或输地址
→ 选文件，点发送
```

純 `ServerSocket` 實作，埠號按 8080/8081/8088/8888/9090 依次找空位。

---

## 目錄結構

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

## 測試

`.github/workflows/test.yml`：PR 與 beta 推送自動跑兩件事——

- **Robolectric 全元件冒煙**：從 manifest 讀出所有 Activity 逐個真啟動，新增頁面自動納入覆蓋；另有列表列點擊、影音頁四張卡路由、頁序、簡繁兩語文案齊全度、語言切換生效性等 40+ 用例
- **lint `NewApi` + `UnspecifiedImmutableFlag`**：把 minSdk 16 之下的 API 誤用擋在合併前

---

## 路線圖

- ✓ 桌面骨架 + 三頁（最近 / 應用 / 影音）+ 應用格狀
- ✓ 網速懸浮視窗 + 自動黑白
- ✓ 內建 4K 桌布 + 日夜自動
- ✓ 區域網路傳輸 + 二維碼
- ✓ 簡繁切換（應用內，跟隨系統為預設）
- ✓ 頻道 / 影視 / 音樂播放 —— 提供播放器能力，內容由使用者自行安排
- ✓ 自訂圖片桌布（最多 3 張，存於應用私有目錄）
- ✓ 收藏 + 最近播放 + 標題過濾
- ✓ 更新檢查（GitHub Releases）+ 崩潰兜底頁
- ○ 影音頁入口與首頁重設計 v2 對齊（隔壁負責視覺，程式碼側已按 3 欄收口）

---

## 支援 / Support

如果這個專案讓你的老車機多活了幾年，歡迎打賞，賞碼見[官網](https://gcy5.cn.mt)。**打賞不解鎖任何功能，所有功能永遠免費。**

**打賞不解鎖任何功能；賞碼就是一張靜態圖片，不接任何支付 SDK。**

---

## 免責聲明 / Disclaimer

**一、作品性質。** 本應用為個人開發者獨立完成的免費工具，依「現狀」提供，不作任何明示或默示的擔保，包括但不限於適銷性、特定用途適用性及不侵權之擔保。使用本應用的風險由使用者自行承擔；在法律允許的最大範圍內，作者不對因使用或無法使用本應用而產生的任何