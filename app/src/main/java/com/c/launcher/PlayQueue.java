package com.c.launcher;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class PlayQueue {

    public static final int MODE_SEQUENCE = 0;
    public static final int MODE_SINGLE = 1;
    public static final int MODE_LOOP = 2;
    public static final int MODE_SHUFFLE = 3;
    public static final int MODE_COUNT = 4;

    private final List<String> urls = new ArrayList<String>();
    private final List<String> titles = new ArrayList<String>();
    private int index = -1;
    private int mode = MODE_LOOP;
    private boolean live = false;
    private int[] shuffleOrder = new int[0];
    private boolean reshufflePending = false;
    private Random random = new Random();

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
        reshufflePending = false;
        rebuildShuffle();
    }

    public void syncTo(String url) {
        int found = url == null ? -1 : urls.indexOf(url);
        if (found >= 0) index = found;
    }

    public boolean contains(String url) {
        return url != null && urls.contains(url);
    }

    public void detach() { index = -1; }

    public int size() { return urls.size(); }

    public int index() { return index; }

    public boolean live() { return live; }

    public int mode() { return mode; }

    public void setMode(int m) {
        mode = (m >= MODE_SEQUENCE && m < MODE_COUNT) ? m : MODE_LOOP;
        reshufflePending = false;
        rebuildShuffle();
    }

    public int nextMode() { return (mode + 1) % MODE_COUNT; }

    public boolean loop() { return mode == MODE_LOOP; }

    public void setLoop(boolean on) { setMode(on ? MODE_LOOP : MODE_SEQUENCE); }

    public void setRandom(Random r) {
        random = r == null ? new Random() : r;
        rebuildShuffle();
    }

    public void setIndex(int i) {
        if (i >= 0 && i < urls.size()) index = i;
        if (reshufflePending) {
            reshufflePending = false;
            rebuildShuffle();
        }
    }

    public String urlAt(int i) {
        return i < 0 || i >= urls.size() ? "" : urls.get(i);
    }

    public String titleAt(int i) {
        return i < 0 || i >= titles.size() ? "" : titles.get(i);
    }

    public boolean hasNext() {
        return !urls.isEmpty() && (mode != MODE_SEQUENCE || index < urls.size() - 1);
    }

    public boolean hasPrev() {
        return !urls.isEmpty() && (mode != MODE_SEQUENCE || index > 0);
    }

    public int nextIndex() { return nextIndex(false); }

    public int autoNextIndex() { return nextIndex(true); }

    private int nextIndex(boolean auto) {
        if (urls.isEmpty()) return -1;
        if (index < 0) return 0;
        if (mode == MODE_SINGLE && auto) return index;
        if (mode == MODE_SHUFFLE) return shuffleStep(1);
        if (mode == MODE_SEQUENCE) return index + 1 < urls.size() ? index + 1 : -1;
        return (index + 1) % urls.size();
    }

    public int prevIndex() {
        if (urls.isEmpty()) return -1;
        if (index < 0) return 0;
        if (mode == MODE_SHUFFLE) return shuffleStep(-1);
        if (mode == MODE_SEQUENCE) return index - 1 >= 0 ? index - 1 : -1;
        return (index - 1 + urls.size()) % urls.size();
    }

    private int shuffleStep(int dir) {
        int n = shuffleOrder.length;
        if (n <= 1) return index;
        int p = shufflePosition(index);
        int next = p + dir;
        if (next >= n) {
            next = 0;
            reshufflePending = dir > 0;
        }
        if (next < 0) next = n - 1;
        return shuffleOrder[next];
    }

    private int shufflePosition(int target) {
        for (int i = 0; i < shuffleOrder.length; i++) {
            if (shuffleOrder[i] == target) return i;
        }
        return 0;
    }

    private void rebuildShuffle() {
        int n = urls.size();
        shuffleOrder = new int[n];
        for (int i = 0; i < n; i++) shuffleOrder[i] = i;
        for (int i = n - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int tmp = shuffleOrder[i];
            shuffleOrder[i] = shuffleOrder[j];
            shuffleOrder[j] = tmp;
        }
    }
}
