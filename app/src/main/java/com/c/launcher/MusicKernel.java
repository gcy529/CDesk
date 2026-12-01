package com.c.launcher;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.PlaybackException;

/**
 * 常驻播放内核：把 ExoPlayer 从 PlayerActivity 解耦，让主页迷你播放条也能驱动。
 *
 * 用法：
 *   MusicKernel.play(context, url, title, live)  -- 启动/切歌
 *   MusicKernel.pause() / resume() / stop()       -- 控制
 *   MusicKernel.addListener(l)                    -- 状态变化回调
 *
 * 设计取舍：
 *   - 单例，进程级生命周期（车机开机不杀，切页不断）
 *   - 音乐类 URL（file:// 或本地路径）切页保持；直播切页保持；点播切走停
 *   - 不自己建 ExoPlayer 实例，PlayerActivity 把现成的 player 转交过来，
 *     避免重复 build 一份 ExoPlayer（车机内存吃紧）
 *   - 播放实现按 API 级别分支：API≥21 走 ExoPlayer，API<21 走 MediaPlayer
 *     软解兜底，与 PlayerFactory 策略一致，老车机不因缺少 ExoPlayer 而放不了歌
 */
public final class MusicKernel {

    public interface Listener {
        void onStateChanged(boolean playing, String title, String url, boolean live);
    }

    public interface ModeListener {
        void onModeChanged(int mode);
    }

    private static final String PREFS_MUSIC = "cdesk_music";
    private static final String KEY_MODE = "play_mode";
    private static final int MAX_ERROR_SKIP = 3;

    private static MusicKernel instance;

    private final Context ctx;
    private ExoPlayer player;
    private MediaPlayer legacyMp;
    private boolean legacyReady;
    private String url = "";
    private String title = "";
    private boolean live = false;
    private boolean paused = false;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final java.util.List<Listener> listeners = new java.util.ArrayList<Listener>();
    private final java.util.List<ModeListener> modeListeners = new java.util.ArrayList<ModeListener>();

    private final PlayQueue queue = new PlayQueue();
    private int errStreak = 0;
    private boolean skippingOnError = false;

    private final ExoPlayer.Listener playerListener = new ExoPlayer.Listener() {
        @Override public void onPlaybackStateChanged(int state) {
            if (state == ExoPlayer.STATE_ENDED) {
                ui.post(new Runnable() {
                    @Override public void run() { onPlaybackComplete(); }
                });
            }
        }
        @Override public void onPlayerError(PlaybackException e) {
            ui.post(new Runnable() {
                @Override public void run() { onPlaybackError(); }
            });
        }
    };

    private MusicKernel(Context c) {
        this.ctx = c.getApplicationContext();
        int saved = this.ctx.getSharedPreferences(PREFS_MUSIC, Context.MODE_PRIVATE)
                .getInt(KEY_MODE, PlayQueue.MODE_LOOP);
        queue.setMode(saved);
    }

    public static synchronized MusicKernel get(Context c) {
        if (instance == null) instance = new MusicKernel(c);
        return instance;
    }

    public void addListener(Listener l) { listeners.add(l); }
    public void removeListener(Listener l) { listeners.remove(l); }

    public synchronized void addModeListener(ModeListener l) {
        if (l == null || modeListeners.contains(l)) return;
        modeListeners.add(l);
        final int m = queue.mode();
        ui.post(new Runnable() {
            @Override public void run() {
                try { l.onModeChanged(m); } catch (Throwable ignored) { }
            }
        });
    }

    public synchronized void removeModeListener(ModeListener l) { modeListeners.remove(l); }

    public synchronized int playMode() { return queue.mode(); }

    public synchronized void setPlayMode(int mode) {
        queue.setMode(mode);
        ctx.getSharedPreferences(PREFS_MUSIC, Context.MODE_PRIVATE)
                .edit().putInt(KEY_MODE, queue.mode()).commit();
        notifyModeListeners();
    }

    public synchronized int cyclePlayMode() {
        setPlayMode(queue.nextMode());
        return queue.mode();
    }

    public static int modeLabelRes(int mode) {
        switch (mode) {
            case PlayQueue.MODE_SEQUENCE: return R.string.play_mode_sequence;
            case PlayQueue.MODE_SINGLE: return R.string.play_mode_single;
            case PlayQueue.MODE_SHUFFLE: return R.string.play_mode_shuffle;
            default: return R.string.play_mode_loop;
        }
    }

