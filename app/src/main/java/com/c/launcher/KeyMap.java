package com.c.launcher;

import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.List;

public final class KeyMap {

    public static final int NONE = 0;
    public static final int PREV = 1;
    public static final int NEXT = 2;
    public static final int PLAY = 3;
    public static final int PAUSE = 4;
    public static final int PLAY_PAUSE = 5;
    public static final int VOL_UP = 6;
    public static final int VOL_DOWN = 7;
    public static final int SEEK_BACK = 8;
    public static final int SEEK_FWD = 9;
    public static final int STOP = 10;

    private static final int[] KEYS = {
            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK,
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_MEDIA_REWIND,
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
            KeyEvent.KEYCODE_MEDIA_STOP,
            KeyEvent.KEYCODE_CHANNEL_UP,
            KeyEvent.KEYCODE_CHANNEL_DOWN,
            KeyEvent.KEYCODE_BUTTON_L1,
            KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_BUTTON_START
    };

    private KeyMap() { }

    public static int action(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
            case KeyEvent.KEYCODE_BUTTON_L1:
                return PREV;
            case KeyEvent.KEYCODE_MEDIA_NEXT:
            case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_BUTTON_R1:
                return NEXT;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
                return PLAY;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                return PAUSE;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_HEADSETHOOK:
            case KeyEvent.KEYCODE_BUTTON_START:
                return PLAY_PAUSE;
            case KeyEvent.KEYCODE_VOLUME_UP:
                return VOL_UP;
            case KeyEvent.KEYCODE_VOLUME_DOWN:
                return VOL_DOWN;
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                return SEEK_BACK;
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                return SEEK_FWD;
            case KeyEvent.KEYCODE_MEDIA_STOP:
                return STOP;
            default:
                return NONE;
        }
    }

    public static String actionName(int action) {
        switch (action) {
            case PREV: return "PREV";
            case NEXT: return "NEXT";
            case PLAY: return "PLAY";
            case PAUSE: return "PAUSE";
            case PLAY_PAUSE: return "PLAY_PAUSE";
            case VOL_UP: return "VOL_UP";
            case VOL_DOWN: return "VOL_DOWN";
            case SEEK_BACK: return "SEEK_BACK";
            case SEEK_FWD: return "SEEK_FWD";
            case STOP: return "STOP";
            default: return "NONE";
        }
    }

    public static String describe() {
        StringBuilder sb = new StringBuilder();
        for (int key : KEYS) {
            sb.append(keyName(key))
              .append('(').append(key).append(')')
              .append(" -> ").append(actionName(action(key)))
              .append('\n');
        }
        return sb.toString();
    }

    public static String keyName(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS: return "KEYCODE_MEDIA_PREVIOUS";
            case KeyEvent.KEYCODE_MEDIA_NEXT: return "KEYCODE_MEDIA_NEXT";
            case KeyEvent.KEYCODE_MEDIA_PLAY: return "KEYCODE_MEDIA_PLAY";
            case KeyEvent.KEYCODE_MEDIA_PAUSE: return "KEYCODE_MEDIA_PAUSE";
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: return "KEYCODE_MEDIA_PLAY_PAUSE";
            case KeyEvent.KEYCODE_HEADSETHOOK: return "KEYCODE_HEADSETHOOK";
            case KeyEvent.KEYCODE_VOLUME_UP: return "KEYCODE_VOLUME_UP";
            case KeyEvent.KEYCODE_VOLUME_DOWN: return "KEYCODE_VOLUME_DOWN";
            case KeyEvent.KEYCODE_MEDIA_REWIND: return "KEYCODE_MEDIA_REWIND";
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD: return "KEYCODE_MEDIA_FAST_FORWARD";
            case KeyEvent.KEYCODE_MEDIA_STOP: return "KEYCODE_MEDIA_STOP";
            case KeyEvent.KEYCODE_CHANNEL_UP: return "KEYCODE_CHANNEL_UP";
            case KeyEvent.KEYCODE_CHANNEL_DOWN: return "KEYCODE_CHANNEL_DOWN";
            case KeyEvent.KEYCODE_BUTTON_L1: return "KEYCODE_BUTTON_L1";
            case KeyEvent.KEYCODE_BUTTON_R1: return "KEYCODE_BUTTON_R1";
            case KeyEvent.KEYCODE_BUTTON_START: return "KEYCODE_BUTTON_START";
            default: return "KEYCODE_" + keyCode;
        }
    }

    public static List<Integer> mappedKeys() {
        List<Integer> out = new ArrayList<Integer>();
        for (int key : KEYS) out.add(Integer.valueOf(key));
        return out;
    }
}
