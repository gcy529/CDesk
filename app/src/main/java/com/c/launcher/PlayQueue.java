package com.c.launcher;

import java.util.ArrayList;
import java.util.List;

public final class PlayQueue {

    private final List<String> urls = new ArrayList<String>();
    private final List<String> titles = new ArrayList<String>();
    private int index = -1;
    private boolean loop = true;
    private boolean live = false;

    public void set(List<String> u, List<String> t, boolean isLive) {
        urls.clear();
        titles.clear();
        if (u != null) {
            for (int i = 0; i < u.size(); i++) {
                urls.add(u.get(i) == null ? "" : u.get(i));
                titles.add(t != null && i < t.size() && t.get(i) != null ? t.get(i) : "");
            }
        }
        live = isLive;
        index = -1;
    }

    public void syncTo(String url) {
        int found = url == null ? -1 : urls.indexOf(url);
        if (found >= 0) index = found;
    }

    public int size() { return urls.size(); }

    public int index() { return index; }

    public boolean live() { return live; }

    public boolean loop() { return loop; }

    public void setLoop(boolean on) { loop = on; }

    public void setIndex(int i) {
        if (i >= 0 && i < urls.size()) index = i;
    }

    public String urlAt(int i) {
        return i < 0 || i >= urls.size() ? "" : urls.get(i);
    }

    public String titleAt(int i) {
        return i < 0 || i >= titles.size() ? "" : titles.get(i);
    }

    public boolean hasNext() {
        return !urls.isEmpty() && (loop || index < urls.size() - 1);
    }

    public boolean hasPrev() {
        return !urls.isEmpty() && (loop || index > 0);
    }

    public int nextIndex() {
        if (urls.isEmpty()) return -1;
        if (index < 0) return 0;
        int n = index + 1;
        if (n >= urls.size()) {
            if (!loop) return -1;
            n = 0;
        }
        return n;
    }

    public int prevIndex() {
        if (urls.isEmpty()) return -1;
        if (index < 0) return 0;
        int p = index - 1;
        if (p < 0) return loop ? urls.size() - 1 : -1;
        return p;
    }
}
