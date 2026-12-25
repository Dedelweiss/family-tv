package com.ivantrj.glasslauncher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Finds launchable apps and splits them into the dock and the grid. Runs off the main thread. */
final class AppLoader {

    /** Package name of the tile that opens the family games; it moves and hides like an app. */
    static final String GAMES_TILE = "glass:games";

    private static final int NEUTRAL = 0xFF8FA79B;

    /** Names and colours people know; for any other app both come from its own label and banner. */
    private static final Map<String, String[]> BRANDS = new HashMap<>();
    static {
        String[][] known = {{"com.netflix.ninja", "Netflix", "#B5121B"}, {"com.amazon.firebat", "Prime Video", "#1273B8"},
                {"com.amazon.firetv.youtube", "YouTube", "#EA2A1C"}, {"com.canal.android.canal", "Canal+", "#FFF4E0"},
                {"com.stremio.one", "Stremio", "#6F51CF"}, {"com.disney.disneyplus", "Disney+", "#173A8F"},
                {"com.apple.atve.amazon.appletv", "Apple TV", "#FFF4E0"}, {"com.spotify.tv.android", "Spotify", "#1DB954"},
                {"tv.arte.plus7", "arte", "#F0532A"}, {"tv.molotov.app", "Molotov", "#F2C200"}, {"tv.pluto.android", "Pluto TV", "#FFE600"}};
        for (String[] k : known) BRANDS.put(k[0], new String[] {k[1], k[2]});
    }

    static final class Result {
        final List<AppInfo> dock = new ArrayList<>();
        final List<AppInfo> grid = new ArrayList<>();
        final List<AppInfo> hidden = new ArrayList<>(); // hidden by the household, sorted
    }

    static Result load(Context context) {
        PackageManager pm = context.getPackageManager();
        Map<String, ActivityInfo> activities = new LinkedHashMap<>();
        // TV (leanback) activities win over phone-style ones from the same package
        collect(pm, Intent.CATEGORY_LEANBACK_LAUNCHER, activities);
        collect(pm, Intent.CATEGORY_LAUNCHER, activities);
        addComponents(context, pm, activities);
        activities.remove(context.getPackageName());
        for (String pkg : context.getResources().getStringArray(R.array.hidden_packages)) activities.remove(pkg);

        Map<String, AppInfo> apps = new LinkedHashMap<>();
        for (ActivityInfo ai : activities.values()) {
            AppInfo app = toApp(pm, ai);
            if (app != null) apps.put(app.packageName, app);
        }
        apps.put(GAMES_TILE, ownTile(context, GAMES_TILE, R.string.games, 0xFFEF4A26, GamesActivity.class));
        return split(context, apps);
    }

    private static Result split(Context context, Map<String, AppInfo> apps) {
        Result result = new Result();
        for (String pkg : UserApps.hidden(context)) {
            AppInfo app = apps.remove(pkg);
            if (app != null) result.hidden.add(app);
        }
        for (String pkg : UserApps.dock(context)) {
            AppInfo app = apps.remove(pkg);
            if (app != null && result.dock.size() < UserApps.DOCK_SIZE) result.dock.add(app);
        }
        result.grid.addAll(apps.values());
        Collator collator = Collator.getInstance();
        result.grid.sort((a, b) -> {
            return own(a.packageName) != own(b.packageName) ? (own(a.packageName) ? -1 : 1) : collator.compare(a.label, b.label); // ours come first
        });
        result.hidden.sort((a, b) -> collator.compare(a.label, b.label));
        return result;
    }

    /** A tile that opens a screen of Glass, not an app of its own. */
    static boolean own(String pkg) { return pkg.startsWith("glass:"); }

    private static AppInfo ownTile(Context context, String tile, int title, int color, Class<?> screen) {
        Intent open = new Intent(context, screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        String name = context.getString(title);
        return new AppInfo(tile, name, name, color, open);
    }

    private static void addComponents(Context context, PackageManager pm, Map<String, ActivityInfo> out) {
        for (String flat : context.getResources().getStringArray(R.array.extra_components)) {
            ComponentName cn = ComponentName.unflattenFromString(flat);
            if (cn == null || out.containsKey(cn.getPackageName())) continue;
            try {
                out.put(cn.getPackageName(), pm.getActivityInfo(cn, 0));
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
    }

    private static void collect(PackageManager pm, String category, Map<String, ActivityInfo> out) {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(category);
        for (ResolveInfo ri : pm.queryIntentActivities(intent, 0)) {
            if (!out.containsKey(ri.activityInfo.packageName)) out.put(ri.activityInfo.packageName, ri.activityInfo);
        }
    }

    private static AppInfo toApp(PackageManager pm, ActivityInfo ai) {
        try {
            Intent launch = pm.getLeanbackLaunchIntentForPackage(ai.packageName);
            if (launch == null) launch = pm.getLaunchIntentForPackage(ai.packageName);
            if (launch == null && ai.exported) launch = new Intent(Intent.ACTION_MAIN).setClassName(ai.packageName, ai.name);
            if (launch == null) return null;
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            String label = String.valueOf(ai.loadLabel(pm));
            String[] brand = BRANDS.get(ai.packageName);
            if (brand != null) return new AppInfo(ai.packageName, label, brand[0], Color.parseColor(brand[1]), launch);
            Drawable picture = ai.loadBanner(pm);
            if (picture == null) picture = ai.applicationInfo.loadBanner(pm);
            if (picture == null) picture = ai.loadIcon(pm);
            return new AppInfo(ai.packageName, label, label, sampleColor(picture), launch);
        } catch (Exception e) {
            return null;
        }
    }

    /** Weighted mean of the colourful pixels, pushed to a bright, saturated colour. */
    static int sampleColor(Drawable d) {
        if (d == null) return NEUTRAL;
        Bitmap bmp = Bitmap.createBitmap(32, 18, Bitmap.Config.ARGB_8888);
        Rect old = new Rect(d.getBounds());
        d.setBounds(0, 0, 32, 18);
        d.draw(new Canvas(bmp));
        d.setBounds(old);
        double sx = 0, sy = 0, ss = 0, wsum = 0;
        float[] hsv = new float[3];
        for (int py = 0; py < 18; py++) {
            for (int px = 0; px < 32; px++) {
                int c = bmp.getPixel(px, py);
                float a = Color.alpha(c) / 255f;
                if (a < 0.5f) continue;
                Color.colorToHSV(c, hsv);
                double w = hsv[1] * hsv[2] * hsv[2] * a; // favour vivid, bright pixels
                double rad = Math.toRadians(hsv[0]);
                sx += Math.cos(rad) * w;
                sy += Math.sin(rad) * w;
                ss += hsv[1] * w;
                wsum += w;
            }
        }
        bmp.recycle();
        if (wsum < 8) return NEUTRAL; // a black and white banner
        float hue = (float) ((Math.toDegrees(Math.atan2(sy, sx)) + 360) % 360);
        float sat = (float) Math.max(0.55, Math.min(0.85, ss / wsum));
        return Color.HSVToColor(new float[] {hue, sat, 0.82f});
    }

    private AppLoader() {}
}
