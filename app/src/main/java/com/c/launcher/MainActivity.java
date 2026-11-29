package com.c.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.Manifest;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.GridView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * C桌面 主界面（稳定版 0.3）。
 *
 * 视觉体系：
 *  - 背景 = 大面积底色，内容坐在统一的半透明玻璃底座上
 *  - accent 只给小元素（焦点描边、圆点），不做大面积色块
 *  - 焦点态 = 3dp 白描边 + 放大 1.06（遥控器场景必须看清）
 *
 * 页面：应用 / 最近（两页，左右滑动或方向键翻页）
 * 竖屏当手机处理：全宽 2 列网格，无右侧留白
 */
public class MainActivity extends Activity {

    private static final int REQ_OVERLAY = 2001;
    private static final int REQ_NOTIFICATION = 2002;

    private ImageView ivWallpaper;
    private ImageView ivStatusDown;
    private ImageView ivStatusUp;
    private View bgTop;
    private View bgBottom;
    private View contentMain;
    private TextView tvClock;
    private TextView tvDate;
    private TextView tvWeather;
    private TextView tvBadge;
    private GridView gridApps;
    private AppAdapter adapter;
    private TextView tvPageTitle;
    private TextView tvPageDots;
    private TextView tvPageHint;
    private ImageView ivHubQr;
    private String hubQrUrl;

    /** 分屏桌面（左地图 / 右音乐）的两个面板；标准与 tv版 模式下为 null */
    private SplitMapPanel splitMap;
    private SplitMusicPanel splitMusic;
    private boolean splitMode;
    private boolean navMode;
    /** 导航桌面（地图铺满整屏）的地图面板；标准/tv/分屏模式下为 null */
    private SplitMapPanel navMap;

