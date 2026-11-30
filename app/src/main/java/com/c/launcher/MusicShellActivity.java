package com.c.launcher;

import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

/**
 * 音乐壳：导入用户自己的音频列表（M3U / TXT / JSON），点条目播放。
 *
 * 播放内核统一走 MusicKernel（ExoPlayer），与音乐首页、影视/直播的
 * PlayerActivity 内核一致；API < 21 的老车机由 MusicKernel 内部回退原生。
 * UI 上保留音乐专属的底部控制条（上一首 / 播放暂停 / 下一首）。
 */
public class MusicShellActivity extends BaseShellActivity
        implements MusicKernel.Listener, MusicKernel.ModeListener {

    private LinearLayout controlBar;
    private TextView tvNow;
    private Button btnMode;
    private int current = -1;

    @Override protected String prefKey() { return "music_src"; }

    @Override protected String targetKind() { return "music"; }

    @Override protected int titleRes() { return R.string.music_title; }

    @Override protected int emptyTitleRes() { return R.string.music_empty_title; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CLog.i("MusicShellActivity onCreate");
        buildControls();
        MusicKernel k = MusicKernel.get(this);
        k.addListener(this);
        k.addModeListener(this);
        syncNow();
    }

    /** 底部控制条：上一首 / 播放暂停 / 下一首 */
    private void buildControls() {
        LinearLayout root = (LinearLayout) findViewById(R.id.rootShell);
        ThemeManager.Palette p = ThemeManager.current(this);

        controlBar = new LinearLayout(this);
        controlBar.setOrientation(LinearLayout.HORIZONTAL);
        controlBar.setGravity(Gravity.CENTER_VERTICAL);
        controlBar.setPadding(0, dp(10), 0, 0);

        tvNow = new TextView(this);
        tvNow.setText(R.string.music_none);
        tvNow.setTextSize(13f);
        tvNow.setTextColor(p.dim);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        controlBar.addView(tvNow, tlp);

        Button prev = mkButton("⏮");
        Button pp = mkButton("⏯");
        Button next = mkButton("⏭");
        controlBar.addView(prev);
        controlBar.addView(pp);
        controlBar.addView(next);

        btnMode = mkButton(getString(R.string.play_mode_loop));
        btnMode.setTextSize(13f);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(112), dp(46));
        mlp.leftMargin = dp(8);
        btnMode.setLayoutParams(mlp);
        controlBar.addView(btnMode);

        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { step(-1); }
        });
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { step(1); }
        });
        pp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                MusicKernel.get(MusicShellActivity.this).toggle();
            }
        });
        btnMode.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                MusicKernel.get(MusicShellActivity.this).cyclePlayMode();
            }
        });

        // 插到列表下面
        root.addView(controlBar);
    }

    private Button mkButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(18f);
        ThemeManager.styleButton(b, ThemeManager.current(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(64), dp(46));
        lp.leftMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    @Override
    protected void onItemSelected(PlaylistParser.Item it) {
        play(it);
    }

    private void play(PlaylistParser.Item it) {
        current = items.indexOf(it);
        syncQueue();
        MusicKernel.get(this).play(it.url, it.name, false);
        History.push(this, it.name, it.url, "music", 0);
        syncNow();
    }

    private void syncQueue() {
        ArrayList<String> u = new ArrayList<String>();
        ArrayList<String> t = new ArrayList<String>();
        for (PlaylistParser.Item x : items) {
            if (x.url == null) continue;
            u.add(x.url);
            t.add(x.name == null ? "" : x.name);
        }
        MusicKernel.get(this).setQueue(u, t);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (MediaControl.handle(this, keyCode)) return true;
        return super.onKeyDown(keyCode, event);
    }

    /** 上/下一首：由内核按当前播放模式决定目标曲目 */
    private void step(int dir) {
        MusicKernel k = MusicKernel.get(this);
        if (dir > 0) k.playNext(); else k.playPrev();
        syncCurrentFromKernel();
    }

    private void syncCurrentFromKernel() {
        String u = MusicKernel.get(this).url();
        for (int i = 0; i < items.size(); i++) {
            PlaylistParser.Item it = items.get(i);
            if (it.url != null && it.url.equals(u)) { current = i; return; }
        }
    }

    /** 同步当前曲名到控制条 */
    private void syncNow() {
        syncCurrentFromKernel();
        if (tvNow == null) return;
        String t = MusicKernel.get(this).title();
        if (t.length() == 0) {
            tvNow.setText(R.string.music_none);
        } else {
            tvNow.setText(t);
        }
    }

    @Override
    public void onStateChanged(boolean playing, String title, String url, boolean live) {
        syncNow();
    }

    @Override
    public void onModeChanged(int mode) {
        if (btnMode == null || isFinishing()) return;
        btnMode.setText(getString(R.string.play_mode_full,
                getString(MusicKernel.modeLabelRes(mode))));
    }

    @Override
    protected void onPause() {
        super.onPause();
        // 进后台就暂停，避免车上切走后一直响
        MusicKernel.get(this).pause();
    }

    @Override
    protected void onDestroy() {
        MusicKernel k = MusicKernel.get(this);
        k.removeListener(this);
        k.removeModeListener(this);
        super.onDestroy();
    }
}
