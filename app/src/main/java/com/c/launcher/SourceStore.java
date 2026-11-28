package com.c.launcher;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 音源管理：支持多个源，用户可添加、删除、切换当前源。
 *
 * 存储格式（SharedPreferences "cdesk_core"）：
 *   vod_sources       JSON 数组 [{name,url}, ...]
 *   vod_active_index  当前活跃源的下标
 *   live_sources      同上
 *   live_active_index 同上
 *
 * 旧版单源字段 vod_api / live_api 由 migrateFromLegacy() 迁移到多源。
 */
public final class SourceStore {

    public static final class Source {
        public final String name;
        public final String url;
        public Source(String name, String url) { this.name = name; this.url = url; }
    }

    private static final String PREF = "cdesk_core";
    private static final String KEY_VOD = "vod_sources";
    private static final String KEY_VOD_ACTIVE = "vod_active_index";
    private static final String KEY_LIVE = "live_sources";
    private static final String KEY_LIVE_ACTIVE = "live_active_index";
    private static final String KEY_LIVE_DEFAULT = "live_default_channel";

    private SourceStore() { }

    /** 读取源列表 */
    public static List<Source> getSources(Context c, boolean isVod) {
        String raw = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getString(isVod ? KEY_VOD : KEY_LIVE, "");
        List<Source> out = new ArrayList<Source>();
        if (raw == null || raw.trim().length() == 0) { return out; }
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("name", "");
                String url = o.optString("url", "");
                if (url.length() > 0) { out.add(new Source(name, url)); }
            }
        } catch (Throwable ignored) { }
        return out;
    }

    /** 保存源列表 */
    public static void saveSources(Context c, boolean isVod, List<Source> sources) {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < sources.size(); i++) {
            JSONObject o = new JSONObject();
            try {
                o.put("name", sources.get(i).name);
                o.put("url", sources.get(i).url);
            } catch (Throwable ignored) { }
            arr.put(o);
        }
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit()
                .putString(isVod ? KEY_VOD : KEY_LIVE, arr.toString())
                .commit();
    }

    /** 获取当前活跃源的 URL */
    public static String getActiveUrl(Context c, boolean isVod) {
        List<Source> sources = getSources(c, isVod);
        int active = getActiveIndex(c, isVod);
        if (active >= 0 && active < sources.size()) {
            return sources.get(active).url;
        }
        // 兼容：只有一个源但活跃索引未设，自动用第一个
        if (sources.size() >= 1) { return sources.get(0).url; }
        return "";
    }

    /** 获取当前活跃源索引，无则为 -1 */
    public static int getActiveIndex(Context c, boolean isVod) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getInt(isVod ? KEY_VOD_ACTIVE : KEY_LIVE_ACTIVE, -1);
    }

    /** 设置当前活跃源索引 */
    public static void setActiveIndex(Context c, boolean isVod, int index) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit()
                .putInt(isVod ? KEY_VOD_ACTIVE : KEY_LIVE_ACTIVE, index)
                .commit();
    }

    /** 读直播默认频道名（打开直播直接起播它），没配返回空串 */
    public static String getLiveDefault(Context c) {
        String v = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_LIVE_DEFAULT, "");
        return v == null ? "" : v.trim();
    }

    /** 设置直播默认频道名（留空表示不直出，退回频道列表） */
    public static void setLiveDefault(Context c, String name) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LIVE_DEFAULT, name == null ? "" : name.trim())
                .commit();
    }

    /**
     * 从旧版单源存储迁移到多源。
     * 如果 vod_api / live_api 有值且多源列表为空，转为多源列表的第一个源。
     * 应在 Activity 启动时调用一次，保证老用户无缝升级。
     */
    public static void migrateFromLegacy(Context c) {
        android.content.SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);

        String legacyVod = sp.getString("vod_api", "");
        String vodRaw = sp.getString(KEY_VOD, "");
        if (legacyVod.length() > 0 && vodRaw.length() == 0) {
            JSONArray arr = new JSONArray();
            JSONObject o = new JSONObject();
            try {
                o.put("name", "默认源");
                o.put("url", legacyVod);
                arr.put(o);
            } catch (Throwable ignored) { }
            sp.edit()
                    .putString(KEY_VOD, arr.toString())
                    .putInt(KEY_VOD_ACTIVE, 0)
                    .remove("vod_api")
                    .commit();
            CLog.i("source: migrated legacy vod_api");
        }

        String legacyLive = sp.getString("live_api", "");
        String liveRaw = sp.getString(KEY_LIVE, "");
        if (legacyLive.length() > 0 && liveRaw.length() == 0) {
            JSONArray arr = new JSONArray();
            JSONObject o = new JSONObject();
            try {
                o.put("name", "默认源");
                o.put("url", legacyLive);
                arr.put(o);
            } catch (Throwable ignored) { }
            sp.edit()
                    .putString(KEY_LIVE, arr.toString())
                    .putInt(KEY_LIVE_ACTIVE, 0)
                    .remove("live_api")
                    .commit();
            CLog.i("source: migrated legacy live_api");
        }
    }
}