    public synchronized void onPlaybackComplete() {
        if (queue.size() == 0 || queue.index() < 0) return;
        int next = queue.autoNextIndex();
        if (next < 0) {
            pause();
            return;
        }
        playAt(next);
    }

    public synchronized void onPlaybackError() {
        if (queue.size() < 2 || queue.index() < 0) return;
        errStreak++;
        if (errStreak > MAX_ERROR_SKIP) {
            errStreak = 0;
            return;
        }
        int next = queue.nextIndex();
        if (next >= 0 && next != queue.index()) {
            skippingOnError = true;
            try { playAt(next); } finally { skippingOnError = false; }
        }
    }

    private void notifyModeListeners() {
        final int m = queue.mode();
        final java.util.List<ModeListener> copy = new java.util.ArrayList<ModeListener>(modeListeners);
        ui.post(new Runnable() {
            @Override public void run() {
                for (ModeListener l : copy) {
                    try { l.onModeChanged(m); } catch (Throwable ignored) { }
                }
            }
        });
    }

    /** 让 PlayerActivity 把现成 ExoPlayer 转交给内核（仅 API≥21 时会调用） */
    public synchronized void handoff(ExoPlayer p, String u, String t, boolean isLive) {
        if (p == null) return;
        if (player == p) return;
        releaseInternal();
        player = p;
        player.addListener(playerListener);
        url = u == null ? "" : u;
        title = t == null ? "" : t;
        live = isLive;
        syncQueueTo(url);
        errStreak = 0;
        paused = false;
        notifyListeners();
        CLog.i("kernel handoff url=" + url + " live=" + live);
    }

    /** 起播/切歌：按 API 级别选播放实现，ExoPlayer 不可用或构建失败则回退 MediaPlayer */
    public void play(String u, String t, boolean isLive) {
        synchronized (this) {
            releaseLegacy();
            url = u == null ? "" : u;
            title = t == null ? "" : t;
            live = isLive;
            syncQueueTo(url);
            if (!skippingOnError) errStreak = 0;

            if (PlayerFactory.isExoAvailable()) {
                if (player == null) {
                    try {
                        com.google.android.exoplayer2.source.DefaultMediaSourceFactory f =
                                new com.google.android.exoplayer2.source.DefaultMediaSourceFactory(
                                        new com.google.android.exoplayer2.upstream.DefaultHttpDataSource.Factory()
                                                .setUserAgent("CDesk/1.0")
                                                .setAllowCrossProtocolRedirects(true));
                        player = new ExoPlayer.Builder(ctx, new com.google.android.exoplayer2.DefaultRenderersFactory(ctx))
                                .setMediaSourceFactory(f)
                                .build();
                        player.addListener(playerListener);
                    } catch (Throwable e) {
                        CLog.e("kernel exo build failed, fallback to legacy: " + e);
                        player = null;
                    }
                }
                if (player != null) {
                    player.setMediaItem(MediaItem.fromUri(url));
                    player.setPlayWhenReady(true);
                    player.prepare();
                    paused = false;
                    notifyListeners();
                    CLog.i("kernel play " + url);
                    return;
                }
                // ExoPlayer 构建失败，回退到 MediaPlayer
            }

            // 老设备（API<21）或 ExoPlayer 不可用：走 MediaPlayer 软解
            legacyPlay(url);
        }
    }

