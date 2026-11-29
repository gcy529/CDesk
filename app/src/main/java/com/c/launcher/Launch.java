package com.c.launcher;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/**
 * 外部 App 拉起的小工具。此前 MainActivity 内有一份 launchByPackage，
 * 分屏面板也要用，抽出来避免两处各写一遍（漏改一处就会出现「tv版能开、分屏打不开」）。
 */
public final class Launch {

    private Launch() { }

    /** 按包名拉起已装 App；未装返回 false，不弹提示（由调用方决定提示文案） */
    public static boolean app(Context ctx, String pkg) {
        try {
            Intent i = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return false;
            // 桌面进程里起外部 Activity 必须带 NEW_TASK，否则低版本会抛
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 系统「打开音频」选择器：不知道用户装了哪个播放器时的兜底 */
    public static boolean audioPicker(Context ctx) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setType("audio/*");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            // 加 CATEGORY_DEFAULT 才匹配到播放器的 VIEW 入口
            i.addCategory(Intent.CATEGORY_DEFAULT);
            if (i.resolveActivity(ctx.getPackageManager()) == null) return false;
            ctx.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 跳应用详情页：用户要把桌面设成默认桌面时用得上 */
    public static void appDetails(Context ctx, String pkg) {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.parse("package:" + pkg));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable ignored) { }
    }
}
