package com.c.launcher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 直播第一层：分组宫格 */
public class LiveHomeActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LangManager.wrap(base));
    }

    private GridView grid;
    private TextView tvState;
    private final List<LiveApi.Group> groups = new ArrayList<LiveApi.Group>();
    private GroupAdapter adapter;
    private String url;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_live_home);
        // 老用户从单源迁移到多源
        SourceStore.migrateFromLegacy(this);
        wireApiButton();
        Screen.apply(this);
        findViewById(android.R.id.content).setBackgroundColor(ThemeManager.current(this).bgTop);
        url = SourceStore.getActiveUrl(this, false);
        grid = (GridView) findViewById(R.id.gridLive);
        tvState = (TextView) findViewById(R.id.tvLiveState);
        adapter = new GroupAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                Intent i = new Intent(LiveHomeActivity.this, LiveListActivity.class);
                i.putExtra(LiveListActivity.EXTRA_INDEX, pos);
                i.putExtra(LiveListActivity.EXTRA_TITLE, groups.get(pos).name);
                startActivity(i);
            }
        });
        load();
    }

    private void load() {
        if (url == null || url.trim().length() == 0) {
            // 直播不能内置源：没配源就显示空状态提示，引导用户填源地址
            groups.clear();
            LiveApi.CACHE.clear();
            adapter.notifyDataSetChanged();
            tvState.setVisibility(View.VISIBLE);
            tvState.setText(R.string.livepg_no_source);
            CLog.i("live: no source configured");
            return;
        }
        tvState.setVisibility(View.VISIBLE);
        tvState.setText(R.string.livepg_loading);
        VodAsync.go(this, new VodAsync.Job<List<LiveApi.Group>>() {
            @Override public List<LiveApi.Group> run() throws Exception {
                // 一个框里可以填多个源地址（换行或 | 分隔），全部抓下来合并
                String[] srcs = url.split("[\\r\\n|]+");
                List<LiveApi.Group> merged = new ArrayList<LiveApi.Group>();
                String lastErr = null;
                int ok = 0;
                for (int i = 0; i < srcs.length; i++) {
                    String s = srcs[i].trim();
                    if (s.length() == 0) { continue; }
                    try {
                        List<LiveApi.Group> g = LiveApi.parse(LiveApi.fetch(s));
                        for (int j = 0; j < g.size(); j++) { merged.add(g.get(j)); }
                        ok++;
                    } catch (Throwable t) {
                        lastErr = t.getClass().getSimpleName() + ": " + t.getMessage();
                        CLog.e("live: source " + i + " failed " + lastErr);
                    }
                }
                if (ok == 0 && lastErr != null) { throw new Exception(lastErr); }
                CLog.i("live: sources ok=" + ok + "/" + srcs.length);
                return merged;
            }
        }, new VodAsync.Done<List<LiveApi.Group>>() {
            @Override public void ok(List<LiveApi.Group> v) {
                groups.clear();
                LiveApi.CACHE.clear();
                if (v != null) { groups.addAll(v); LiveApi.CACHE.addAll(v); }
                adapter.notifyDataSetChanged();
                if (groups.isEmpty()) {
                    tvState.setVisibility(View.VISIBLE);
                    tvState.setText(R.string.livepg_empty);
                } else {
                    tvState.setVisibility(View.GONE);
                    // 直出：配了默认频道且源里能匹配到，直接起播
                    tryPlayDefault();
                }
                int ch = 0;
                for (int i = 0; i < groups.size(); i++) { ch += groups.get(i).channels.size(); }
                CLog.i("live: groups=" + groups.size() + " channels=" + ch);
            }
            @Override public void fail(String reason) {
                tvState.setVisibility(View.VISIBLE);
                tvState.setText(getString(R.string.livepg_failed, reason));
                CLog.e("live: load failed " + reason);
            }
        });
    }

    /**
     * 直出默认频道：用户配了默认频道名，且源里能匹配到，就直接起播播放器。
     * 匹配不到就保持频道列表，让用户手选。播放器返回后列表仍在。
     */
    private void tryPlayDefault() {
        String def = SourceStore.getLiveDefault(this);
        if (def == null || def.length() == 0) { return; }
        LiveApi.Channel c = LiveApi.findChannel(def);
        if (c == null) {
            CLog.i("live: default '" + def + "' not found, show list");
            return;
        }
        String[] alts = LiveApi.urlsFor(c.name, c.url);
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra(PlayerActivity.EXTRA_URL, c.url);
        i.putExtra(PlayerActivity.EXTRA_NAME, c.name);
        i.putExtra(PlayerActivity.EXTRA_LIVE, true);
        i.putExtra(PlayerActivity.EXTRA_KIND, "live");
        if (alts.length > 0) { i.putExtra(PlayerActivity.EXTRA_ALT, alts); }
        startActivity(i);
        CLog.i("live: auto-play default '" + c.name + "'");
    }

    private final class GroupAdapter extends BaseAdapter {
        @Override public int getCount() { return groups.size(); }
        @Override public Object getItem(int p) { return groups.get(p); }
        @Override public long getItemId(int p) { return p; }
        @Override public View getView(int pos, View cv, ViewGroup parent) {
            View v = cv;
            if (v == null) { v = LayoutInflater.from(LiveHomeActivity.this).inflate(R.layout.item_vod_cat, parent, false); }
            LiveApi.Group g = groups.get(pos);
            ((TextView) v).setText(g.name + " (" + g.channels.size() + ")");
            return v;
        }
    }

    /**
     * 多源管理：列出所有直播源，可添加、删除、切换当前源。
     * 点击某个源即切换为当前源并重新加载。
     */
    private void wireApiButton() {
        android.widget.Button b = (android.widget.Button) findViewById(R.id.btnLiveApi);
        if (b == null) { return; }
        try { ThemeManager.styleButton(b, ThemeManager.current(this)); } catch (Throwable ignored) { }
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final List<SourceStore.Source> sources = SourceStore.getSources(LiveHomeActivity.this, false);
                final int active = SourceStore.getActiveIndex(LiveHomeActivity.this, false);

                LinearLayout root = new LinearLayout(LiveHomeActivity.this);
                root.setOrientation(LinearLayout.VERTICAL);
                root.setPadding(24, 20, 24, 20);

                final ListView list = new ListView(LiveHomeActivity.this);
                final ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                        LiveHomeActivity.this, android.R.layout.simple_list_item_1, new ArrayList<String>());
                list.setAdapter(adapter);

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
                list.setLayoutParams(lp);
                root.addView(list);

                android.widget.Button addBtn = new android.widget.Button(LiveHomeActivity.this);
                addBtn.setText(R.string.source_add);
                try { ThemeManager.styleButton(addBtn, ThemeManager.current(LiveHomeActivity.this)); } catch (Throwable ignored) { }
                root.addView(addBtn);

                android.widget.Button closeBtn = new android.widget.Button(LiveHomeActivity.this);
                closeBtn.setText(R.string.source_close);
                try { ThemeManager.styleButton(closeBtn, ThemeManager.current(LiveHomeActivity.this)); } catch (Throwable ignored) { }
                root.addView(closeBtn);

                android.widget.Button defBtn = new android.widget.Button(LiveHomeActivity.this);
                defBtn.setText(R.string.live_default_channel);
                try { ThemeManager.styleButton(defBtn, ThemeManager.current(LiveHomeActivity.this)); } catch (Throwable ignored) { }
                root.addView(defBtn);

                final android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(LiveHomeActivity.this)
                        .setTitle(R.string.source_manager_title)
                        .setView(root)
                        .create();

                final Runnable refreshList = new Runnable() {
                    @Override public void run() {
                        adapter.clear();
                        int cur = SourceStore.getActiveIndex(LiveHomeActivity.this, false);
                        for (int i = 0; i < sources.size(); i++) {
                            String label = sources.get(i).name + "  \n" + sources.get(i).url;
                            if (i == cur) { label += "\n[当前]"; }
                            adapter.add(label);
                        }
                    }
                };
                refreshList.run();

                list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                    @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                        SourceStore.Source s = sources.get(pos);
                        SourceStore.setActiveIndex(LiveHomeActivity.this, false, pos);
                        url = s.url;
                        CLog.i("live: source switched to " + s.name);
                        dialog.dismiss();
                        load();
                    }
                });

                list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
                    @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                        SourceStore.Source s = sources.get(pos);
                        android.content.DialogInterface.OnClickListener del = new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) {
                                sources.remove(pos);
                                int cur = SourceStore.getActiveIndex(LiveHomeActivity.this, false);
                                if (cur == pos) {
                                    SourceStore.setActiveIndex(LiveHomeActivity.this, false, -1);
                                    url = sources.isEmpty() ? "" : sources.get(0).url;
                                    if (!sources.isEmpty()) { SourceStore.setActiveIndex(LiveHomeActivity.this, false, 0); }
                                } else if (cur > pos) {
                                    SourceStore.setActiveIndex(LiveHomeActivity.this, false, cur - 1);
                                }
                                SourceStore.saveSources(LiveHomeActivity.this, false, sources);
                                refreshList.run();
                                CLog.i("live: source deleted " + s.name);
                            }
                        };
                        new android.app.AlertDialog.Builder(LiveHomeActivity.this)
                                .setTitle(R.string.source_delete_title)
                                .setMessage(getString(R.string.source_delete_msg, s.name))
                                .setPositiveButton(R.string.source_delete_yes, del)
                                .setNegativeButton(android.R.string.cancel, null)
                                .show();
                        return true;
                    }
                });

                addBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        final android.widget.EditText nameEt = new android.widget.EditText(LiveHomeActivity.this);
                        nameEt.setHint(R.string.source_name_hint);
                        nameEt.setSingleLine(true);
                        final android.widget.EditText urlEt = new android.widget.EditText(LiveHomeActivity.this);
                        urlEt.setHint(R.string.livepg_api_hint);
                        urlEt.setSingleLine(true);
                        LinearLayout form = new LinearLayout(LiveHomeActivity.this);
                        form.setOrientation(LinearLayout.VERTICAL);
                        form.setPadding(24, 10, 24, 10);
                        form.addView(nameEt);
                        form.addView(urlEt);
                        new android.app.AlertDialog.Builder(LiveHomeActivity.this)
                                .setTitle(R.string.source_add_title)
                                .setView(form)
                                .setPositiveButton(android.R.string.ok, new android.content.DialogInterface.OnClickListener() {
                                    @Override public void onClick(android.content.DialogInterface d, int w) {
                                        String name = nameEt.getText().toString().trim();
                                        String u = urlEt.getText().toString().trim();
                                        if (u.length() == 0) { return; }
                                        if (name.length() == 0) { name = "源" + (sources.size() + 1); }
                                        sources.add(new SourceStore.Source(name, u));
                                        SourceStore.saveSources(LiveHomeActivity.this, false, sources);
                                        SourceStore.setActiveIndex(LiveHomeActivity.this, false, sources.size() - 1);
                                        url = u;
                                        CLog.i("live: source added " + name);
                                        refreshList.run();
                                        load();
                                    }
                                })
                                .setNegativeButton(android.R.string.cancel, null)
                                .show();
                    }
                });

                closeBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        dialog.dismiss();
                        int cur = SourceStore.getActiveIndex(LiveHomeActivity.this, false);
                        if (cur < 0 && !sources.isEmpty()) {
                            SourceStore.setActiveIndex(LiveHomeActivity.this, false, 0);
                            url = sources.get(0).url;
                            load();
                        }
                    }
                });

                defBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        final android.widget.EditText et = new android.widget.EditText(LiveHomeActivity.this);
                        et.setHint(R.string.live_default_channel_hint);
                        et.setSingleLine(true);
                        String curDef = SourceStore.getLiveDefault(LiveHomeActivity.this);
                        et.setText(curDef.length() == 0 ? "CCTV-1" : curDef);
                        new android.app.AlertDialog.Builder(LiveHomeActivity.this)
                                .setTitle(R.string.live_default_channel)
                                .setView(et)
                                .setPositiveButton(android.R.string.ok, new android.content.DialogInterface.OnClickListener() {
                                    @Override public void onClick(android.content.DialogInterface d, int w) {
                                        String val = et.getText().toString().trim();
                                        SourceStore.setLiveDefault(LiveHomeActivity.this, val);
                                        CLog.i("live: default channel set to '" + val + "'");
                                    }
                                })
                                .setNegativeButton(android.R.string.cancel, null)
                                .show();
                    }
                });

                dialog.show();
            }
        });
    }

    /** 直播页同理：没源就直接弹出来 */
    private void autoPromptLive() {
        String cur = getSharedPreferences("cdesk_core", MODE_PRIVATE).getString("live_api", "");
        if (cur != null && cur.trim().length() > 0) { return; }
        View root = findViewById(android.R.id.content);
        if (root == null) { return; }
        root.post(new Runnable() {
            @Override public void run() {
                View b = findViewById(R.id.btnLiveApi);
                if (b != null) { b.requestFocus(); b.performClick(); }
            }
        });
    }
}
