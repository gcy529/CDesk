package com.c.launcher;

import android.view.InputDevice;

import java.util.ArrayList;
import java.util.List;

public final class InputDevices {

    private InputDevices() { }

    public static String describe() {
        StringBuilder sb = new StringBuilder();
        int[] ids = InputDevice.getDeviceIds();
        for (int id : ids) {
            InputDevice d = InputDevice.getDevice(id);
            if (d == null) continue;
            sb.append('#').append(id)
              .append(' ').append(d.getName())
              .append(" | ").append(sources(d.getSources()))
              .append(" | keyboard=").append(keyboardType(d.getKeyboardType()))
              .append('\n');
        }
        if (sb.length() == 0) sb.append("(no input devices)\n");
        return sb.toString();
    }

    public static String summary() {
        int[] ids = InputDevice.getDeviceIds();
        int dpad = 0;
        int touch = 0;
        int keyboard = 0;
        int gamepad = 0;
        for (int id : ids) {
            InputDevice d = InputDevice.getDevice(id);
            if (d == null) continue;
            int src = d.getSources();
            if (has(src, InputDevice.SOURCE_DPAD)) dpad++;
            if (has(src, InputDevice.SOURCE_TOUCHSCREEN)) touch++;
            if (has(src, InputDevice.SOURCE_KEYBOARD)) keyboard++;
            if (has(src, InputDevice.SOURCE_GAMEPAD)) gamepad++;
        }
        return "devices=" + ids.length + " dpad=" + dpad + " touch=" + touch
                + " keyboard=" + keyboard + " gamepad=" + gamepad;
    }

    public static int count() {
        return InputDevice.getDeviceIds().length;
    }

    public static boolean hasDpad() {
        int[] ids = InputDevice.getDeviceIds();
        for (int id : ids) {
            InputDevice d = InputDevice.getDevice(id);
            if (d != null && has(d.getSources(), InputDevice.SOURCE_DPAD)) return true;
        }
        return false;
    }

    private static boolean has(int sources, int flag) {
        return (sources & flag) == flag;
    }

    private static String sources(int src) {
        List<String> parts = new ArrayList<String>();
        if (has(src, InputDevice.SOURCE_DPAD)) parts.add("dpad");
        if (has(src, InputDevice.SOURCE_GAMEPAD)) parts.add("gamepad");
        if (has(src, InputDevice.SOURCE_JOYSTICK)) parts.add("joystick");
        if (has(src, InputDevice.SOURCE_TOUCHSCREEN)) parts.add("touchscreen");
        if (has(src, InputDevice.SOURCE_TOUCHPAD)) parts.add("touchpad");
        if (has(src, InputDevice.SOURCE_KEYBOARD)) parts.add("keyboard");
        if (has(src, InputDevice.SOURCE_CLASS_BUTTON)) parts.add("button");
        if (has(src, InputDevice.SOURCE_CLASS_POINTER)) parts.add("pointer");
        if (has(src, InputDevice.SOURCE_CLASS_POSITION)) parts.add("position");
        if (has(src, InputDevice.SOURCE_CLASS_TRACKBALL)) parts.add("trackball");
        if (parts.isEmpty()) parts.add("unknown");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    private static String keyboardType(int type) {
        if (type == InputDevice.KEYBOARD_TYPE_ALPHABETIC) return "alphabetic";
        if (type == InputDevice.KEYBOARD_TYPE_NON_ALPHABETIC) return "non-alphabetic";
        return "none";
    }
}
