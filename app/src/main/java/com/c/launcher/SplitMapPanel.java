package com.c.launcher;

import android.annotation.SuppressLint;
import android.graphics.Bitmap;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * 分屏桌面的地图面板：用 WebView 承载 Leaflet + OSM 在线瓦片。
 *
 * <h3>为什么是 WebView 而不是高德 SDK</h3>
 * <ul>
 *   <li>高德 SDK 要 AppKey、要 sha1 绑定包名、要审；用户换机器换签名就得重配，车机上装完就废。</li>
 *   <li>高德 SDK 的 so 库对 minSdk 16 的老车机不友好，armeabi 早被砍。</li>
 *   <li>WebView 是系统自带，零额外体积，离线包不推进来也照样能跑底图。</li>
 * </ul>
 * 代价：WebView 只能「看」不能「导航」。所以底部导航卡点击直接拉起已装的高德 App，
 * 真导航交给高德，桌面这层只做「随时看得见自己在哪」。
 *
 * <h3>省内存</h3>
 * 桌面会被反复切前台，WebView 不销毁会一直占着渲染进程。<br/>
 * 因此 onPause 时 stopLoading、不可见时挂起，onDestroy 时彻底销毁。
 */
public class SplitMapPanel {

    /** 暗色地图样式：先尝试 OSM 官方瓦片叠加 CSS 滤镜，失败退回纯色底。 */
    private static final String MAP_HTML =
            "<!doctype html><html><head><meta charset='utf-8'>"
            + "<meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no'>"
            + "<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'/>"
            + "<style>"
            + "html,body,#m{height:100%;margin:0;background:#0b1220;overflow:hidden}"
            // 夜间滤镜：反相 + 降饱和 + 染蓝，让 OSM 原色变成导航底图那种深蓝
            + ".leaflet-tile-pane{filter:invert(1) hue-rotate(200deg) brightness(.72) contrast(1.1) saturate(.55)}"
            + ".leaflet-control-attribution{font-size:8px;background:rgba(0,0,0,.35)!important;color:#64748b!important}"
            + ".leaflet-control-attribution a{color:#64748b!important}"
            + ".leaflet-control-zoom{display:none}"
            + "</style></head><body><div id='m'></div>"
            + "<script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>"
            + "<script>"
            + "var map=L.map('m',{zoomControl:false,attributionControl:true}).setView([39.9087,116.3975],15);"
            + "L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:18,"
            + "attribution:'OSM'}).addTo(map);"
            // 中心定位点：蓝点 + 光晕，车机上看得出「我在这」
            + "L.circleMarker([39.9087,116.3975],{radius:7,color:'#8B9CFF',weight:3,"
            + "fillColor:'#4F46E5',fillOpacity:1}).addTo(map);"
            + "L.circleMarker([39.9087,116.3975],{radius:18,color:'#4F46E5',weight:0,"
            + "fillColor:'#4F46E5',fillOpacity:.18}).addTo(map);"
            + "</script></body></html>";

    private final WebView web;
    private final View fallback;
    private boolean loaded;

    public SplitMapPanel(WebView web, View fallback) {
        this.web = web;
        this.fallback = fallback;
    }

    @SuppressLint("SetJavaScriptEnabled")
    public void setup() {
        if (web == null) return;
        try {
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            // 禁用缩放控件与手势：车机是遥控/触摸，多指缩放容易误触
            s.setBuiltInZoomControls(false);
            s.setDisplayZoomControls(false);
            s.setSupportZoom(false);
            // 混合内容：pinned HTTPS 页面无需放宽，保持默认更安全
            s.setLoadWithOverviewMode(true);
            s.setUseWideViewPort(true);

            web.setBackgroundColor(0xFF0B1220);
            web.setWebViewClient(new WebViewClient() {
                @Override
                public void onPageStarted(WebView v, String url, Bitmap favicon) {
                    loaded = true;
                }

                @Override
                public void onReceivedError(WebView v, int code, String desc, String url) {
                    showFallback();
                }
            });

            web.loadDataWithBaseURL("https://localhost/", MAP_HTML,
                    "text/html", "utf-8", null);
        } catch (Throwable t) {
            // 老机器 WebView 缺失/被裁剪时不让桌面崩，直接退底图
            CLog.e("SplitMapPanel.setup failed: " + t);
            showFallback();
        }
    }

    /** 无网络或 WebView 起不来时，露出静态底图，至少不出现黑洞 */
    private void showFallback() {
        if (fallback != null) fallback.setVisibility(View.VISIBLE);
        if (web != null) web.setVisibility(View.GONE);
    }

    public void onResume() {
        if (web != null && loaded) {
            try { web.onResume(); } catch (Throwable ignored) { }
        }
    }

    public void onPause() {
        if (web != null) {
            try {
                web.stopLoading();
                web.onPause();
            } catch (Throwable ignored) { }
        }
    }

    public void destroy() {
        if (web == null) return;
        try {
            web.stopLoading();
            web.loadUrl("about:blank");
            web.onPause();
            web.removeAllViews();
            web.destroy();
        } catch (Throwable ignored) { }
    }
}