    private static final int PAGE_COUNT = 2;
    private static final int PAGE_APPS = 0;
    private static final int PAGE_RECENT = 1;
    private static final String PREFS_RECENT = "cdesk_recent";
    private static final String KEY_RECENT = "pkg_list";
    private static final int RECENT_MAX = 12;
    /** 应用网格列数：DPAD 边界判断和 setNumColumns 必须用同一个值，否则右键翻页位置会错 */
    private static final int APP_COLS = 6;
    /** 实际生效的应用列数：fitContentLayout() 按屏宽算，小屏 3 列 / 车机大屏 4~6 列 */
    private int appCols = APP_COLS;
    private int page = PAGE_RECENT;
    private int lastLang = -99;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private int curBgTop, curBgBottom;

    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            updateClock();
            ui.postDelayed(this, 1000L);
        }
    };

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LangManager.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CLog.init(this);
        CLog.i("onCreate start, sdk=" + android.os.Build.VERSION.SDK_INT);
        PerfDiag.markStart(this);
        // 崩溃 handler 已移到 App（进程入口），这里不再重复安装
        Screen.apply(this);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        // 桌面形态：标准版 / tv版 / 分屏（左地图右音乐）/ 导航（地图铺满整屏）/ tv多窗口（tvv扩展，双窗口调试）
        int form = DesktopForm.get(this);
        boolean tvvMode = form == DesktopForm.TVV;
        boolean tvmultiMode = form == DesktopForm.TV_MULTI;
        splitMode = form == DesktopForm.SPLIT;
        navMode = form == DesktopForm.NAV;
        if (splitMode) {
            // 分屏是独立形态：布局里没有时钟行/应用网格/翻页，走单独一套初始化，
            // 不进入下面的标准流程（否则 findViewById 全空、onResume 会 NPE）
            setContentView(R.layout.activity_main_split);
            setupSplit();
            return;
        }
        if (navMode) {
            // 导航形态是独立形态：布局里没有时钟行/应用网格/翻页，走单独一套初始化，
            // 不进入下面的标准流程（否则 findViewById 全空、onResume 会 NPE）
            setContentView(R.layout.activity_main_nav);
            setupNav();
            return;
        }
        setContentView(tvvMode ? R.layout.activity_main_tvv : tvmultiMode ? R.layout.activity_main_tv_multi : R.layout.activity_main);
        if (tvvMode) wireTvvCards();
        if (tvmultiMode) wireTvMultiWindow();
        // 按屏宽自适应：右侧留白 + 应用列数，小屏不再把应用挤没
        fitContentLayout();
        // 切语言会把 Activity 重建一遍，之前每次都掉回「应用」页。
        // 记住上次停在哪一页，重建后回到原处。
        page = getSharedPreferences("cdesk_core", MODE_PRIVATE).getInt("page_last", PAGE_APPS);
        if (page < 0 || page >= PAGE_COUNT) { page = PAGE_APPS; }

        ivWallpaper = (ImageView) findViewById(R.id.ivWallpaper);
        ivStatusDown = (ImageView) findViewById(R.id.ivStatusDown);
        ivStatusUp = (ImageView) findViewById(R.id.ivStatusUp);
        if (ivStatusDown != null) ivStatusDown.setVisibility(View.GONE);
        if (ivStatusUp != null) ivStatusUp.setVisibility(View.GONE);
        TextView tvVersion = (TextView) findViewById(R.id.tvVersion);
        if (tvVersion != null) {
            try {
                tvVersion.setText("b" + getPackageManager()
                        .getPackageInfo(getPackageName(), 0).versionName);
            } catch (Exception ignored) { }
        }
        bgTop = findViewById(R.id.bgTop);
        bgBottom = findViewById(R.id.bgBottom);
        contentMain = findViewById(R.id.contentMain);
        tvClock = (TextView) findViewById(R.id.tvClock);
        tvDate = (TextView) findViewById(R.id.tvDate);
        tvWeather = (TextView) findViewById(R.id.tvWeather);
        tvBadge = (TextView) findViewById(R.id.tvBadge);
        TextView tvTicker = (TextView) findViewById(R.id.tvTicker);
        if (tvTicker != null) {
            tvTicker.setSelected(true);   // 跑马灯必须 selected 才动
            tvTicker.setFocusable(false);
            tvTicker.setFocusableInTouchMode(false);
        }
        gridApps = (GridView) findViewById(R.id.gridApps);

        // 更新提醒：每天最多查一次，静默失败
        UpdateChecker.checkIfNeeded(this, new UpdateChecker.Callback() {
            @Override public void onLatest(String v) { }
            @Override public void onUpdate(String ver, String url, String notes) {
                if (tvBadge != null) {
                    tvBadge.setText(getString(R.string.update_found, ver));
                    tvBadge.setTextColor(ThemeManager.ACCENT2);
                    tvBadge.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            try {
                                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                            } catch (Exception ignored) { }
                        }
                    });
                }
            }

            @Override public void onForceUpdate(String ver, String url, String notes) {
                // 服务端 version.json 标了 "force":true：这次必须更新，对话框关不掉
                if (tvBadge != null) {
                    tvBadge.setText(getString(R.string.update_found, ver));
                    tvBadge.setTextColor(ThemeManager.ACCENT2);
                }
                CLog.i("force update required: " + ver);
                UpdatePrompt.show(MainActivity.this, ver, url, notes, true);
            }

            @Override public void onNotice(String id, String title, String body, final String url) {
                showNoticeOnce(id, title, body, url);
            }
        });

        // 启动时校验正版授权：令牌通过放行，未授权弹窗提示并退出。
        // SelfCheck 降级为辅助记录，不再作为唯一判定依据——定制版签名不同，
        // 由令牌的签名指纹绑定来确认授权身份。
        LicenseCheck.ensure(this, new LicenseCheck.Callback() {
            @Override public void onLicensed(String cid, String scope) {
                CLog.i("license ok: cid=" + cid + " scope=" + scope);
                // 日志页显示用：英文，避免被「英文界面不许出现中文」的测试抓出来
                if (!SelfCheck.isOfficial(MainActivity.this)) {
                    CLog.e("unofficial signature: package was modified or re-signed");
                }
            }
            @Override public void onDenied(String reason) {
                CLog.e("license denied: " + reason);
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setTitle(R.string.license_denied_title)
                        .setMessage(getString(R.string.license_denied_msg, reason))
                        .setCancelable(false)
                        .setPositiveButton(R.string.license_exit, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                MainActivity.this.finish();
                            }
                        })
                        .show();
            }
        });

        tvPageTitle = (TextView) findViewById(R.id.tvPageTitle);
        tvPageDots = (TextView) findViewById(R.id.tvPageDots);
        tvPageHint = (TextView) findViewById(R.id.tvPageHint);

        ivHubQr = (ImageView) findViewById(R.id.ivHubQr);
        if (ivHubQr != null) {
            ivHubQr.setFocusable(false);
            ivHubQr.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(MainActivity.this, RemoteActivity.class));
                }
            });
        }
        ensureHubRunning();
        ui.postDelayed(hubQrTick, 600);
        ui.postDelayed(hubQrTick, 2000);

        adapter = new AppAdapter(this);
        gridApps.setAdapter(adapter);
        // 触摸点击走 item 自己的监听：item 是 focusable，GridView.onItemClick 在触摸下收不到
        adapter.setOnCardClick(new AppAdapter.OnCardClick() {
            @Override public void onAppClick(int position) {
                if (page == PAGE_APPS) launchApp(adapter.getItem(position));
            }
        });

        ThemeManager.Palette p = ThemeManager.current(this);
        curBgTop = p.bgTop;
        curBgBottom = p.bgBottom;
        applyPalette(p, false);

        gridApps.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                launchApp(adapter.getItem(position));
            }
        });

        gridApps.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (page == PAGE_APPS) showAppMenu(position);
                return page == PAGE_APPS;
            }
        });

        // 遥控器 / 方向盘：在网格边缘按左右键翻页
        gridApps.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                int cols = appCols;
                int count = adapter.getCount();
                int pos = gridApps.getSelectedItemPosition();
                if (pos < 0) pos = 0;
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT && (count == 0 || (pos % cols) == 0)) { switchPage(page - 1); return true; }
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && (count == 0 || (pos % cols) == cols - 1 || pos == count - 1)) { switchPage(page + 1); return true; }
                return false;
            }
        });

        ui.post(clockTick);

        // 首启零打断：引导/须知全删（入口在设置页），悬浮窗权限只在第一次问一次
        if (!getSharedPreferences("cdesk_core", MODE_PRIVATE).getBoolean("overlay_asked", false)) {
            getSharedPreferences("cdesk_core", MODE_PRIVATE).edit().putBoolean("overlay_asked", true).commit();
            ensureOverlayPermission();
        }
    }

    /** 桌面起来就把遥控服务拉起；开机进桌面后不用再找物理遥控器 */
    private void ensureHubRunning() {
        if (!getSharedPreferences("cdesk_remote", MODE_PRIVATE).getBoolean("auto_start", true)) return;
        try {
            if (!RemoteService.isRunning()) RemoteService.start(this);
        } catch (Throwable ignored) { }
    }

    private final Runnable hubQrTick = new Runnable() {
        @Override public void run() { refreshHubQr(); }
    };

    private void refreshHubQr() {
        if (ivHubQr == null) return;
        String url = RemoteService.url();
        String token = RemoteService.token();
        if (!RemoteService.isRunning() || url == null || url.length() == 0
                || token == null || token.length() == 0) {
            ivHubQr.setVisibility(View.INVISIBLE);
            return;
        }
        String full = url + "/?k=" + token;
        if (full.equals(hubQrUrl)) {
            ivHubQr.setVisibility(View.VISIBLE);
            return;
        }
        try {
            com.google.zxing.qrcode.QRCodeWriter w = new com.google.zxing.qrcode.QRCodeWriter();
            java.util.Map<com.google.zxing.EncodeHintType, Object> hints =
                    new java.util.HashMap<com.google.zxing.EncodeHintType, Object>();
            hints.put(com.google.zxing.EncodeHintType.MARGIN, Integer.valueOf(1));
            com.google.zxing.common.BitMatrix mx =
                    w.encode(full, com.google.zxing.BarcodeFormat.QR_CODE, 260, 260, hints);
            int side = mx.getWidth();
            int[] px = new int[side * side];
            for (int y = 0; y < side; y++) {
                for (int xx = 0; xx < side; xx++) {
                    px[y * side + xx] = mx.get(xx, y) ? 0xFF11131B : 0xFFFFFFFF;
                }
            }
            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(
                    side, side, android.graphics.Bitmap.Config.ARGB_8888);
            bmp.setPixels(px, 0, side, 0, 0, side, side);
            ivHubQr.setImageBitmap(bmp);
            ivHubQr.setVisibility(View.VISIBLE);
            hubQrUrl = full;
        } catch (Throwable ignored) {
            ivHubQr.setVisibility(View.INVISIBLE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (splitMode) {
            PerfDiag.recordStartup(this);
            if (splitMap != null) splitMap.onResume();
            return;
        }
        if (navMode) {
            PerfDiag.recordStartup(this);
            if (navMap != null) navMap.onResume();
            return;
        }
        PerfDiag.recordStartup(this);
        fitContentLayout();
        if (adapter != null) {
            adapter.reload();
            applyPage(page);
        }
        // 遥控器开机第一下就该能走图标：焦点必须落在网格上，不能落在左上角按钮
        gridApps.post(new Runnable() {
            @Override public void run() {
                gridApps.setSelection(0);
                gridApps.requestFocus();
            }
        });
        ensureNotificationPermission();
        startSpeedService();
        ui.postDelayed(hubQrTick, 400);
        // 角标状态恢复：任何页面写过的状态在这里落回桌面
        android.content.SharedPreferences sp = getSharedPreferences("cdesk_status", 0);
        if (ivStatusDown != null) ivStatusDown.setVisibility(sp.getInt("down", 0) == 1 ? View.VISIBLE : View.GONE);
        if (ivStatusUp != null) ivStatusUp.setVisibility(sp.getInt("up", 0) == 1 ? View.VISIBLE : View.GONE);
    }

    /** 分屏/导航桌面退到后台：WebView 继续跑会白占内存，先挂起 */
    @Override
    protected void onPause() {
        super.onPause();
        if (splitMode && splitMap != null) splitMap.onPause();
        if (navMode && navMap != null) navMap.onPause();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacks(clockTick);
        if (splitMap != null) { splitMap.destroy(); splitMap = null; }
        if (navMap != null) { navMap.destroy(); navMap = null; }
        if (splitMusic != null) { splitMusic.destroy(); splitMusic = null; }
        super.onDestroy();
    }

    /**
     * 触摸/遥控双模的收口：
     * 手指抬起来之后，Android 会进入"触摸模式"，此时 GridView 上的焦点被系统清空，
     * 遥控器下一方向盘键可能落到任意控件。这里在每次触摸结束后把焦点拉回主网格，
     * 保证"摸完一下，遥控器马上就能接着用"。
     * 兼容性：dispatchTouchEvent 是 Activity API 1+ 方法 ✓
     */
    /** 左下角下载角标：true=显示（下载进行中）。静态方法，任何页面都能开关桌面角标 */
    public static void showDownloadBadge(android.content.Context c, boolean on) {
        android.content.SharedPreferences p = c.getSharedPreferences("cdesk_status", 0);
        p.edit().putInt("down", on ? 1 : 0).commit();
    }

    /** 右下角上传角标：true=显示（上传进行中） */
    public static void showUploadBadge(android.content.Context c, boolean on) {
        android.content.SharedPreferences p = c.getSharedPreferences("cdesk_status", 0);
        p.edit().putInt("up", on ? 1 : 0).commit();
    }

    private float touchDownX = 0f;
    private float touchDownY = 0f;
    private long touchDownTime = 0L;
    private static final int SWIPE_MIN_DISTANCE_DP = 60;
    private static final int SWIPE_MAX_TIME_MS = 300;

    /** 横竖屏交叉淡入：Activity 旋转会重建，实例字段清零，用静态字段记住上一次朝向 */
    private static boolean sOrientKnown = false;
    private static boolean sLastPortrait = false;

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            touchDownX = ev.getRawX();
            touchDownY = ev.getRawY();
            touchDownTime = System.currentTimeMillis();
        } else if (action == MotionEvent.ACTION_UP) {
            float dx = ev.getRawX() - touchDownX;
            float dy = ev.getRawY() - touchDownY;
            long dt = System.currentTimeMillis() - touchDownTime;
            int minDp = (int) (SWIPE_MIN_DISTANCE_DP * getResources().getDisplayMetrics().density);
            // 横向位移必须明显大于纵向，否则上下滑动会被误判成翻页
            if (dt < SWIPE_MAX_TIME_MS && Math.abs(dx) > minDp && Math.abs(dx) > Math.abs(dy)) {
                if (dx < 0) switchPage(page + 1);
                else switchPage(page - 1);
            }
        }
        boolean handled = super.dispatchTouchEvent(ev);
        if (action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_CANCEL) {
            View focus = getCurrentFocus();
            boolean focusOnButton = focus instanceof Button;
            if (gridApps != null && page == PAGE_APPS && !gridApps.hasFocus() && !focusOnButton) {
                gridApps.post(new Runnable() {
                    @Override public void run() {
                        if (gridApps != null && !gridApps.hasFocus()) {
                            gridApps.setSelection(gridApps.getSelectedItemPosition() < 0 ? 0 : gridApps.getSelectedItemPosition());
                            gridApps.requestFocus();
                        }
                    }
                });
            }
        }
        return handled;
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_H) {
            WPManager.setAuto(this, false);
            WPManager.setWhich(this, (WPManager.which(this) + 1) % 6);
            applyPalette(ThemeManager.current(this), false);
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    // ---------- 分页 ----------

    private void switchPage(int target) {
        int next = ((target % PAGE_COUNT) + PAGE_COUNT) % PAGE_COUNT;
        if (next == page) return;
        // 方向必须在更新 page 之前算，否则 page 已等于 next，方向恒为 -1
        int dir = next > page ? 1 : -1;
        page = next;
        CLog.i("switchPage -> " + page);
        applyPage(page);
        animatePageTransition(dir);
        if (gridApps.hasFocus()) {
            gridApps.setSelection(0);
            gridApps.requestFocus();
        }
    }

    /** 切页滑动动画：旧页滑出、新页滑入并淡入，方向由入参决定 */
    private void animatePageTransition(int dir) {
        if (gridApps == null) return;
        gridApps.setTranslationX(dir * -60);
        gridApps.setAlpha(0.3f);
        gridApps.animate()
                .translationX(0)
                .alpha(1f)
                .setDuration(180)
                .start();
    }

    /** 按当前屏宽自适应布局：
     *  - 横屏右侧留白 26% 给壁纸人物；竖屏当手机处理，留白 0%
     *  - 应用网格列数随可用宽度算：竖屏 2 列，横屏 3~6 列 */
    private void fitContentLayout() {
        try {
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            int wPx = dm.widthPixels;
            int hPx = dm.heightPixels;
            boolean portrait = hPx > wPx;
            float reserveRatio = portrait ? 0f : 0.26f;
            int reservePx = (int) (wPx * reserveRatio);
            View cm = findViewById(R.id.contentMain);
            if (cm != null) {
                int left = cm.getPaddingLeft();
                int top = cm.getPaddingTop();
                int bottom = cm.getPaddingBottom();
                cm.setPadding(left, top, reservePx, bottom);
            }
            // 横竖屏切换交叉淡入：旋转会重建 Activity，用静态字段记住上一次朝向，
            // 朝向变化时让内容整体淡入，避免硬切
            if (cm != null) {
                if (sOrientKnown && sLastPortrait != portrait) {
                    cm.setAlpha(0f);
                    cm.animate().alpha(1f).setDuration(220)
                            .setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator())
                            .start();
                }
                sOrientKnown = true;
                sLastPortrait = portrait;
            }
            int usablePx = wPx - (cm != null ? cm.getPaddingLeft() : 48) - reservePx;
            int usableDp = (int) (usablePx / dm.density);
            int cols;
            if (portrait) {
                cols = 2;
            } else {
                cols = (int) Math.round(usableDp / 104.0);
                if (cols < 3) cols = 3;
                if (cols > 6) cols = 6;
            }
            appCols = cols;
            if (gridApps != null) gridApps.setNumColumns(appCols);
        } catch (Throwable ignored) { }
    }

    /** 按当前页号切数据源（应用页/最近页共用 adapter） */
    private void applyPage(int p) {
        page = ((p % PAGE_COUNT) + PAGE_COUNT) % PAGE_COUNT;
        gridApps.setAdapter(adapter);
        gridApps.setNumColumns(appCols);
        gridApps.setSelection(0);

        List<AppAdapter.AppItem> all = adapter.allItems();
        List<AppAdapter.AppItem> list = new ArrayList<AppAdapter.AppItem>();
        if (page == PAGE_APPS) {
            list.addAll(AppArrangement.visible(this, all));
        } else if (page == PAGE_RECENT) {
            list.addAll(recentItems(all));
        }
        adapter.setItems(list);

        updatePageBar();

        if (list.isEmpty()) {
            tvPageHint.setVisibility(View.VISIBLE);
            tvPageHint.setText(page == PAGE_RECENT
                    ? R.string.page_recent_empty
                    : R.string.page_apps_empty);
        } else {
            tvPageHint.setVisibility(View.GONE);
        }
    }

    /** 服务端公告：同一个 id 只弹一次，点过「知道了」就不再打扰 */
    private void showNoticeOnce(String id, String title, String body, final String url) {
        if (id == null || id.length() == 0 || body == null || body.length() == 0) return;
        SharedPreferences sp = getSharedPreferences("cdesk_update", MODE_PRIVATE);
        if (id.equals(sp.getString("notice_shown_id", null))) return;
        sp.edit().putString("notice_shown_id", id).apply();

        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(title != null && title.length() > 0 ? title : getString(R.string.app_name));
        b.setMessage(body);
        b.setPositiveButton(R.string.notice_ok, null);
        if (url != null && url.length() > 0) {
            b.setNeutralButton(R.string.notice_more, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (Exception ignored) { }
                }
            });
        }
        b.show();
    }

    private void updatePageBar() {
        String title = page == PAGE_APPS ? getString(R.string.page_apps)
                : getString(R.string.page_recent);
        tvPageTitle.setText(title);
        StringBuilder dots = new StringBuilder();
        for (int i = 0; i < PAGE_COUNT; i++) {
            if (i > 0) dots.append("  ");
            dots.append(i == page ? "\u25CF" : "\u25CB");
        }
        tvPageDots.setText(dots.toString());
        tvPageDots.setTextColor(ThemeManager.current(this).accent);
    }

    public void onRemoteLongPress() {
        if (page == PAGE_APPS && gridApps != null) showAppMenu(gridApps.getSelectedItemPosition());
    }

    private void showAppMenu(final int position) {
        if (position < 0 || position >= adapter.getCount()) return;
        final AppAdapter.AppItem item = adapter.getItem(position);
        final String[] actions = new String[] {
                getString(R.string.app_move_left), getString(R.string.app_move_right), getString(R.string.app_uninstall)
        };
        new AlertDialog.Builder(this).setTitle(item.label).setItems(actions, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface dialog, int which) {
                if (which == 0) AppArrangement.move(MainActivity.this, item.pkg, -1, adapter.allItems());
                else if (which == 1) AppArrangement.move(MainActivity.this, item.pkg, 1, adapter.allItems());
                else requestUninstall(item.pkg);
                if (which < 2) { adapter.reload(); applyPage(page); }
            }
        }).show();
    }

    private void requestUninstall(String pkg) {
        try {
            Intent intent = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg));
            startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(this, getString(R.string.app_uninstall_failed), Toast.LENGTH_SHORT).show();
        }
    }

    /** 最近打开过的应用，最近的在最前 */
    private List<AppAdapter.AppItem> recentItems(List<AppAdapter.AppItem> all) {
        List<AppAdapter.AppItem> out = new ArrayList<AppAdapter.AppItem>();
        String raw = getSharedPreferences(PREFS_RECENT, MODE_PRIVATE).getString(KEY_RECENT, "");
        if (raw == null || raw.length() == 0) return out;
        String[] pkgs = raw.split(",");
        for (String pkg : pkgs) {
            if (pkg == null || pkg.length() == 0) continue;
            for (AppAdapter.AppItem it : all) {
                if (it.pkg.equals(pkg)) { out.add(it); break; }
            }
        }
        return out;
    }

    private void pushRecent(String pkg) {
        if (pkg == null || pkg.length() == 0) return;
        String raw = getSharedPreferences(PREFS_RECENT, MODE_PRIVATE).getString(KEY_RECENT, "");
        List<String> list = new ArrayList<String>();
        if (raw != null && raw.length() > 0) {
        for (String x : raw.split(",")) {
                if (x != null && x.length() > 0 && !x.equals(pkg)) list.add(x);
            }
        }
        list.add(0, pkg);
        while (list.size() > RECENT_MAX) list.remove(list.size() - 1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(list.get(i));
        }
        getSharedPreferences(PREFS_RECENT, MODE_PRIVATE).edit().putString(KEY_RECENT, sb.toString()).commit();
    }

    private void updateClock() {
        Date now = new Date();
        tvClock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        tvDate.setText(new SimpleDateFormat("yyyy-MM-dd  EEEE", Locale.getDefault()).format(now));
    }


    /** 把整套配色刷到所有界面元素（天气行、按钮） */
    private void applyPalette(ThemeManager.Palette p, boolean animate) {
        boolean hasWall = WPManager.apply(this, ivWallpaper, bgTop, bgBottom);
        if (hasWall) {
            // 有壁纸：文字按壁纸明暗反色，跳过主题渐变动画
            int wp = WPManager.effective(this);
            boolean dark = WPManager.isDarkWallpaper(wp);
            // 图标名颜色跟随壁纸明暗（海盐灰在奶油底上看不清）
            adapter.setLightBg(!dark);
            int big = dark ? 0xFFF2F3F8 : 0xFF232B3A;
            int dim = dark ? 0xFFB9BECB : 0xFF5A6474;
            tvClock.setTextColor(big);
            tvDate.setTextColor(dim);
            if (tvWeather != null) tvWeather.setTextColor(dim);
            tvBadge.setTextColor(dark ? 0xFFD9C2FF : 0xFF5A3FB0);
            lastLang = LangManager.index(this);
            updatePageBar();
            return;
        }
        int oldTop = curBgTop;
        int oldBottom = curBgBottom;
        curBgTop = p.bgTop;
        curBgBottom = p.bgBottom;
        if (animate) {
            ThemeManager.animateTextColor(tvClock, tvClock.getCurrentTextColor(), p.isLight ? p.fg : p.accent);
            ThemeManager.animateBackground(bgTop, bgBottom, oldTop, oldBottom, p.bgTop, p.bgBottom);
        } else {
            bgTop.setBackgroundColor(p.bgTop);
            bgBottom.setBackgroundColor(p.bgBottom);
            tvClock.setTextColor(p.isLight ? p.fg : p.accent);
        }

        tvDate.setTextColor(p.dim);
        if (tvWeather != null) {
            tvWeather.setTextColor(p.dim);
            tvWeather.setText("");
            WeatherManager.fetch(this, new WeatherManager.Callback() {
                @Override public void onResult(final String line) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            if (isFinishing()) return;
                            if (tvWeather == null) return;
                            tvWeather.setText(line == null ? "" : line);
                        }
                    });
                }
            });
            // 点天气 → 手动城市（IP 不准时的后路）
            tvWeather.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showWeatherCityDialog(); }
            });
        }
        tvBadge.setText(p.isLight ? R.string.theme_light : R.string.theme_dark);
        tvBadge.setTextColor(p.accent);
        lastLang = LangManager.index(this);
    }

    /** 启动被点中的第三方应用；失败就提示，不让桌面卡住 */
    /** 手动城市：城市名 + 纬度 + 经度，三行输入。留空城市名 = 回到自动 */
    private void showWeatherCityDialog() {
        final android.widget.EditText etCity = new android.widget.EditText(this);
        etCity.setHint(R.string.weather_hint_city);
        if (WeatherManager.manualCityName(this) != null) etCity.setText(WeatherManager.manualCityName(this));
        final android.widget.EditText etLat = new android.widget.EditText(this);
        etLat.setHint("lat (22.55)");
        final android.widget.EditText etLon = new android.widget.EditText(this);
        etLon.setHint("lon (114.05)");
        if (WeatherManager.manualLatLng(this) != null) {
            double[] ll = WeatherManager.manualLatLng(this);
            etLat.setText(String.valueOf(ll[0]));
            etLon.setText(String.valueOf(ll[1]));
        }
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = dp(20);
        box.setPadding(pad, dp(8), pad, 0);
        etCity.setSingleLine(true);
        etLat.setSingleLine(true);
        etLon.setSingleLine(true);
        box.addView(etCity);
        box.addView(etLat);
        box.addView(etLon);

        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.weather_manual)
                .setView(box)
                .setPositiveButton(android.R.string.ok, new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        String city = etCity.getText() == null ? "" : etCity.getText().toString().trim();
                        if (city.length() == 0) {
                            WeatherManager.setAutoCity(MainActivity.this);
                            WeatherManager.fetch(MainActivity.this, weatherRefresh());
                            return;
                        }
                        try {
                            double lat = Double.parseDouble(etLat.getText().toString().trim());
                            double lon = Double.parseDouble(etLon.getText().toString().trim());
                            WeatherManager.setManualCity(MainActivity.this, city, lat, lon);
                            WeatherManager.fetch(MainActivity.this, weatherRefresh());
                        } catch (NumberFormatException e) {
                            android.widget.Toast.makeText(MainActivity.this,
                                    R.string.shell_failed, android.widget.Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNeutralButton(R.string.weather_auto, new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        WeatherManager.setAutoCity(MainActivity.this);
                        WeatherManager.fetch(MainActivity.this, weatherRefresh());
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private WeatherManager.Callback weatherRefresh() {
        return new WeatherManager.Callback() {
            @Override public void onResult(final String line) {
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || tvWeather == null) return;
                        tvWeather.setText(line == null ? "" : line);
                    }
                });
            }
        };
    }

    /**
     * 启动应用。
     *
     * 旧实现把 doLaunch 挂在 ViewPropertyAnimator 的 withEndAction 上，
     * 只有那 160ms 动画正常收尾才会真正启动 —— 窗口失焦、系统关掉动画、
     * view 被回收，回调就不会来，图标点了毫无反应（作为桌面时最容易复现）。
     * 现在改成：先启动，动效只做视觉反馈，不影响启动。
     */
    private void launchApp(final AppAdapter.AppItem it) {
        if (it == null) return;
        doLaunch(it);
        try {
            View focused = getCurrentFocus();
            if (focused != null) {
                focused.animate().scaleX(0.94f).scaleY(0.94f).setDuration(60).start();
            }
        } catch (Throwable ignored) { }
    }

    /**
     * 三级兜底启动，任何一级成功就返回：
     *   1. 显式 ComponentName（最快最准）
     *   2. PackageManager 给的启动 Intent（适配包可见性过滤）
     *   3. 隐式 ACTION_MAIN + CATEGORY_LAUNCHER + setPackage
     * 全失败才提示，并把原因一起显示出来，便于截图定位。
     */
    private void doLaunch(AppAdapter.AppItem it) {
        if (it == null) return;

        // 点自己：唤出系统「选择桌面」窗口，而不是再启动一次
        if (getPackageName().equals(it.pkg)) {
            openHomeChooser();
            return;
        }

        Throwable last = null;

        // 1) 显式组件
        if (it.cls != null) {
            try {
                ComponentName cn = new ComponentName(it.pkg, it.cls);
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.addCategory(Intent.CATEGORY_LAUNCHER);
                i.setComponent(cn);
                i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(i);
                CLog.i("launch ok(component) " + it.pkg + "/" + it.cls);
                pushRecent(it.pkg);
                return;
            } catch (Throwable t) {
                last = t;
                CLog.e("launch component failed " + it.pkg, t);
            }
        }

        // 2) 系统启动 Intent
        try {
            Intent li = getPackageManager().getLaunchIntentForPackage(it.pkg);
            if (li != null) {
                li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(li);
                CLog.i("launch ok(intent) " + it.pkg);
                pushRecent(it.pkg);
                return;
            }
        } catch (Throwable t) {
            last = t;
            CLog.e("launch intent failed " + it.pkg, t);
        }

        // 3) 隐式
        try {
            Intent im = new Intent(Intent.ACTION_MAIN);
            im.addCategory(Intent.CATEGORY_LAUNCHER);
            im.setPackage(it.pkg);
            im.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(im);
            CLog.i("launch ok(implicit) " + it.pkg);
            pushRecent(it.pkg);
            return;
        } catch (Throwable t) {
            last = t;
            CLog.e("launch implicit failed " + it.pkg, t);
        }

        String why = last == null ? "" : last.getClass().getSimpleName()
                + (last.getMessage() == null ? "" : ": " + last.getMessage());
        if (why.length() > 90) why = why.substring(0, 90);
        Toast.makeText(this, it.label + "  " + getString(R.string.launch_failed)
                + (why.length() > 0 ? "\n" + why : ""), Toast.LENGTH_LONG).show();
    }

    /** 桌面不该被返回键退出 */
    @Override
    public void onBackPressed() {
    }

    /** 唤出系统桌面选择器；设不了默认时退回引导页 */
    private void openHomeChooser() {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(home);
            Toast.makeText(this, R.string.choose_home_hint, Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            try {
                startActivity(new Intent(this, SetupActivity.class));
            } catch (Throwable ignored) { }
        }
    }

    private void ensureOverlayPermission() {
        if (Build.VERSION.SDK_INT < 23) return;
        if (!Settings.canDrawOverlays(this)) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivityForResult(i, REQ_OVERLAY);
            } catch (Throwable ignored) { }
        }
    }

    private void ensureNotificationPermission() {
        // Android 13+ 通知需运行时授权；前台服务通知本身豁免，此处为面向未来普通通知补全
        if (Build.VERSION.SDK_INT < 33) return;
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) return;
        SharedPreferences sp = getSharedPreferences("cdesk_core", MODE_PRIVATE);
        if (sp.getBoolean("notif_asked", false)) return;
        sp.edit().putBoolean("notif_asked", true).commit();
        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATION);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIFICATION) {
            // 授权与否都不阻断：前台服务通知豁免，更新弹窗走 AlertDialog/Toast 不受影响
            startSpeedService();
        }
    }

    private void startSpeedService() {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) return;
        Intent svc = new Intent(this, SpeedService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(svc);
            else startService(svc);
        } catch (Throwable t) {
            // 厂商 ROM（澎湃/Flyme/ColorOS 等）常限制后台服务启动，静默失败会让用户误以为功能坏了
            Toast.makeText(this, R.string.guardian_service_failed, Toast.LENGTH_LONG).show();
        }
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    // ---------- tv版：左右悬浮卡片接入 ----------

    /** 接入 tv版左右悬浮卡片：左侧高德、右侧音乐，点一下拉起已装 App */
    private void wireTvvCards() {
        View cardAmap = findViewById(R.id.cardAmap);
        if (cardAmap != null) {
            cardAmap.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!launchByPackage("com.autonavi.minimap")) {
                        Toast.makeText(MainActivity.this, R.string.amap_not_installed, Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
        View cardMusic = findViewById(R.id.cardMusic);
        if (cardMusic != null) {
            cardMusic.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    // 优先拉起常见音乐 App，都未装才提示
                    if (launchByPackage("com.tencent.qqmusic")) return;
                    if (launchByPackage("com.netease.cloudmusic")) return;
                    Toast.makeText(MainActivity.this, R.string.music_not_installed, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    // ---------- tv多窗口：双窗口切换接线 ----------

    /** tv多窗口调试形态接线：双窗口面板，触控点左右按钮切窗口为主，遥控方向键辅助切换。
     *  切换状态存 SharedPreferences，重建后保留。tv场景触控为主，点击切换是主交互。 */
    private void wireTvMultiWindow() {
        // 左切换按钮：点一下把窗口2切到显示（窗口1←窗口2），再点切回窗口1
        View lvToggleL = findViewById(R.id.ivMultiToggleL);
        if (lvToggleL != null) {
            lvToggleL.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    tvMultiNextWindow(-1);
                }
            });
        }
        // 右切换按钮：点一下把窗口1切到显示
        View rvToggleR = findViewById(R.id.ivMultiToggleR);
        if (rvToggleR != null) {
            rvToggleR.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    tvMultiNextWindow(1);
                }
            });
        }
        // tv多窗口切换按钮：触控点左右按钮切窗口，为主交互；tv场景遥控方向键辅助很少，不接键盘切换
    }

    /** tv多窗口切换窗口：0=窗口1显示，1=窗口2显示 */
    private void tvMultiNextWindow(int delta) {
        int current = getSharedPreferences("cdesk_core", MODE_PRIVATE).getInt("tv_multi_window", 0);
        int next = (current + delta + 2) % 2;
        // 切换容器与标题
        View win1 = findViewById(R.id.tvMultiWin1);
        View win2 = findViewById(R.id.tvMultiWin2);
        TextView t1 = findViewById(R.id.tvMultiWin1Title);
        TextView t2 = findViewById(R.id.tvMultiWin2Title);
        if (win1 != null) win1.setVisibility(next == 0 ? View.VISIBLE : View.GONE);
        if (win2 != null) win2.setVisibility(next == 1 ? View.VISIBLE : View.GONE);
        if (t1 != null) t1.setText(next == 0 ? R.string.tv_multi_win1_label : R.string.tv_multi_win2_label);
        if (t2 != null) t2.setText(next == 0 ? R.string.tv_multi_win2_label : R.string.tv_multi_win1_label);
        getSharedPreferences("cdesk_core", MODE_PRIVATE).edit().putInt("tv_multi_window", next).commit();
    }
    private boolean launchByPackage(String pkg) {
        Intent intent = getPackageManager().getLaunchIntentForPackage(pkg);
        if (intent != null) {
            startActivity(intent);
            return true;
        }
        return false;
    }

    /** 记住当前页号，切语言/重建后回到这一页 */
    private void savePage() {
        try {
            getSharedPreferences("cdesk_core", MODE_PRIVATE).edit().putInt("page_last", page).commit();
        } catch (Throwable ignored) {
        }
    }

    /**
     * 分屏桌面初始化：左 62% 地图 + 右 38% 音乐。
     *
     * 刻意不复用标准桌面的时钟/网格流程 —— 分屏是「以地图为主体」的形态，
     * 没有分页、没有应用网格，硬塞进原流程只会到处判空。
     */
    private void setupSplit() {
        splitMode = true;

        // ---- 地图面板 ----
        android.webkit.WebView web = (android.webkit.WebView) findViewById(R.id.webMap);
        View mapFallback = findViewById(R.id.ivMapFallback);
        if (mapFallback != null) {
            // 退化底图：纯色 + 定位点，不依赖任何资源文件，缺网也不会是白块
            mapFallback.setBackgroundColor(0xFF0B1220);
        }
        splitMap = new SplitMapPanel(web, mapFallback);
        splitMap.setup();

        // ---- 时钟 ----
        final TextView tvSplitClock = (TextView) findViewById(R.id.tvSplitClock);
        final TextView tvSplitWeather = (TextView) findViewById(R.id.tvSplitWeather);
        if (tvSplitClock != null) {
            ui.post(new Runnable() {
                @Override public void run() {
                    try {
                        java.util.Calendar c = java.util.Calendar.getInstance();
                        tvSplitClock.setText(String.format(java.util.Locale.US, "%02d:%02d",
                                c.get(java.util.Calendar.HOUR_OF_DAY),
                                c.get(java.util.Calendar.MINUTE)));
                    } catch (Throwable ignored) { }
                    // 30 秒刷一次就够，秒级刷新在车机上纯属白耗电
                    ui.postDelayed(this, 30000L);
                }
            });
        }
        if (tvSplitWeather != null) {
            // 天气不在分屏首屏做（要联网、要权限、失败还会跳）；先只占位显示城市，
            // 后续要接就在 WeatherManager.fetch 回调里填这一行。
            tvSplitWeather.setText(R.string.split_weather_placeholder);
        }

        // ---- 导航卡：点击拉起高德；未装则提示 ----
        View navCard = findViewById(R.id.splitNavCard);
        if (navCard != null) {
            navCard.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!Launch.app(MainActivity.this, "com.autonavi.minimap")) {
                        Toast.makeText(MainActivity.this,
                                R.string.amap_not_installed, Toast.LENGTH_SHORT).show();
                    }
                }
            });
            navCard.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean has) {
                    // 焦点用缩放+白环表达，遥控器三米外也能看清
                    v.animate().scaleX(has ? 1.02f : 1f).scaleY(has ? 1.02f : 1f)
                            .setDuration(120).start();
                }
            });
        }
        TextView navSub = (TextView) findViewById(R.id.tvSplitNavSub);
        if (navSub != null) {
            // 装了高德才说「导航在高德里走」，否则提示去装，避免误导
            boolean installed = false;
            try {
                getPackageManager().getPackageInfo("com.autonavi.minimap", 0);
                installed = true;
            } catch (Throwable ignored) { }
            navSub.setText(installed
                    ? R.string.split_nav_sub
                    : R.string.split_nav_sub_missing);
        }

        // ---- 音乐面板 ----
        splitMusic = new SplitMusicPanel(this,
                (ImageView) findViewById(R.id.ivSplitCover),
                (TextView) findViewById(R.id.tvSplitTitle),
                (TextView) findViewById(R.id.tvSplitArtist),
                (ProgressBar) findViewById(R.id.pbSplit),
                (ImageButton) findViewById(R.id.btnSplitPlay),
                (ImageButton) findViewById(R.id.btnSplitPrev),
                (ImageButton) findViewById(R.id.btnSplitNext),
                (ImageButton) findViewById(R.id.btnSplitMusicApp));
        splitMusic.setup();

        // ---- 焦点落点：遥控器开机第一下要能操作，默认给播放键 ----
        ImageButton play = (ImageButton) findViewById(R.id.btnSplitPlay);
        if (play != null) {
            play.post(new Runnable() {
                @Override public void run() { play.requestFocus(); }
            });
        }
    }

    /**
     * 导航桌面初始化：地图铺满整屏 + 左下导航卡 + 右上时钟芯片。
     *
     * 地图用 SplitMapPanel（Leaflet + OSM 瓦片），与分屏共用同一套地图加载逻辑；
     * 导航形态下地图占满整屏，没有音乐面板，所以初始化里不建 SplitMusicPanel。
     */
    private void setupNav() {
        navMap = new SplitMapPanel(
                (android.webkit.WebView) findViewById(R.id.webNavMap),
                (android.widget.ImageView) findViewById(R.id.ivNavMapFallback));
        navMap.setup();

        // ---- 时钟：右上芯片，30 秒刷一次，秒级刷新纯耗电 ----
        final android.widget.TextView tvNavClock =
                (android.widget.TextView) findViewById(R.id.tvNavClock);
        final android.widget.TextView tvNavWeather =
                (android.widget.TextView) findViewById(R.id.tvNavWeather);
        ui.post(new Runnable() {
            @Override public void run() {
                try {
                    java.util.Calendar c = java.util.Calendar.getInstance();
                    tvNavClock.setText(String.format(java.util.Locale.US, "%02d:%02d",
                            c.get(java.util.Calendar.HOUR_OF_DAY),
                            c.get(java.util.Calendar.MINUTE)));
                } catch (Throwable ignored) { }
                ui.postDelayed(this, 30000L);
            }
        });
        // 天气占位：导航形态首屏不强制联网查天气，先显示默认文案，后续要接在回调里填
        if (tvNavWeather != null) tvNavWeather.setText(R.string.nav_weather);

        // ---- 导航卡：点击拉起高德查导航；未装则提示，避免误导用户 ========
        android.widget.LinearLayout navCard =
                (android.widget.LinearLayout) findViewById(R.id.navNavCard);
        if (navCard != null) {
            navCard.setOnClickListener(new android.view.View.OnClickListener() {
                @Override public void onClick(android.view.View v) {
                    if (!Launch.app(MainActivity.this, "com.autonavi.minimap")) {
                        android.widget.Toast.makeText(MainActivity.this,
                                R.string.nav_open_amap,
                                android.widget.Toast.LENGTH_SHORT).show();
                    }
                }
            });
            navCard.setOnFocusChangeListener(new android.view.View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(android.view.View v, boolean has) {
                    v.animate().scaleX(has ? 1.02f : 1f).scaleY(has ? 1.02f : 1f)
                            .setDuration(120).start();
                }
            });
        }
        // 导航卡内文字更新（装了高德才提示正常入口）
        android.widget.TextView navRoute = (android.widget.TextView) findViewById(R.id.tvNavRoute);
        android.widget.TextView navRouteDesc = (android.widget.TextView) findViewById(R.id.tvNavRouteDesc);
        if (navRoute != null || navRouteDesc != null) {
            boolean installed = false;
            try {
                getPackageManager().getPackageInfo("com.autonavi.minimap", 0);
                installed = true;
            } catch (Throwable ignored) { }
            // 导航卡默认显示「打开高德」占位；装了高德把动作描述补成引导
            if (navRoute != null) {
                navRoute.setText(installed
                        ? R.string.nav_open_amap
                        : R.string.nav_open_amap);
            }
            if (navRouteDesc != null) navRouteDesc.setText(installed
                    ? R.string.nav_open_amap_hint
                    : R.string.nav_open_amap_hint);
        }

        // ---- 地图加载失败时露出静态底图，避免黑洞 ========
        android.widget.ImageView mapFallback =
                (android.widget.ImageView) findViewById(R.id.ivNavMapFallback);
        if (mapFallback != null) {
            mapFallback.setBackgroundColor(0xFF0B1220);
        }
        // 焦点落点：导航卡可操作，遥控器第一下就给导航卡，方便直接点导航
        if (navCard != null) {
            navCard.post(new Runnable() {
                @Override public void run() { navCard.requestFocus(); }
            });
        }
    }

}
