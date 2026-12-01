package com.c.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 点播第一层：分类宫格。
 * 以前是一个 ListView 塞三层、靠 up() 回退，进去就出不来。
 * 现在按影视仓的结构拆开：分类 → 列表 → 详情选集 → 播放。
 */
public class VodHomeActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LangManager.wrap(base));
    }

    private GridView grid;
    private TextView tvState;
    private final List<SourceApi.Cat> cats = new ArrayList<SourceApi.Cat>();
    private CatAdapter adapter;
    private String base;
    /** 加载序号：每次 load() 自增，回调里只认最新的那次，避免切源时旧请求晚到跳到过期分类 */
    private int loadSeq = 0;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_vod_home);
        // 老用户从单源迁移到多源
        SourceStore.migrateFromLegacy(this);
        Screen.apply(this);
        findViewById(android.R.id.content).setBackgroundColor(ThemeManager.current(this).bgTop);
        base = SourceStore.getActiveUrl(this, true);
        grid = (GridView) findViewById(R.id.gridCats);
        tvState = (TextView) findViewById(R.id.tvVodState);
        adapter = new CatAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { open(pos); }
        });
        android.widget.Button btnSource = (android.widget.Button) findViewById(R.id.btnVodSource);
        try { ThemeManager.styleButton(btnSource, ThemeManager.current(this)); } catch (Throwable ignored) { }
        btnSource.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSourceSettings(); }
        });
        android.widget.Button btnSearch = (android.widget.Button) findViewById(R.id.btnVodSearch);
        try { ThemeManager.styleButton(btnSearch, ThemeManager.current(this)); } catch (Throwable ignored) { }
        btnSearch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSearch(); }
        });
        load();
        autoPromptIfEmpty();
    }

    private void load() {
        if (base == null || base.trim().length() == 0) {
            tvState.setVisibility(View.VISIBLE);
            tvState.setText(R.string.vodpg_no_source);
            CLog.i("plugin: home skipped, no source");
            return;
        }
        tvState.setVisibility(View.VISIBLE);
        tvState.setText(R.string.vodpg_loading);
        final int seq = ++loadSeq;
        VodAsync.go(this, new VodAsync.Job<List<SourceApi.Cat>>() {
            @Override public List<SourceApi.Cat> run() throws Exception { return SourceApi.categories(base); }
        }, new VodAsync.Done<List<SourceApi.Cat>>() {
            @Override public void ok(List<SourceApi.Cat> v) {
                if (seq != loadSeq) { return; } // 过期回调，丢弃
                cats.clear();
                if (v != null) { cats.addAll(v); }
                adapter.notifyDataSetChanged();
                if (cats.isEmpty()) {
                    tvState.setVisibility(View.VISIBLE);
                    tvState.setText(R.string.vodpg_empty);
                } else {
                    tvState.setVisibility(View.GONE);
                    // 直出：加载完分类后直接跳第一个分类的影片列表，不留在宫格
                    openDirect(0);
                }
                CLog.i("plugin: home ok cats=" + cats.size());
            }
            @Override public void fail(String reason) {
                if (seq != loadSeq) { return; }
                tvState.setVisibility(View.VISIBLE);
                tvState.setText(getString(R.string.vodpg_failed, reason));
                CLog.e("plugin: home failed " + reason);
            }
        });
    }

    /** 带全部分类进列表页：直出模式下列表页可随时切分类 */
    private void putAllCats(Intent i) {
        if (cats.size() > 1) {
            StringBuilder sb = new StringBuilder();
            StringBuilder nb = new StringBuilder();
            for (int k = 0; k < cats.size(); k++) {
                if (k > 0) { sb.append('|'); nb.append('|'); }
                sb.append(cats.get(k).id);
                nb.append(cats.get(k).name);
            }
            i.putExtra(VodListActivity.EXTRA_TIDS, sb.toString());
            i.putExtra(VodListActivity.EXTRA_TID_NAMES, nb.toString());
        }
    }

    private void open(int pos) {
        SourceApi.Cat c = cats.get(pos);
        Intent i = new Intent(this, VodListActivity.class);
        i.putExtra(VodListActivity.EXTRA_BASE, base);
        i.putExtra(VodListActivity.EXTRA_TID, c.id);
        i.putExtra(VodListActivity.EXTRA_TITLE, c.name);
        putAllCats(i);
        startActivity(i);
    }

    /** 直出：加载完自动进第一个分类的影片列表 */
    private void openDirect(int pos) {
        open(pos);
    }

    /**
     * 多源管理：列出所有源，可添加、删除、切换当前源。
     * 点击某个源即切换为当前源并重新加载。
     */
    private void openSourceSettings() {
        final List<SourceStore.Source> sources = SourceStore.getSources(this, true);
        final int active = SourceStore.getActiveIndex(this, true);

        // 对话框内布局：ListView + 添加按钮
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 20, 24, 20);

        final ListView list = new ListView(this);
        final ArrayAdapter<String> adapter = new ArrayAdapter<String>(this,
                android.R.layout.simple_list_item_1, new ArrayList<String>());
        list.setAdapter(adapter);

        final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        list.setLayoutParams(lp);
        root.addView(list);

        android.widget.Button addBtn = new android.widget.Button(this);
        addBtn.setText(R.string.source_add);
        try { ThemeManager.styleButton(addBtn, ThemeManager.current(this)); } catch (Throwable ignored) { }
        root.addView(addBtn);

        android.widget.Button closeBtn = new android.widget.Button(this);
        closeBtn.setText(R.string.source_close);
        try { ThemeManager.styleButton(closeBtn, ThemeManager.current(this)); } catch (Throwable ignored) { }
        root.addView(closeBtn);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.source_manager_title)
                .setView(root)
                .create();

        final Runnable refreshList = new Runnable() {
            @Override public void run() {
                adapter.clear();
                int cur = SourceStore.getActiveIndex(VodHomeActivity.this, true);
                for (int i = 0; i < sources.size(); i++) {
                    String label = sources.get(i).name
                            + "  \n" + sources.get(i).url;
                    if (i == cur) { label += "\n[当前]"; }
                    adapter.add(label);
                }
            }
        };
        refreshList.run();

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                SourceStore.Source s = sources.get(pos);
                SourceStore.setActiveIndex(VodHomeActivity.this, true, pos);
                base = s.url;
                CLog.i("plugin: source switched to " + s.name);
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
                        // 如果删的是当前源，把索引重置
                        int cur = SourceStore.getActiveIndex(VodHomeActivity.this, true);
                        if (cur == pos) {
                            SourceStore.setActiveIndex(VodHomeActivity.this, true, -1);
                            base = sources.isEmpty() ? "" : sources.get(0).url;
                            if (!sources.isEmpty()) { SourceStore.setActiveIndex(VodHomeActivity.this, true, 0); }
                        } else if (cur > pos) {
                            SourceStore.setActiveIndex(VodHomeActivity.this, true, cur - 1);
                        }
                        SourceStore.saveSources(VodHomeActivity.this, true, sources);
                        refreshList.run();
                        CLog.i("plugin: source deleted " + s.name);
                        if (dialog.isShowing()) {
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                                    .setEnabled(true);
                        }
                    }
                };
                new AlertDialog.Builder(VodHomeActivity.this)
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
                final EditText nameEt = new EditText(VodHomeActivity.this);
                nameEt.setHint(R.string.source_name_hint);
                nameEt.setSingleLine(true);
                final EditText urlEt = new EditText(VodHomeActivity.this);
                urlEt.setHint(R.string.vodpg_api_hint);
                urlEt.setSingleLine(true);
                LinearLayout form = new LinearLayout(VodHomeActivity.this);
                form.setOrientation(LinearLayout.VERTICAL);
                form.setPadding(24, 10, 24, 10);
                form.addView(nameEt);
                form.addView(urlEt);
                new AlertDialog.Builder(VodHomeActivity.this)
                        .setTitle(R.string.source_add_title)
                        .setView(form)
                        .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                String name = nameEt.getText().toString().trim();
                                String url = urlEt.getText().toString().trim();
                                if (url.length() == 0) { return; }
                                if (name.length() == 0) { name = "源" + (sources.size() + 1); }
                                sources.add(new SourceStore.Source(name, url));
                                SourceStore.saveSources(VodHomeActivity.this, true, sources);
                                // 新加的源设为当前
                                SourceStore.setActiveIndex(VodHomeActivity.this, true, sources.size() - 1);
                                base = url;
                                CLog.i("plugin: source added " + name);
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
                // 若当前源未设置但列表有，自动取第一个
                int cur = SourceStore.getActiveIndex(VodHomeActivity.this, true);
                if (cur < 0 && !sources.isEmpty()) {
                    SourceStore.setActiveIndex(VodHomeActivity.this, true, 0);
                    base = sources.get(0).url;
                    load();
                }
            }
        });

        dialog.show();
    }

    private void openSearch() {
        final EditText et = new EditText(this);
        et.setHint(R.string.vodpg_search_hint);
        new AlertDialog.Builder(this)
                .setTitle(R.string.vodpg_search)
                .setView(et)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String k = et.getText().toString().trim();
                        if (k.length() == 0) { return; }
                        Intent i = new Intent(VodHomeActivity.this, VodListActivity.class);
                        i.putExtra(VodListActivity.EXTRA_BASE, base);
                        i.putExtra(VodListActivity.EXTRA_KEY, k);
                        i.putExtra(VodListActivity.EXTRA_TITLE, k);
                        startActivity(i);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private final class CatAdapter extends BaseAdapter {
        @Override public int getCount() { return cats.size(); }
        @Override public Object getItem(int p) { return cats.get(p); }
        @Override public long getItemId(int p) { return p; }
        @Override public View getView(int pos, View cv, ViewGroup parent) {
            View v = cv;
            if (v == null) { v = LayoutInflater.from(VodHomeActivity.this).inflate(R.layout.item_vod_cat, parent, false); }
            ((TextView) v).setText(cats.get(pos).name);
            return v;
        }
    }

    /** 第一次进来还没填接口：直接把输入框弹出来，省得用户对着空白页不知道点哪 */
    private void autoPromptIfEmpty() {
        if (base != null && base.trim().length() > 0) { return; }
        View root = findViewById(android.R.id.content);
        if (root == null) { return; }
        root.post(new Runnable() {
            @Override public void run() {
                View b = findViewById(R.id.btnVodSource);
                if (b != null) { b.requestFocus(); b.performClick(); }
            }
        });
    }
}
