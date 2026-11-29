package com.c.launcher;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 桌面形态：标准（车机/平板/手机）或 tv版（电视/遥控器，左右悬浮高德/音乐）。
 * 设置页可手动切换，切换后桌面重建即生效。
 */
public class DesktopForm {

    public static final int STANDARD = 0;
    public static final int TVV = 1;

    private static final String PREFS = "cdesk_form";
    private static final String KEY_FORM = "form";

    /** 读取当前形态（默认标准） */
    public static int get(Context c) {
        try {
            return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getInt(KEY_FORM, STANDARD);
        } catch (Throwable t) {
            return STANDARD;
        }
    }

    public static void set(Context c, int form) {
        try {
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putInt(KEY_FORM, form).commit();
        } catch (Throwable ignored) { }
    }

    public static String label(Context c, int form) {
        return form == TVV ? c.getString(R.string.form_tvv) : c.getString(R.string.form_standard);
    }
}
