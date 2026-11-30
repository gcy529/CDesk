package com.c.launcher;

import android.app.Activity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

public final class TvNav {

    private TvNav() { }

    /**
     * 触摸模式下的焦点兜底。
     *
     * 车机/电视用触摸遥控或空气鼠标点过一下后，系统会切进 touch mode，
     * 此时普通 View 的 requestFocus() 会被拒绝，整页瞬间「没有焦点」——
     * 接下来按方向键、按确认都没反应，表现就是「遥控一个都点不到」。
     * 这里在每次方向键/确认键进来时检查一次：没有焦点就把焦点拉回指定控件。
     */
    public static boolean rescueKey(Activity a, KeyEvent e, View preferred) {
        if (a == null || e == null || e.getAction() != KeyEvent.ACTION_DOWN) return false;
        int k = e.getKeyCode();
        boolean nav = k == KeyEvent.KEYCODE_DPAD_UP
                || k == KeyEvent.KEYCODE_DPAD_DOWN
                || k == KeyEvent.KEYCODE_DPAD_LEFT
                || k == KeyEvent.KEYCODE_DPAD_RIGHT
                || k == KeyEvent.KEYCODE_DPAD_CENTER
                || k == KeyEvent.KEYCODE_ENTER;
        if (!nav) return false;
        View cur = a.getCurrentFocus();
        if (cur != null && cur.isShown() && cur.isFocusable()) return false;
        View target = preferred;
        if (target == null || !target.isShown()) {
            target = firstFocusable(a.getWindow().getDecorView());
        }
        if (target == null) return false;
        target.requestFocus();
        CLog.i("focus rescue -> " + describe(target));
        // 方向键不吞：拉回焦点后让系统继续从新焦点走一步；
        // 确认键吞掉，避免焦点刚补回来就误开一个功能。
        return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER;
    }

    /** 深度优先找第一个可见、可聚焦、已有尺寸的控件 */
    public static View firstFocusable(View root) {
        if (root == null || root.getVisibility() != View.VISIBLE) return null;
        if (root.isFocusable() && root.isShown() && root.getWidth() > 0 && root.getHeight() > 0) {
            return root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                View c = firstFocusable(g.getChildAt(i));
                if (c != null) return c;
            }
        }
        return null;
    }

    private static String describe(View v) {
        try {
            return v.getResources().getResourceEntryName(v.getId());
        } catch (Throwable t) {
            return v.getClass().getSimpleName();
        }
    }

    public static void dockable(final Activity a, final Button back,
                                final Button[] buttons, final TextView[] texts) {
        final View[] items = new View[(texts == null ? 0 : texts.length)
                + (buttons == null ? 0 : buttons.length)];
        int i = 0;
        if (texts != null) {
            for (TextView t : texts) items[i++] = t;
        }
        if (buttons != null) {
            for (Button b : buttons) items[i++] = b;
        }

        for (final View v : items) {
            if (v == null) continue;
            v.setFocusable(true);
            v.setFocusableInTouchMode(true);
            v.setOnKeyListener(new View.OnKeyListener() {
                @Override public boolean onKey(View sender, int keyCode, KeyEvent e) {
                    if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
                    int cur = indexOf(items, v);
                    int next = -1;
                    switch (keyCode) {
                        case KeyEvent.KEYCODE_DPAD_RIGHT:
                        case KeyEvent.KEYCODE_DPAD_DOWN: next = cur + 1; break;
                        case KeyEvent.KEYCODE_DPAD_LEFT:
                        case KeyEvent.KEYCODE_DPAD_UP:   next = cur - 1; break;
                        default: return false;
                    }
                    if (next < 0) next = items.length - 1;
                    if (next >= items.length) next = 0;
                    if (items[next] != null) {
                        items[next].requestFocus();
                        return true;
                    }
                    return false;
                }
            });
        }

        if (back != null) {
            back.setFocusable(true);
            back.setFocusableInTouchMode(true);
        }
    }

    private static int indexOf(View[] arr, View v) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] == v) return i;
        }
        return -1;
    }
}
