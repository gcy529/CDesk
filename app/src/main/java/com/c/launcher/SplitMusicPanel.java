package com.c.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * 分屏桌面的音乐面板：镜像并控制「系统当前播放的音乐」。
 *
 * <h3>为什么不做内嵌播放器</h3>
 * CDesk 轻享版的定位是桌面，不是播放器。自带歌单意味着要维护曲库、扫描存储、
 * 处理各平台音源，最后变成一个体量翻倍的 App。<br/>
 * 改用 {@link MediaSessionManager}：只要用户装了 QQ 音乐 / 网易云 / 本地播放器，
 * 桌面就能拿到歌名、封面、进度，并直接下发 上一首 / 播放暂停 / 下一首。
 * 歌照旧由各自 App 播放，桌面只做「看得见 + 摸得到」。
 *
 * <h3>权限</h3>
 * <b>不需要</b> {@code MEDIA_CONTENT_CONTROL}（那是系统签名权限）。
 * {@link MediaSessionManager#getActiveSessions} 只对「通知监听器」或系统应用开放，
 * 普通 App 调用会抛 SecurityException。<br/>
 * 因此这里用 <b>API 21+ 的 {@code getActiveSessions} + 降级</b>：
 *   - 拿得到就驱动真实会话；
 *   - 拿不到（多数非系统桌面）就退化为「显示上一次读到的信息 + 点击拉起音乐 App」，
 *     绝不因为权限失败而让桌面卡死或崩溃。
 * Android 4.1（API 16）没有 MediaSession，整块面板自动走降级。
 */
public class SplitMusicPanel {

    private final Context ctx;
    private final ImageView cover;
    private final TextView title;
    private final TextView artist;
    private final ProgressBar progress;
    private final ImageButton btnPlay;
    private final ImageButton btnPrev;
    private final ImageButton btnNext;
    private final ImageButton btnApp;

    private MediaController controller;
    private MediaController.Callback callback;

    public SplitMusicPanel(Context ctx, ImageView cover, TextView title, TextView artist,
                           ProgressBar progress, ImageButton btnPlay,
                           ImageButton btnPrev, ImageButton btnNext, ImageButton btnApp) {
        this.ctx = ctx;
        this.cover = cover;
        this.title = title;
        this.artist = artist;
        this.progress = progress;
        this.btnPlay = btnPlay;
        this.btnPrev = btnPrev;
        this.btnNext = btnNext;
        this.btnApp = btnApp;
    }

    public void setup() {
        // 三个键永远可用：没有会话时点击直接拉起音乐 App，不让用户点了没反应
        btnPrev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!prev()) openMusicApp();
            }
        });
        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!next()) openMusicApp();
            }
        });
        btnPlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!toggle()) openMusicApp();
            }
        });
        btnApp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openMusicApp(); }
        });

        bindActiveSession();
        renderIdle();
    }

    /**
     * 绑定系统当前活跃的媒体会话。
     * API 21+ 才存在，且非系统应用直接调用会因缺少 MEDIA_CONTENT_CONTROL 抛异常，
     * 因此整体包在 try/catch 里：失败就等于「没绑定」，面板走降级显示。
     */
    private void bindActiveSession() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return;
        try {
            MediaSessionManager msm =
                    (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            if (msm == null) return;
            List<MediaController> list = msm.getActiveSessions(null);
            if (list == null || list.isEmpty()) return;

            MediaController c = list.get(0);
            if (c == null) return;
            controller = c;

            callback = new MediaController.Callback() {
                @Override public void onMetadataChanged(MediaMetadata md) { render(); }
                @Override public void onPlaybackStateChanged(PlaybackState st) { render(); }
                @Override public void onSessionDestroyed() {
                    controller = null;
                    renderIdle();
                }
            };
            c.registerCallback(callback);
            render();
        } catch (Throwable t) {
            // SecurityException 是常态（非系统应用），静默降级
            CLog.i("SplitMusicPanel: no media session access (" + t.getClass().getSimpleName() + ")");
            controller = null;
        }
    }

    /** 按当前控制器状态刷新界面 */
    private void render() {
        if (controller == null) { renderIdle(); return; }
        try {
            MediaMetadata md = controller.getMetadata();
            if (md != null) {
                CharSequence t = md.getText(MediaMetadata.METADATA_KEY_TITLE);
                CharSequence a = md.getText(MediaMetadata.METADATA_KEY_ARTIST);
                title.setText(t == null || t.length() == 0
                        ? ctx.getString(R.string.split_no_track) : t);
                // 没有歌手信息时退回专辑名，避免第二行空着
                if (a == null || a.length() == 0) {
                    a = md.getText(MediaMetadata.METADATA_KEY_ALBUM);
                }
                artist.setText(a == null ? "" : a);

                Bitmap art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
                if (art != null) cover.setImageBitmap(art);
                else cover.setImageDrawable(null);
            }

            PlaybackState st = controller.getPlaybackState();
            if (st != null) {
                boolean playing = st.getState() == PlaybackState.STATE_PLAYING;
                btnPlay.setImageResource(playing
                        ? android.R.drawable.ic_media_pause
                        : android.R.drawable.ic_media_play);

                long pos = st.getPosition();
                long dur = 0;
                if (md != null) dur = md.getLong(MediaMetadata.METADATA_KEY_DURATION);
                if (dur > 0) {
                    progress.setMax(1000);
                    progress.setProgress((int) (pos * 1000 / dur));
                } else {
                    progress.setProgress(0);
                }
            }
        } catch (Throwable t) {
            renderIdle();
        }
    }

    /** 无会话：占位文案 + 播放键显示为 ▶，点击会拉起音乐 App */
    private void renderIdle() {
        try {
            title.setText(R.string.split_no_track);
            artist.setText(R.string.split_no_track_hint);
            cover.setImageDrawable(null);
            progress.setProgress(0);
            btnPlay.setImageResource(android.R.drawable.ic_media_play);
        } catch (Throwable ignored) { }
    }

    private boolean prev() {
        if (controller == null) return false;
        try {
            controller.getTransportControls().skipToPrevious();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean next() {
        if (controller == null) return false;
        try {
            controller.getTransportControls().skipToNext();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean toggle() {
        if (controller == null) return false;
        try {
            PlaybackState st = controller.getPlaybackState();
            boolean playing = st != null && st.getState() == PlaybackState.STATE_PLAYING;
            MediaController.TransportControls tc = controller.getTransportControls();
            if (playing) tc.pause(); else tc.play();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 拉起已安装的音乐 App；QQ 音乐 → 网易云 → 系统选择器 */
    private void openMusicApp() {
        if (Launch.app(ctx, "com.tencent.qqmusic")) return;
        if (Launch.app(ctx, "com.netease.cloudmusic")) return;
        if (Launch.app(ctx, "com.kugou.android")) return;
        if (Launch.app(ctx, "cn.kuwo.player")) return;
        // 都没装：给系统「打开音频」的选择器，让用户自己挑
        if (Launch.audioPicker(ctx)) return;
        Toast.makeText(ctx, R.string.music_not_installed, Toast.LENGTH_SHORT).show();
    }

    public void destroy() {
        if (controller != null && callback != null) {
            try { controller.unregisterCallback(callback); } catch (Throwable ignored) { }
        }
        controller = null;
        callback = null;
    }
}
