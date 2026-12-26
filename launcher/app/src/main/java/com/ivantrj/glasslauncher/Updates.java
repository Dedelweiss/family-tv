package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.widget.LinearLayout;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tells when a newer version is out. Once a day at most, while the home screen shows, the TV asks GitHub where its
 * latest release is: no account, nothing about the household. It never downloads anything: updating stays a choice.
 */
final class Updates {

    static final String PAGE = "https://github.com/Dedelweiss/family-tv/releases/latest";
    private static final Pattern TAG = Pattern.compile(".*/releases/tag/v?(\\d{1,4}(?:\\.\\d{1,4}){0,3})");
    private static final String LATEST = "update_latest", ASKED = "update_asked";
    private static final long EVERY = 24 * 60 * 60_000L;

    private final Context context;
    private final SharedPreferences prefs;
    private final ExecutorService io;
    private final Handler main;

    Updates(Context context, SharedPreferences prefs, ExecutorService io, Handler main) {
        this.context = context;
        this.prefs = prefs;
        this.io = io;
        this.main = main;
    }

    /** The version to install, or "" when this one is up to date. */
    String waiting() {
        String latest = prefs.getString(LATEST, "");
        return newer(latest, installed()) ? latest : "";
    }

    private String installed() {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e); // it is this very app
        }
    }

    /** {@code found} runs on the main thread, once a day, while a newer version waits. */
    void askIfStale(Consumer<String> found) {
        long age = System.currentTimeMillis() - prefs.getLong(ASKED, 0);
        if (age >= 0 && age < EVERY) return;
        prefs.edit().putLong(ASKED, System.currentTimeMillis()).apply(); // a failure waits for tomorrow too
        io.execute(() -> {
            try {
                String latest = latest(PAGE);
                if (latest.isEmpty()) return;
                prefs.edit().putString(LATEST, latest).apply();
                main.post(() -> { if (!waiting().isEmpty()) found.accept(latest); });
            } catch (IOException ignored) { // tomorrow
            }
        });
    }

    /** The page of the latest release sends on to its version: the address is enough. */
    static String latest(String page) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(page).openConnection();
        try {
            c.setRequestMethod("HEAD");
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            String to = c.getHeaderField("Location");
            Matcher m = TAG.matcher(to == null ? "" : to);
            return m.matches() ? m.group(1) : "";
        } finally {
            c.disconnect();
        }
    }

    /** 1.10 comes after 1.9, and 1.2 is 1.2.0. */
    static boolean newer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        if (a.isEmpty()) return false;
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = (i < x.length ? Integer.parseInt(x[i]) : 0) - (i < y.length ? Integer.parseInt(y[i]) : 0);
            if (d != 0) return d > 0;
        }
        return false;
    }

    /** Where to get it, and how. */
    Panel.Content panel() {
        return () -> {
            LinearLayout box = PanelViews.column(context);
            box.addView(PanelViews.text(context, "Version " + waiting() + " disponible", 28, PanelViews.WORDS));
            box.addView(PanelViews.qr(context, PAGE));
            box.addView(PanelViews.text(context, "Scannez pour voir ce qui change", 17, PanelViews.WORDS));
            box.addView(PanelViews.text(context, "Pour l'installer : téléchargez family-tv.zip sur l'ordinateur,", 15, PanelViews.QUIET));
            box.addView(PanelViews.text(context, "puis relancez install.py. Vos réglages et vos classements restent.", 15, PanelViews.QUIET));
            box.addView(PanelViews.text(context, "Ici : version " + installed() + "  ·  Retour pour fermer", 16, PanelViews.QUIET));
            return box;
        };
    }
}
