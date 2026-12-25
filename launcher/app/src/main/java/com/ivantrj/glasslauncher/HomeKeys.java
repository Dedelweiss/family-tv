package com.ivantrj.glasslauncher;

import android.view.KeyEvent;

/**
 * Turns remote key events into home screen actions. OK acts on release, so holding it
 * half a second opens the tile's menu instead. The first key after calm mode only
 * wakes the screen. An open panel, menu or a tile being moved gets the keys first.
 */
final class HomeKeys {

    interface Host {
        boolean wake();              // true when the key only woke the screen from calm mode
        boolean modalKey(int key);   // panel, menu or move mode; true when one of them took the key
        void move(int key);          // a D-pad direction or Back
        void select();               // a short press on OK
        void longSelect();           // OK held, or the Menu button
    }

    private static final long LONG_PRESS_MS = 500;

    private final Host host;
    private int swallowUntilUp = -1;
    private boolean selectDown, longFired;

    HomeKeys(Host host) { this.host = host; }

    /** True when the event was used. */
    boolean dispatch(KeyEvent event) {
        int key = event.getKeyCode();
        if (!handles(key)) return false;
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN, first = down && event.getRepeatCount() == 0;
        if (swallowUntilUp == key) {
            if (!down) swallowUntilUp = -1;
            return true;
        }
        if (first && host.wake()) {
            swallowUntilUp = key; // its repeats and its release belong to the wake-up
            return true;
        }
        if (down && host.modalKey(key)) {
            // Held arrows keep repeating in a menu; OK, Menu and Back act once per press
            if (first && !isArrow(key)) swallowUntilUp = key;
            return true;
        }
        if (isSelect(key)) {
            select(event, first, down);
        } else if (down && key == KeyEvent.KEYCODE_MENU) {
            if (first) host.longSelect();
        } else if (down) {
            host.move(key);
        }
        return true;
    }

    private void select(KeyEvent event, boolean first, boolean down) {
        if (first) {
            selectDown = true;
            longFired = false;
        } else if (down) {
            boolean held = event.isLongPress() || event.getEventTime() - event.getDownTime() >= LONG_PRESS_MS;
            if (selectDown && !longFired && held) {
                longFired = true;
                swallowUntilUp = event.getKeyCode(); // the rest of this press must not pick a menu row
                host.longSelect();
            }
        } else {
            if (selectDown && !longFired) host.select();
            selectDown = false;
        }
    }

    private static boolean isArrow(int key) {
        return key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT
                || key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN;
    }

    private static boolean isSelect(int key) {
        return key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                || key == KeyEvent.KEYCODE_NUMPAD_ENTER || key == KeyEvent.KEYCODE_BUTTON_A;
    }

    private static boolean handles(int key) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_MENU:
                return true;
            default:
                return isSelect(key);
        }
    }
}
