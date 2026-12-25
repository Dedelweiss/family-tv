package com.ivantrj.glasslauncher;

import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;

/**
 * A full-screen overlay with one glass box in the middle (forecast, photo pairing).
 * It takes every key while open; Back closes it, and OK does too unless the content
 * handles it.
 */
final class Panel {

    interface Content {
        View view();
        /** True when the key was used; otherwise Back and OK close the panel. */
        default boolean onKey(int key) { return false; }
        default void onClosed() {}
    }

    private final View overlay;
    private final FrameLayout box;
    private Content content;

    Panel(View overlay, FrameLayout box) {
        this.overlay = overlay;
        this.box = box;
    }

    boolean isOpen() { return content != null; }

    void show(Content c) {
        close();
        content = c;
        box.removeAllViews();
        box.addView(c.view());
        overlay.setAlpha(0f);
        overlay.setVisibility(View.VISIBLE);
        overlay.animate().alpha(1f).setDuration(180).start();
    }

    void close() {
        if (content == null) return;
        Content c = content;
        content = null;
        overlay.animate().alpha(0f).setDuration(140).withEndAction(() -> {
            overlay.setVisibility(View.GONE);
            box.removeAllViews();
        }).start();
        c.onClosed();
    }

    void onKey(int key) {
        if (content.onKey(key)) return;
        if (key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_DPAD_CENTER
                || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_MENU) {
            close();
        }
    }
}
