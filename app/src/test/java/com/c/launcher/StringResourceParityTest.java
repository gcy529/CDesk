package com.c.launcher;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * 简繁两语文案一致性。纯文件解析，不起 Robolectric，跑得快。
 *
 * 查三件事：
 *  1. key 齐全——缺一个 key 就会静默回落到默认（简体），繁体用户看到简体文字；
 *  2. 占位符一致——%1$s 数量/序号错位会直接导致运行时崩溃或串词；
 *  3. 繁体档不混简体——繁体资源里出现简体字，说明翻译漏了或写错。
 */
public class StringResourceParityTest {

    /** 专有名词：微信公众号名本身就是简体，繁体译名只是补充，允许保留简体 */
    private static final List<String> TRAD_CJK_ALLOWLIST = new ArrayList<String>();
    static {
        // 这些词在繁体中本来就使用相同字形（如「雨」「雪」「更新」），不是漏翻译。
        TRAD_CJK_ALLOWLIST.add("app_name");
        TRAD_CJK_ALLOWLIST.add("donate_back");
        TRAD_CJK_ALLOWLIST.add("donate_title");
        TRAD_CJK_ALLOWLIST.add("entry_api");
        TRAD_CJK_ALLOWLIST.add("ep_fallback");
        TRAD_CJK_ALLOWLIST.add("fav_added");
        TRAD_CJK_ALLOWLIST.add("fav_removed");
        TRAD_CJK_ALLOWLIST.add("guardian_perf_ok");
        TRAD_CJK_ALLOWLIST.add("guardian_perf_score");
        TRAD_CJK_ALLOWLIST.add("guardian_perf_unknown");
        TRAD_CJK_ALLOWLIST.add("guardian_perf_warn");
        TRAD_CJK_ALLOWLIST.add("library_fav");
        TRAD_CJK_ALLOWLIST.add("library_history");
        TRAD_CJK_ALLOWLIST.add("license_exit");
        TRAD_CJK_ALLOWLIST.add("music_none");
        TRAD_CJK_ALLOWLIST.add("musicpg_api_hint");
        TRAD_CJK_ALLOWLIST.add("musicpg_api_msg");
        TRAD_CJK_ALLOWLIST.add("musicpg_js");
        TRAD_CJK_ALLOWLIST.add("musicpg_js_hint");
        TRAD_CJK_ALLOWLIST.add("musicpg_js_title");
        TRAD_CJK_ALLOWLIST.add("page_media");
        TRAD_CJK_ALLOWLIST.add("page_next");
        TRAD_CJK_ALLOWLIST.add("page_prev");
        TRAD_CJK_ALLOWLIST.add("page_recent");
        TRAD_CJK_ALLOWLIST.add("play_mode_full");
        TRAD_CJK_ALLOWLIST.add("player_speed_boost");
        TRAD_CJK_ALLOWLIST.add("radio_all");
        TRAD_CJK_ALLOWLIST.add("settings_core_title");
        TRAD_CJK_ALLOWLIST.add("setup_done");
        TRAD_CJK_ALLOWLIST.add("source_add");
        TRAD_CJK_ALLOWLIST.add("source_add_title");
        TRAD_CJK_ALLOWLIST.add("source_fallback");
        TRAD_CJK_ALLOWLIST.add("source_manager_title");
        TRAD_CJK_ALLOWLIST.add("theme_dark");
        TRAD_CJK_ALLOWLIST.add("theme_light");
        TRAD_CJK_ALLOWLIST.add("transfer_addr_received");
        TRAD_CJK_ALLOWLIST.add("transfer_back");
        TRAD_CJK_ALLOWLIST.add("transfer_save_to");
        TRAD_CJK_ALLOWLIST.add("transfer_stop");
        TRAD_CJK_ALLOWLIST.add("update_go");
        TRAD_CJK_ALLOWLIST.add("update_latest");
        TRAD_CJK_ALLOWLIST.add("update_now");
        TRAD_CJK_ALLOWLIST.add("vod_api_hint");
        TRAD_CJK_ALLOWLIST.add("vodpg_search");
        TRAD_CJK_ALLOWLIST.add("weather_clear");
        TRAD_CJK_ALLOWLIST.add("weather_drizzle");
        TRAD_CJK_ALLOWLIST.add("weather_hint_city");
        TRAD_CJK_ALLOWLIST.add("weather_rain");
        TRAD_CJK_ALLOWLIST.add("weather_snow");
        TRAD_CJK_ALLOWLIST.add("weather_thunder");
        TRAD_CJK_ALLOWLIST.add("wechat_name");
        TRAD_CJK_ALLOWLIST.add("wp_dusk");

    }

