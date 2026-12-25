package com.ivantrj.glasslauncher;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * Fire OS protects its launcher, so it can't be disabled and stays the system
 * home. This service makes Glass the effective home screen instead:
 *  - the remote's Home button is consumed and opens Glass;
 *  - whenever the Amazon launcher comes to the front anyway (after boot, or when
 *    an app exits), Glass is brought straight back on top.
 * Event-driven only: it receives window changes from the Amazon launcher's
 * package and key events, and does nothing in between.
 */
public class HomeButtonService extends AccessibilityService {

    private static final String AMAZON_LAUNCHER = "com.amazon.tv.launcher";
    // Settings, the side menu and Alexa search results live in the same package
    // (MainSettingsActivity, NavigationActivity...): only the home screen itself redirects.
    private static final String AMAZON_HOME = "com.amazon.tv.launcher.ui.HomeActivity_vNext";
    // Fire OS opens some settings by passing through its home screen first: wait a little, and let
    // the settings window cancel. A busy TV needs seconds for that, so wait longer when Glass itself asked.
    private static final long SETTLE_MS = 300, PATIENT_MS = 4000;
    private static volatile long settingsAsked = -PATIENT_MS;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable redirect = this::openGlass;
    private long lastLaunch;

    /** Glass is opening a settings screen: do not take the way there for a press on Home. */
    static void expectSettings() { settingsAsked = SystemClock.uptimeMillis(); }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        if (event.getKeyCode() != KeyEvent.KEYCODE_HOME) return false;
        if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) openGlass();
        return true; // swallow both down and up so Fire OS never sees Home
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || event.getPackageName() == null) return;
        handler.removeCallbacks(redirect); // whatever came, it is in front now
        if (AMAZON_LAUNCHER.contentEquals(event.getPackageName()) && AMAZON_HOME.contentEquals(String.valueOf(event.getClassName()))) {
            long left = settingsAsked + PATIENT_MS - SystemClock.uptimeMillis();
            handler.postDelayed(redirect, Math.max(SETTLE_MS, left));
        }
    }

    private void openGlass() {
        handler.removeCallbacks(redirect);
        settingsAsked = -PATIENT_MS;
        long now = SystemClock.uptimeMillis();
        if (now - lastLaunch < 600) return; // one launch per Home press / launcher flash
        lastLaunch = now;
        startActivity(new Intent(this, HomeActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
    }

    @Override public void onInterrupt() {}
}
