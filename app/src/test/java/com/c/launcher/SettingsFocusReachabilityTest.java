package com.c.launcher;

import android.app.Application;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 设置页遥控器可达性。
 *
 * 桌面有 FocusReachabilityTest 守护，设置页一直没有：用户反馈「设置里一个都点不了」，
 * 这里补上同样的广度优先焦点遍历，保证每个按钮都能被方向键选中。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class SettingsFocusReachabilityTest {

    private static final int W = 1280;
    private static final int H = 720;
    private static final int[] DIRS = {
            View.FOCUS_UP, View.FOCUS_DOWN, View.FOCUS_LEFT, View.FOCUS_RIGHT
    };

    private Application app;

    @Before
    public void setUp() {
        app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("cdesk_core", android.content.Context.MODE_PRIVATE)
                .edit().putBoolean("overlay_asked", true).commit();
    }

    @Test
    public void everySettingsButtonIsReachableByDpad() {
        SettingsActivity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);

        List<View> all = new ArrayList<View>();
        collect(a.findViewById(R.id.rootSettings), all);
        assertEquals("设置页按钮数变了，检查 activity_settings.xml", 11, all.size());

        for (View v : all) {
            assertTrue("有按钮不可聚焦，遥控器选不中：" + name(v), v.isFocusable());
        }

        View start = a.findViewById(R.id.btnSetFilter);
        assertTrue("第一个按钮找不到", start != null);
        Set<View> reached = walk(start);
        List<String> missing = new ArrayList<String>();
        for (View v : all) {
            if (!reached.contains(v)) missing.add(name(v));
        }
        assertTrue("从第一个按钮出发按方向键到不了：" + missing, missing.isEmpty());
    }

    private Set<View> walk(View start) {
        Set<View> seen = new HashSet<View>();
        ArrayDeque<View> q = new ArrayDeque<View>();
        seen.add(start);
        q.add(start);
        while (!q.isEmpty()) {
            View v = q.poll();
            for (int d : DIRS) {
                View n = v.focusSearch(d);
                if (n != null && seen.add(n)) q.add(n);
            }
        }
        return seen;
    }

    private void collect(View v, List<View> out) {
        if (v == null || v.getVisibility() != View.VISIBLE) return;
        if (v.isFocusable() && v.getWidth() > 0 && v.getHeight() > 0) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private String name(View v) {
        try {
            return v.getResources().getResourceEntryName(v.getId());
        } catch (Exception e) {
            return v.getClass().getSimpleName();
        }
    }
}
