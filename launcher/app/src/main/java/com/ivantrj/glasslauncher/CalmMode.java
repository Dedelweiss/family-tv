package com.ivantrj.glasslauncher;

import android.content.SharedPreferences;
import android.os.Handler;

/**
 * After a few idle minutes the home screen comes to rest: the apps sink and only the
 * stage stays. The first key wakes it and is not passed on. One delayed callback, reset
 * on each key: no polling.
 */
final class CalmMode {

    interface Host {
        void rest();
        void wakeUp();
    }

    private static final long IDLE_MS = 3 * 60_000;

    private final Host host;
    private final Handler main;
    private final SharedPreferences prefs;
    private final Runnable sleep = this::sleep;
    private boolean calm, running;

    CalmMode(Host host, Handler main, SharedPreferences prefs) {
        this.host = host;
        this.main = main;
        this.prefs = prefs;
    }

    boolean enabled() { return prefs.getBoolean("calm", true); }

    void setEnabled(boolean on) {
        prefs.edit().putBoolean("calm", on).apply();
        schedule();
    }

    void start() {
        running = true;
        schedule();
    }

    void stop() {
        running = false;
        main.removeCallbacks(sleep);
        if (calm) wake();
    }

    /** Call on every key. True when the key only woke the screen and must go no further. */
    boolean onKey() {
        boolean was = calm;
        if (calm) wake();
        schedule();
        return was;
    }

    /** From the menu: rest now, even when resting by itself is off. */
    void sleepNow() {
        main.removeCallbacks(sleep);
        sleep();
    }

    private void schedule() {
        main.removeCallbacks(sleep);
        if (running && enabled()) main.postDelayed(sleep, IDLE_MS);
    }

    private void sleep() {
        if (calm) return;
        calm = true;
        host.rest();
    }

    private void wake() {
        calm = false;
        host.wakeUp();
    }
}
