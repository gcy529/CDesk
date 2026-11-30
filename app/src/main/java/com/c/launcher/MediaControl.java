package com.c.launcher;

import android.content.Context;

public final class MediaControl {

    private static final long SEEK_STEP_MS = 30000L;

    private MediaControl() { }

    public static boolean handle(Context ctx, int keyCode) {
        return handleAction(ctx, KeyMap.action(keyCode));
    }

    public static boolean handleAction(Context ctx, int action) {
        if (action == KeyMap.NONE) return false;
        MusicKernel k = MusicKernel.get(ctx);
        switch (action) {
            case KeyMap.PREV:
                if (k.queueSize() == 0) return false;
                k.playPrev();
                return true;
            case KeyMap.NEXT:
                if (k.queueSize() == 0) return false;
                k.playNext();
                return true;
            case KeyMap.PLAY:
                if (k.url().length() == 0) return false;
                k.resume();
                return true;
            case KeyMap.PAUSE:
                if (k.url().length() == 0) return false;
                k.pause();
                return true;
            case KeyMap.PLAY_PAUSE:
                if (k.url().length() == 0) return false;
                k.toggle();
                return true;
            case KeyMap.VOL_UP:
                k.changeVolume(1);
                return true;
            case KeyMap.VOL_DOWN:
                k.changeVolume(-1);
                return true;
            case KeyMap.SEEK_BACK:
                k.seekBy(-SEEK_STEP_MS);
                return true;
            case KeyMap.SEEK_FWD:
                k.seekBy(SEEK_STEP_MS);
                return true;
            case KeyMap.STOP:
                if (k.url().length() == 0) return false;
                k.stop();
                return true;
            default:
                return false;
        }
    }
}
