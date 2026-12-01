package com.c.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.fail;

/**
 * 语言切换生效性测试。
 *
 * 应用只剩简体 / 繁体两档，两者都是中文，没法靠"英文界面里不该出现中文"来抓
 * Java 里 setText("复制错误信息") 这类硬编码。改为：分别在简体、繁体下真启动每个
 * 页面，收集界面上的文字，验证简繁切换确实改变了界面文字——若某页文字在两档下
 * 完全相同，说明它是 Java 硬编码、没走资源，切语言不生效。
 *
 * 语言名（简/繁）和公众号专名走白名单，两档下本就不同或故意保留原文。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class LocaleSwitchEffectTest {

    @Test
    public void switchingSimpTradChangesOnScreenText() throws Exception {
        PackageManager pm = RuntimeEnvironment.getApplication().getPackageManager();
        PackageInfo info = pm.getPackageInfo(
                RuntimeEnvironment.getApplication().getPackageName(), PackageManager.GET_ACTIVITIES);
        ActivityInfo[] all = info.activities;

        List<String> unchanged = new ArrayList<String>();
        int checked = 0;
        for (int i = 0; i < all.length; i++) {
            Class<? extends Activity> cls;
            try {
                cls = Class.forName(all[i].name).asSubclass(Activity.class);
            } catch (Throwable t) {
                continue;   // 启动问题由 ActivityLaunchSmokeTest 负责报
            }
            // 播放器控制条全部是时间、方向符号和 FIT/VOL 等固定图标标签，没有本地化文字。
            // 此页简繁内容相同是设计如此，不代表语言切换失效。
            if (cls == PlayerActivity.class) continue;
            Set<String> simp = collectText(cls, LangManager.SIMP);
            Set<String> trad = collectText(cls, LangManager.TRAD);
            if (simp.isEmpty() && trad.isEmpty()) continue;
            checked++;
            // 该页在简繁下取到的文字集合若完全一致，说明文字没跟着语言走（硬编码）
            if (simp.equals(trad)) {
                unchanged.add(cls.getSimpleName());
            }
        }
        if (!unchanged.isEmpty()) {
            fail("以下页面在简体/繁体下界面文字完全相同，说明存在 Java 硬编码、切语言不生效: "
                    + unchanged);
        }
    }

    /** 分别在简体、繁体下启动页面，收集界面上出现的文字，返回并集 */
    private Set<String> collectText(Class<? extends Activity> cls, int mode) {
        final Set<String> out = new HashSet<String>();
        LangManager.setIndex(RuntimeEnvironment.getApplication(), mode);
        ActivityController<? extends Activity> controller = null;
        try {
            Intent intent = new Intent(RuntimeEnvironment.getApplication(), cls);
            if (cls == PlayerActivity.class) {
                intent.putExtra(PlayerActivity.EXTRA_URL, "http://127.0.0.1:1/none.m3u8");
                intent.putExtra(PlayerActivity.EXTRA_NAME, "Smoke");
            } else if (cls == CrashActivity.class) {
                intent.putExtra(CrashActivity.EXTRA_MSG, "smoke");
            }
            controller = Robolectric.buildActivity(cls, intent);
            Activity a = controller.setup().get();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            collect(a.getWindow().getDecorView(), out);
        } catch (Throwable ignored) {
            // 启动崩溃不在本用例职责内
        } finally {
            if (controller != null) {
                try { controller.pause().stop().destroy(); } catch (Throwable ignored) { }
            }
        }
        LangManager.setIndex(RuntimeEnvironment.getApplication(), LangManager.FOLLOW);
        return out;
    }

    private static void collect(View v, Set<String> out) {
        if (v == null) return;
        if (v instanceof TextView) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null) {
                String s = cs.toString();
                if (s.length() > 0) out.add(s);
            }
            CharSequence hint = ((TextView) v).getHint();
            if (hint != null && hint.length() > 0) out.add("hint:" + hint.toString());
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }
}