    /** MediaPlayer 软解路径：建连、设数据源、准备、起播 */
    private void legacyPlay(String source) {
        paused = false;
        try {
            // 每次请求使用独立实例，切歌或停止后到达的回调不能操作新曲目。
            legacyMp = PlayerFactory.createLegacy(ctx);
            legacyMp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) {
                    synchronized (MusicKernel.this) {
                        if (mp != legacyMp || legacyReady) return;
                        legacyReady = true;
                        if (!paused) mp.start();
                        notifyListeners();
                    }
                }
            });
            legacyMp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer mp) {
                    synchronized (MusicKernel.this) {
                        if (mp == legacyMp && legacyReady) onPlaybackComplete();
                    }
                }
            });
            legacyMp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                    synchronized (MusicKernel.this) {
                        if (mp == legacyMp) {
                            CLog.e("kernel legacy error what=" + what + " extra=" + extra);
                            legacyFailed();
                        }
                    }
                    return true;
                }
            });
            legacyMp.setDataSource(source);
            legacyMp.prepareAsync();
            notifyListeners();
        } catch (Exception e) {
            CLog.e("kernel legacy play failed: " + e);
            legacyFailed();
        }
    }

    private void legacyFailed() {
        releaseLegacy();
        notifyListeners();
        onPlaybackError();
    }

    public synchronized void pause() {
        if (player != null) {
            player.setPlayWhenReady(false);
            paused = true;
            notifyListeners();
        } else if (legacyMp != null) {
            if (legacyReady && legacyMp.isPlaying()) legacyMp.pause();
            paused = true;
            notifyListeners();
        }
    }

    public synchronized void resume() {
        if (player != null) {
            player.setPlayWhenReady(true);
            paused = false;
            notifyListeners();
        } else if (legacyMp != null) {
            if (legacyReady) legacyMp.start();
            paused = false;
            notifyListeners();
        }
    }

    public synchronized void toggle() {
        if (player != null) {
            if (player.getPlayWhenReady()) pause(); else resume();
        } else if (legacyMp != null) {
            if (paused) resume(); else pause();
        }
    }

    public synchronized void stop() {
        releaseInternal();
        url = "";
        title = "";
        paused = false;
        live = false;
        queue.detach();
        errStreak = 0;
        notifyListeners();
    }

    public synchronized boolean isPlaying() {
        if (player != null) return player.getPlayWhenReady();
        if (legacyMp != null) return legacyReady && legacyMp.isPlaying();
        return false;
    }

    public synchronized boolean isPaused() {
        if (player != null) return paused && player != null;
        if (legacyMp != null) return paused && legacyMp != null;
        return false;
    }

    public String title() { return title; }
    public String url() { return url; }
    public boolean live() { return live; }

    public synchronized void seekBy(long ms) {
        if (player != null) {
            long target = player.getCurrentPosition() + ms;
            if (target < 0) target = 0;
            long dur = player.getDuration();
            if (dur > 0 && target > dur) target = dur;
            player.seekTo(target);
        } else if (legacyReady) {
            long target = legacyMp.getCurrentPosition() + ms;
            if (target < 0) target = 0;
            int dur = legacyMp.getDuration();
            if (dur > 0 && target > dur) target = dur;
            legacyMp.seekTo((int) target);
        }
    }

    public synchronized void setQueue(java.util.List<String> u, java.util.List<String> t) {
        setQueue(u, t, false);
    }

    public synchronized void setQueue(java.util.List<String> u, java.util.List<String> t, boolean isLive) {
        queue.set(u, t, isLive);
        queue.syncTo(url);
    }

    private void syncQueueTo(String u) {
        if (queue.contains(u)) queue.syncTo(u);
        else queue.detach();
    }

    public synchronized void setQueueLoop(boolean loop) { queue.setLoop(loop); }

    public synchronized int queueSize() { return queue.size(); }

    public synchronized int queueIndex() { return queue.index(); }

    public synchronized String urlAt(int index) { return queue.urlAt(index); }

    public synchronized String titleAt(int index) { return queue.titleAt(index); }

    public synchronized void setQueueIndex(int index) { queue.setIndex(index); }

    public synchronized boolean hasNext() { return queue.hasNext(); }

    public synchronized boolean hasPrev() { return queue.hasPrev(); }

    public synchronized void playAt(int index) {
        if (index < 0 || index >= queue.size()) return;
        queue.setIndex(index);
        play(queue.urlAt(index), queue.titleAt(index), queue.live());
    }

    public synchronized void playNext() {
        int next = queue.nextIndex();
        if (next >= 0) playAt(next);
    }

    public synchronized void playPrev() {
        int prev = queue.prevIndex();
        if (prev >= 0) playAt(prev);
    }

    public void changeVolume(int direction) {
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            int dir = direction >= 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI);
        } catch (Throwable t) {
            CLog.e("kernel volume failed: " + t);
        }
    }

    private void releaseInternal() {
        if (player != null) {
            try {
                player.removeListener(playerListener);
                player.setPlayWhenReady(false);
                player.release();
            } catch (Throwable ignored) { }
            player = null;
        }
        releaseLegacy();
    }

    private void releaseLegacy() {
        MediaPlayer old = legacyMp;
        legacyMp = null;
        legacyReady = false;
        if (old != null) old.release(); // release is valid even while preparing
    }

    private void notifyListeners() {
        ui.post(new Runnable() {
            @Override public void run() {
                for (Listener l : listeners) {
                    try { l.onStateChanged(isPlaying(), title, url, live); }
                    catch (Throwable ignored) { }
                }
            }
        });
    }
}
