package com.c.launcher;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 桌面形态：
 *   标准（车机/平板/手机）— 时钟 + 应用网格
 *   tv版（电视/遥控器）— 左右悬浮高德/音乐入口卡
 *   分屏（车机导航）— 左 62% 地图 / 右 38% 音乐，同屏并列
 *   导航（地图铺满整屏）— 地图铺满整屏 + 左下导航卡 + 右上时钟芯片。
 *     这是「跟高德车机一样，桌面本身就是地图」的形态，地图主体占满整屏。
 */
public class DesktopForm {

    public static final int STANDARD = 0;
    public static final int TVV = 1;
    /** 分屏：左地图右音乐。新增于 0.3.6.5，专为「高德车机那种」需求。 */
    public static final int SPLIT = 2;
    /** 导航：地图铺满整屏。新增于 0.3.6.6，对应「桌面就是地图」需求。 */
    public static final int NAV = 3;
    /** tv多窗口调试形态（tvv 的扩展子模式）：复用 tvv 布局，内容区加双窗口面板，
     *  方向键左右切窗口（tv 无拖拽，按键切换为自然交互）。新增于 tv多窗口需求。 */
    public static final int TV_MULTI = 4;

    private static final String PREFS = "cdesk_form";
    private static final String KEY_FORM = "form";

    /** 读取当前形态。默认标准。 */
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
        if (form == NAV) return c.getString(R.string.form_nav);
        if (form == SPLIT) return c.getString(R.string.form_split);
        if (form == TV_MULTI) return c.getString(R.string.form_tv_multi);
        if (form == TVV) return c.getString(R.string.form_tvv);
        return c.getString(R.string.form_standard);
    }

    /** 循环切换：标准 → tv版 → 分屏 → 导航 → tv多窗口 → 标准。 */
    public static int next(int form) {
        switch (form) {
            case STANDARD: return TVV;
            case TVV: return SPLIT;
            case SPLIT: return NAV;
            case NAV: return TV_MULTI;
            default: return STANDARD;
        }
    }
}
