package com.c.launcher;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlayQueueTest {

    private static List<String> urls() {
        return new ArrayList<String>(Arrays.asList("a", "b", "c"));
    }

    private static List<String> titles() {
        return new ArrayList<String>(Arrays.asList("A", "B", "C"));
    }

    @Test
    public void emptyQueueHasNoNavigation() {
        PlayQueue q = new PlayQueue();
        assertEquals(0, q.size());
        assertEquals(-1, q.index());
        assertEquals(-1, q.nextIndex());
        assertEquals(-1, q.prevIndex());
        assertFalse(q.hasNext());
        assertFalse(q.hasPrev());
        assertEquals("", q.urlAt(0));
        assertEquals("", q.titleAt(0));
    }

    @Test
    public void setStoresUrlsTitlesAndLiveFlag() {
        PlayQueue q = new PlayQueue();
        q.set(urls(), titles(), true);
        assertEquals(3, q.size());
        assertEquals(-1, q.index());
        assertTrue(q.live());
        assertEquals("b", q.urlAt(1));
        assertEquals("B", q.titleAt(1));
        assertEquals("", q.urlAt(9));
    }

    @Test
    public void setClearsPreviousIndex() {
        PlayQueue q = new PlayQueue();
        q.set(urls(), titles(), false);
        q.setIndex(2);
        assertEquals(2, q.index());
        q.set(urls(), titles(), false);
        assertEquals(-1, q.index());
    }

    @Test
    public void syncToTracksPlayingUrlAndIgnoresUnknown() {
        PlayQueue q = new PlayQueue();
        q.set(urls(), titles(), false);
        q.syncTo("c");
        assertEquals(2, q.index());
        q.syncTo("not-in-queue");
        assertEquals(2, q.index());
        q.syncTo(null);
        assertEquals(2, q.index());
    }

    @Test
    public void loopWrapsAtBothEnds() {
        PlayQueue q = new PlayQueue();
        q.set(urls(), titles(), false);
        q.setIndex(0);
        assertEquals(1, q.nextIndex());
        assertEquals(2, q.prevIndex());
        assertTrue(q.hasNext());
        assertTrue(q.hasPrev());
        q.setIndex(2);
        assertEquals(0, q.nextIndex());
        assertEquals(1, q.prevIndex());
    }

    @Test
    public void noLoopStopsAtBoundaries() {
        PlayQueue q = new PlayQueue();
        q.set(urls(), titles(), false);
        q.setLoop(false);
        q.setIndex(2);
        assertEquals(-1, q.nextIndex());
        assertFalse(q.hasNext());
        q.setIndex(0);
        assertEquals(-1, q.prevIndex());
        assertFalse(q.hasPrev());
        q.setIndex(1);
        assertEquals(2, q.nextIndex());
        assertEquals(0, q.prevIndex());
    }

    @Test
    public void unsetIndexStartsAtFirstTrack() {
        PlayQueue q = new PlayQueue();
        q.set(urls(), titles(), false);
        assertEquals(0, q.nextIndex());
        assertEquals(0, q.prevIndex());
    }

    @Test
    public void nullTitlesAndUrlEntriesAreSafe() {
        PlayQueue q = new PlayQueue();
        List<String> u = new ArrayList<String>(Arrays.asList("a", null, "c"));
        q.set(u, null, false);
        assertEquals(3, q.size());
        assertEquals("", q.urlAt(1));
        assertEquals("", q.titleAt(0));
        assertEquals("", q.titleAt(2));
    }

    @Test
    public void setIndexRejectsOutOfRange() {
        PlayQueue q = new PlayQueue();
        q.set(urls(), titles(), false);
        q.setIndex(99);
        assertEquals(-1, q.index());
        q.setIndex(-1);
        assertEquals(-1, q.index());
        q.setIndex(1);
        assertEquals(1, q.index());
    }
}