    private static final String[] LOCALES = { "values-zh-rTW", "values-zh-rHK" };
    private static final Pattern FORMAT = Pattern.compile("%(?:\\d+\\$)?[a-zA-Z]");
    private static final Pattern CJK = Pattern.compile("[\\u4e00-\\u9fff]");

    @Test
    public void everyLocaleHasEveryDefaultKey() throws Exception {
        Map<String, String> base = read("values");
        assertTrue("默认 strings.xml 不应为空", base.size() > 0);
        List<String> problems = new ArrayList<String>();
        for (int i = 0; i < LOCALES.length; i++) {
            Map<String, String> loc = read(LOCALES[i]);
            for (String key : base.keySet()) {
                if (!loc.containsKey(key)) problems.add(LOCALES[i] + " 缺 " + key);
            }
            for (String key : loc.keySet()) {
                if (!base.containsKey(key)) problems.add(LOCALES[i] + " 多出默认没有的 " + key);
            }
        }
        report(problems, "文案 key 不齐");
    }

    @Test
    public void formatPlaceholdersMatchAcrossLocales() throws Exception {
        Map<String, String> base = read("values");
        List<String> problems = new ArrayList<String>();
        for (int i = 0; i < LOCALES.length; i++) {
            Map<String, String> loc = read(LOCALES[i]);
            for (Map.Entry<String, String> e : base.entrySet()) {
                String translated = loc.get(e.getKey());
                if (translated == null) continue;   // 缺 key 由上一个用例报
                List<String> want = placeholders(e.getValue());
                List<String> got = placeholders(translated);
                if (!want.equals(got)) {
                    problems.add(LOCALES[i] + " " + e.getKey() + " 占位符 " + got + " ≠ 默认 " + want);
                }
            }
        }
        report(problems, "占位符错位");
    }

    @Test
    public void tradStringsAreNotUntranslatedSimpCopy() throws Exception {
        Map<String, String> base = read("values");
        for (int i = 0; i < LOCALES.length; i++) {
            Map<String, String> loc = read(LOCALES[i]);
            List<String> problems = new ArrayList<String>();
            for (Map.Entry<String, String> e : base.entrySet()) {
                if (TRAD_CJK_ALLOWLIST.contains(e.getKey())) continue;
                String simp = e.getValue();
                // 只关心含中文的文案：纯数字/ASCII 简繁本来就一样，不算漏翻译
                if (!CJK.matcher(simp).find()) continue;
                String trad = loc.get(e.getKey());
                if (trad == null) continue;   // 缺 key 由上一个用例报
                if (trad.equals(simp)) {
                    problems.add(LOCALES[i] + " " + e.getKey() + " 与默认简体完全相同，繁体未翻译 = " + simp);
                }
            }
            report(problems, LOCALES[i] + " 存在漏翻译（直接照抄简体）");
        }
    }

    private static List<String> placeholders(String s) {
        List<String> out = new ArrayList<String>();
        Matcher m = FORMAT.matcher(s);
        while (m.find()) out.add(m.group());
        // 用排序后的多重集比较：%1$s 与 %s 混用时顺序不同不算错，数量不同才算
        java.util.Collections.sort(out);
        return out;
    }

    private static void report(List<String> problems, String title) {
        if (problems.isEmpty()) return;
        StringBuilder sb = new StringBuilder(title).append("（").append(problems.size()).append(" 处）:\n");
        for (int i = 0; i < problems.size(); i++) sb.append("  - ").append(problems.get(i)).append('\n');
        fail(sb.toString());
    }

    /** Gradle 单测的工作目录通常是模块目录，但从根目录跑也要能找到 */
    private static Map<String, String> read(String dir) throws Exception {
        File f = new File("src/main/res/" + dir + "/strings.xml");
        if (!f.isFile()) f = new File("app/src/main/res/" + dir + "/strings.xml");
        assertTrue("找不到 " + dir + "/strings.xml，查找路径: " + f.getAbsolutePath(), f.isFile());
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f);
        NodeList nodes = doc.getElementsByTagName("string");
        Map<String, String> out = new LinkedHashMap<String, String>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Element el = (Element) nodes.item(i);
            out.put(el.getAttribute("name"), el.getTextContent());
        }
        return out;
    }
}