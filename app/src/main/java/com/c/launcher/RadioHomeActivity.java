package com.c.launcher;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * 电台：从影音入口拆出来单独一页。
 * 默认读内置 assets/radio.json（实测能出流，打开就能听），
 * 内置表空了再退回 Radio Browser 公共接口。
 */
public class RadioHomeActivity extends Activity {

    private final List<String> titles = new ArrayList<String>();
    private final List<String> subs = new ArrayList<String>();
    private final List<String> urls = new ArrayList<String>();
    private TextView tvState;
    private BaseAdapter adapter;
    private ListView list;
    private MusicKernel.ModeListener modeListener;

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LangManager.wrap(base));
    }

    private static final class RadioResult {
        final List<String> names;
        final List<String> urls;
        final List<String> subs;
        final String err;
        RadioResult(List<String> n, List<String> u, List<String> s, String e) {
            names = n; urls = u; subs = s; err = e;
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_radio_home);
        Screen.apply(this);
        findViewById(android.R.id.content).setBackgroundColor(ThemeManager.current(this).bgTop);
        tvState = (TextView) findViewById(R.id.tvRadioState);
        list = (ListView) findViewById(R.id.lvRadio);
        adapter = new StationAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                if (pos < 0 || pos >= urls.size()) { return; }
                MusicKernel.get(RadioHomeActivity.this).playAt(pos);
                CLog.i("radio: play " + titles.get(pos));
            }
        });

        wireFilter(R.id.btnRadioAll, null);
        wireFilter(R.id.btnRadioCn, true);
        wireFilter(R.id.btnRadioIntl, false);
        wireModeButton();

        // 进页把焦点落在列表，遥控器上/下直接选台，上键可回顶部按钮。
        list.post(new Runnable() {
            @Override public void run() {
                if (getCurrentFocus() == null) list.requestFocus();
            }
        });
        loadBuiltin(null);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (MediaControl.handle(this, e.getKeyCode())) return true;
            if (list != null && TvNav.rescueKey(this, e, list)) return true;
        }
        return super.dispatchKeyEvent(e);
    }

    private void wireModeButton() {
        final android.widget.Button btn = (android.widget.Button) findViewById(R.id.btnPlayMode);
        modeListener = new MusicKernel.ModeListener() {
            @Override public void onModeChanged(int mode) {
                if (isFinishing() || btn == null) return;
                btn.setText(getString(R.string.play_mode_full,
                        getString(MusicKernel.modeLabelRes(mode))));
            }
        };
        if (btn != null) {
            try { ThemeManager.styleButton(btn, ThemeManager.current(this)); } catch (Throwable ignored) { }
            btn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    MusicKernel.get(RadioHomeActivity.this).cyclePlayMode();
                }
            });
        }
        MusicKernel.get(this).addModeListener(modeListener);
    }

    @Override protected void onDestroy() {
        if (modeListener != null) MusicKernel.get(this).removeModeListener(modeListener);
        super.onDestroy();
    }

    private void wireFilter(int id, final Boolean cn) {
        android.widget.Button btn = (android.widget.Button) findViewById(id);
        if (btn == null) { return; }
        try { ThemeManager.styleButton(btn, ThemeManager.current(this)); } catch (Throwable ignored) { }
        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { loadBuiltin(cn); }
        });
    }

    /** 内置电台：assets/radio.json。cn 为 null 表示国内+国际全列。 */
    private void loadBuiltin(Boolean cn) {
        final List<String> n = new ArrayList<String>();
        final List<String> u = new ArrayList<String>();
        final List<String> s = new ArrayList<String>();
        try {
            java.io.InputStream in = getAssets().open("radio.json");
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int len;
            while ((len = in.read(buf)) > 0) { bo.write(buf, 0, len); }
            in.close();
            org.json.JSONArray arr = new org.json.JSONArray(new String(bo.toByteArray(), "UTF-8"));
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject o = arr.getJSONObject(i);
                String c = o.optString("c", "intl");
                if (cn != null && cn != "cn".equals(c)) { continue; }
                String name = o.optString("n", "");
                String url = o.optString("u", "");
                if (name.length() == 0 || url.length() == 0) { continue; }
                n.add(name);
                u.add(url);
                s.add(o.optString("s", ""));
            }
        } catch (Throwable t) {
            CLog.e("radio: builtin read failed " + t);
        }
        CLog.i("radio: builtin filter=" + cn + " got=" + n.size());
        if (n.isEmpty()) { loadRemote(cn != null && cn); return; }
        reset();
        titles.addAll(n);
        urls.addAll(u);
        subs.addAll(s);
        afterLoad();
    }

    /** 内置表为空时的兜底：Radio Browser 公共接口（镜像逐个换）。 */
    private void loadRemote(final boolean cn) {
        tvState.setVisibility(View.VISIBLE);
        tvState.setText(R.string.musicpg_loading);
        VodAsync.go(this, new VodAsync.Job<RadioResult>() {
            @Override public RadioResult run() throws Exception {
                List<String> n = new ArrayList<String>();
                List<String> u = new ArrayList<String>();
                List<String> s = new ArrayList<String>();
                String err = null;
                String query = cn
                        ? "/json/stations/search?countrycode=CN&limit=200&hidebroken=true&order=clickcount&reverse=true"
                        : "/json/stations/search?limit=200&hidebroken=true&order=clickcount&reverse=true";
                String[] hosts = new String[] {
                        "https://de1.api.radio-browser.info",
                        "https://de2.api.radio-browser.info",
                        "https://at1.api.radio-browser.info",
                        "https://nl1.api.radio-browser.info"
                };
                for (int i = 0; i < hosts.length; i++) {
                    try {
                        String json = fetch(hosts[i] + query);
                        org.json.JSONArray arr = new org.json.JSONArray(json);
                        for (int k = 0; k < arr.length(); k++) {
                            org.json.JSONObject o = arr.getJSONObject(k);
                            String url = o.optString("url_resolved", "");
                            if (url.length() == 0) { url = o.optString("url", ""); }
                            String name = o.optString("name", "").trim();
                            if (url.length() == 0 || name.length() == 0) { continue; }
                            String country = o.optString("country", "");
                            String bitrate = o.optString("bitrate", "");
                            String sub = country;
                            if (bitrate.length() > 0 && !"0".equals(bitrate)) { sub = country + " · " + bitrate + "kbps"; }
                            n.add(name);
                            u.add(url);
                            s.add(sub);
                        }
                        if (n.size() > 0) { break; }
                    } catch (Throwable t) {
                        err = String.valueOf(t);
                    }
                }
                return new RadioResult(n, u, s, err);
            }
        }, new VodAsync.Done<RadioResult>() {
            @Override public void ok(RadioResult r) {
                reset();
                titles.addAll(r.names);
                urls.addAll(r.urls);
                subs.addAll(r.subs);
                CLog.i("radio: remote cn=" + cn + " got=" + r.names.size());
                afterLoad();
                if (r.err != null && r.names.isEmpty()) { tvState.setText(R.string.musicpg_failed); }
            }
            @Override public void fail(String e) {
                reset();
                afterLoad();
                tvState.setText(R.string.musicpg_failed);
                CLog.e("radio: remote load failed " + e);
            }
        });
    }

    private void reset() {
        titles.clear();
        subs.clear();
        urls.clear();
    }

    private void afterLoad() {
        adapter.notifyDataSetChanged();
        tvState.setVisibility(titles.isEmpty() ? View.VISIBLE : View.GONE);
        if (titles.isEmpty()) { tvState.setText(R.string.musicpg_empty); }
        MusicKernel.get(this).setQueue(urls, titles, true);
    }

    private static String fetch(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(12000);
        c.setRequestProperty("User-Agent", "CDesk");
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) { sb.append(line).append('\n'); }
            return sb.toString();
        } finally {
            if (br != null) { try { br.close(); } catch (Throwable ignored) { } }
            c.disconnect();
        }
    }

    private final class StationAdapter extends BaseAdapter {
        @Override public int getCount() { return titles.size(); }
        @Override public Object getItem(int p) { return titles.get(p); }
        @Override public long getItemId(int p) { return p; }
        @Override public View getView(int pos, View cv, ViewGroup parent) {
            View v = cv;
            if (v == null) { v = LayoutInflater.from(RadioHomeActivity.this).inflate(R.layout.item_vod_video, parent, false); }
            ((TextView) v.findViewById(R.id.tvName)).setText(titles.get(pos));
            TextView r = (TextView) v.findViewById(R.id.tvRemark);
            String a = pos < subs.size() ? subs.get(pos) : "";
            if (a == null || a.length() == 0) { r.setVisibility(View.GONE); }
            else { r.setVisibility(View.VISIBLE); r.setText(a); }
            return v;
        }
    }
}
