package com.c.launcher;

import android.view.KeyEvent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class KeyMapTest {

    @Test
    public void mapsMediaTransportKeys() {
        assertEquals(KeyMap.PREV, KeyMap.action(KeyEvent.KEYCODE_MEDIA_PREVIOUS));
        assertEquals(KeyMap.NEXT, KeyMap.action(KeyEvent.KEYCODE_MEDIA_NEXT));
        assertEquals(KeyMap.PLAY, KeyMap.action(KeyEvent.KEYCODE_MEDIA_PLAY));
        assertEquals(KeyMap.PAUSE, KeyMap.action(KeyEvent.KEYCODE_MEDIA_PAUSE));
        assertEquals(KeyMap.PLAY_PAUSE, KeyMap.action(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        assertEquals(KeyMap.PLAY_PAUSE, KeyMap.action(KeyEvent.KEYCODE_HEADSETHOOK));
        assertEquals(KeyMap.STOP, KeyMap.action(KeyEvent.KEYCODE_MEDIA_STOP));
    }

    @Test
    public void mapsVolumeAndSeekKeys() {
        assertEquals(KeyMap.VOL_UP, KeyMap.action(KeyEvent.KEYCODE_VOLUME_UP));
        assertEquals(KeyMap.VOL_DOWN, KeyMap.action(KeyEvent.KEYCODE_VOLUME_DOWN));
        assertEquals(KeyMap.SEEK_BACK, KeyMap.action(KeyEvent.KEYCODE_MEDIA_REWIND));
        assertEquals(KeyMap.SEEK_FWD, KeyMap.action(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD));
    }

    @Test
    public void mapsCarHeadUnitAndShoulderKeys() {
        assertEquals(KeyMap.NEXT, KeyMap.action(KeyEvent.KEYCODE_CHANNEL_UP));
        assertEquals(KeyMap.PREV, KeyMap.action(KeyEvent.KEYCODE_CHANNEL_DOWN));
        assertEquals(KeyMap.PREV, KeyMap.action(KeyEvent.KEYCODE_BUTTON_L1));
        assertEquals(KeyMap.NEXT, KeyMap.action(KeyEvent.KEYCODE_BUTTON_R1));
        assertEquals(KeyMap.PLAY_PAUSE, KeyMap.action(KeyEvent.KEYCODE_BUTTON_START));
    }

    @Test
    public void navigationKeysAreNotHijacked() {
        assertEquals(KeyMap.NONE, KeyMap.action(KeyEvent.KEYCODE_DPAD_UP));
        assertEquals(KeyMap.NONE, KeyMap.action(KeyEvent.KEYCODE_DPAD_LEFT));
        assertEquals(KeyMap.NONE, KeyMap.action(KeyEvent.KEYCODE_DPAD_RIGHT));
        assertEquals(KeyMap.NONE, KeyMap.action(KeyEvent.KEYCODE_BACK));
        assertEquals(KeyMap.NONE, KeyMap.action(KeyEvent.KEYCODE_MENU));
    }

    @Test
    public void everyMappedKeyResolvesToAnAction() {
        for (Integer key : KeyMap.mappedKeys()) {
            assertTrue("key " + key + " should map", KeyMap.action(key.intValue()) != KeyMap.NONE);
        }
    }

    @Test
    public void describeListsMapping() {
        String text = KeyMap.describe();
        assertTrue(text.contains("KEYCODE_MEDIA_NEXT"));
        assertTrue(text.contains("NEXT"));
        assertTrue(text.contains("KEYCODE_VOLUME_UP"));
    }

    @Test
    public void actionNamesAreStable() {
        assertEquals("NEXT", KeyMap.actionName(KeyMap.NEXT));
        assertEquals("PREV", KeyMap.actionName(KeyMap.PREV));
        assertEquals("NONE", KeyMap.actionName(KeyMap.NONE));
    }
}
