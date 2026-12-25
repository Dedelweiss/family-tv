package com.ivantrj.glasslauncher;

import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * The photos of the theme the family asked for: found once, then fetched little by little while the
 * home screen shows. theme.json keeps what is left to fetch, and who took each photo.
 */
final class ThemePhotos {

    interface Listener {
        /** {@code first}: the photos of the former theme have just gone. */
        void onThemePhotos(boolean first);
    }

    static final int MOST = 40;
    private static final int ENOUGH = 15, FEW = 8, MAX_BYTES = 12 * 1024 * 1024;
    /** Wikimedia lets a visitor without a name search ten times a minute. Photos are not counted: one at a time, and slowly. */
    private static final int A_MINUTE = 9;
    private static final long MINUTE = 61_000, PAUSE = 2000, LATER = 2 * 60_000;

    private static final class Refused extends IOException {}

    private final PhotoStore store;
    private final File file;
    private final Handler main;
    private final Listener listener;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ArrayDeque<Long> asked = new ArrayDeque<>(); // worker only
    private volatile int job;
    private volatile JSONObject theme; // replaced, never changed
    private boolean busy;              // main thread
    private long retryAt;

    ThemePhotos(File filesDir, Handler main, Listener listener) {
        store = new PhotoStore(filesDir, "photos-theme");
        file = new File(filesDir, "theme.json");
        this.main = main;
        this.listener = listener;
        theme = read();
    }

    PhotoStore store() { return store; }

    String name() { return theme.optString("name"); }

    /** The last themes, "Q146|Chat|Cat", the current one first. */
    List<ThemeSearch.Subject> recent() {
        List<ThemeSearch.Subject> out = new ArrayList<>();
        JSONArray all = theme.optJSONArray("recent");
        for (int i = 0; all != null && i < all.length(); i++) {
            String[] s = all.optString(i).split("\\|", 3);
            if (s.length == 3) out.add(new ThemeSearch.Subject(s[0], s[1], s[2], ""));
        }
        return out;
    }

    boolean fetching() { return busy; }

    String credit(File photo) {
        JSONObject credits = theme.optJSONObject("credits");
        return credits == null ? "" : credits.optString(photo.getName());
    }

    // ---------------------------------------------------------------- asking

    /** What the name may mean; null without an answer. */
    void subjects(String name, Consumer<List<ThemeSearch.Subject>> then) {
        int mine = ++job;
        busy = true;
        worker.execute(() -> {
            List<ThemeSearch.Subject> found = null;
            try {
                found = ThemeSearch.subjects(name, json(ThemeSearch.subjects(name), mine));
            } catch (IOException | JSONException e) {
                Log.w("GlassTheme", e.getClass().getSimpleName());
            }
            List<ThemeSearch.Subject> result = found;
            main.post(() -> {
                if (job != mine) return;
                busy = false;
                then.accept(result);
            });
        });
    }

    /** {@code told} gets how many photos were found, or -1 without an answer. The former ones stay until the first arrives. */
    void choose(ThemeSearch.Subject s, Consumer<Integer> told) {
        int mine = ++job;
        busy = true;
        worker.execute(() -> {
            int n = -1;
            try {
                List<ThemeSearch.Picture> found = find(s, mine);
                n = found.size();
                if (n > 0) save(begin(s, found));
            } catch (IOException | JSONException e) {
                Log.w("GlassTheme", e.getClass().getSimpleName());
            }
            int count = n;
            main.post(() -> {
                if (job != mine) return;
                busy = false;
                told.accept(count);
                if (count > 0) resume();
            });
        });
    }

    /** The best first, then the article's, then the others; words that are no subject go to Openverse. */
    private List<ThemeSearch.Picture> find(ThemeSearch.Subject s, int mine) throws IOException, JSONException {
        List<ThemeSearch.Picture> all = new ArrayList<>();
        if (!s.id.isEmpty()) {
            List<ThemeSearch.Picture> good = ThemeSearch.commons(json(ThemeSearch.showing(s.id, true), mine));
            add(all, ThemeSearch.about(s, good));
            // few good ones: those that people chose for the article come before the ones nobody judged
            if (all.size() < ENOUGH) add(all, ThemeSearch.commons(json(ThemeSearch.article(s.name), mine)));
            if (all.size() < FEW) {
                List<ThemeSearch.Picture> others = ThemeSearch.commons(json(ThemeSearch.showing(s.id, false), mine));
                add(all, ThemeSearch.about(s, others));
                if (all.size() < ENOUGH) add(all, good); // it is in them, among other things
                if (all.size() < ENOUGH) add(all, others);
            }
        }
        if (all.size() < FEW) { // Openverse only answers ten times a day
            try {
                add(all, ThemeSearch.openverse(json(ThemeSearch.words(s.name.replaceAll(" ?\\(.*", "")), mine)));
            } catch (IOException e) {
                if (all.isEmpty()) throw e;
            }
        }
        Log.i("GlassTheme", all.size() + " photos");
        return all.subList(0, Math.min(MOST, all.size()));
    }

    private static void add(List<ThemeSearch.Picture> all, List<ThemeSearch.Picture> more) {
        Collections.shuffle(more); // choosing the same theme again brings others
        for (ThemeSearch.Picture p : more) if (all.stream().noneMatch(o -> o.url.equals(p.url))) all.add(p);
    }

    private JSONObject begin(ThemeSearch.Subject s, List<ThemeSearch.Picture> found) throws JSONException {
        JSONArray left = new JSONArray(), recent = new JSONArray().put(s.id + "|" + s.name + "|" + s.english);
        for (ThemeSearch.Picture p : found) left.put(new JSONObject().put("url", p.url).put("credit", p.credit));
        for (ThemeSearch.Subject r : recent()) if (!r.name.equals(s.name) && recent.length() < 5) recent.put(r.id + "|" + r.name + "|" + r.english);
        return new JSONObject().put("name", s.name).put("batch", "" + System.currentTimeMillis()).put("left", left).put("recent", recent)
                .put("credits", theme.optJSONObject("credits") == null ? new JSONObject() : theme.optJSONObject("credits"));
    }

    // ---------------------------------------------------------------- fetching

    /** Carries on where it stopped; also called every minute. */
    void resume() {
        JSONArray left = theme.optJSONArray("left");
        if (busy || left == null || left.length() == 0 || SystemClock.elapsedRealtime() < retryAt) return;
        int mine = ++job;
        busy = true;
        worker.execute(() -> {
            boolean fine = true;
            try {
                while (job == mine && theme.getJSONArray("left").length() > 0) {
                    next(mine);
                    for (long end = SystemClock.elapsedRealtime() + PAUSE; job == mine && SystemClock.elapsedRealtime() < end; ) SystemClock.sleep(100);
                }
            } catch (IOException | JSONException e) {
                Log.w("GlassTheme", e.getClass().getSimpleName());
                fine = job != mine;
            }
            boolean ok = fine;
            main.post(() -> {
                if (job != mine) return;
                busy = false;
                retryAt = ok ? 0 : SystemClock.elapsedRealtime() + LATER;
            });
        });
    }

    /** A photo that cannot be read is left out; a refusal or a lost network stops everything until later. */
    private void next(int mine) throws IOException, JSONException {
        JSONObject now = new JSONObject(theme.toString()), p = now.getJSONArray("left").getJSONObject(0);
        String batch = now.getString("batch"), name = batch + "-" + String.format(Locale.ROOT, "%03d", now.getJSONArray("left").length()) + ".jpg";
        byte[] data = get(p.getString("url"), mine);
        if (job != mine) return;
        now.getJSONArray("left").remove(0);
        boolean stored = data != null && store.add(name, data), first = false;
        if (stored) {
            now.getJSONObject("credits").put(name, p.getString("credit"));
            for (String old : store.names()) {
                if (old.startsWith(batch)) continue;
                store.remove(old);
                now.getJSONObject("credits").remove(old);
                first = true;
            }
            first |= store.count() == 1;
        }
        save(now);
        boolean start = first;
        if (stored) main.post(() -> listener.onThemePhotos(start));
    }

    /** Leaving the home screen: a film must not share the Wi-Fi with a download. */
    void stop() {
        job++;
        busy = false;
    }

    // ---------------------------------------------------------------- network and file

    private JSONObject json(String url, int mine) throws IOException, JSONException {
        if (!url.startsWith("https://api.openverse.org/")) waitTurn(mine);
        byte[] body = get(url, mine);
        if (body == null) throw new IOException();
        JSONObject o = new JSONObject(new String(body, StandardCharsets.UTF_8));
        if (o.has("error")) throw new IOException(); // Commons answers 200 when it is too busy
        return o;
    }

    /** Null when there is nothing there. Nothing but the address is sent, with a name that says what asks. */
    private byte[] get(String url, int mine) throws IOException {
        if (job != mine) throw new IOException();
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setRequestProperty("User-Agent", "tv-slideshow/1.0");
            c.setConnectTimeout(8000);
            c.setReadTimeout(20_000);
            int code = c.getResponseCode();
            if (code == 429 || code == 403 || code >= 500) throw new Refused();
            if (code != 200) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] b = new byte[16_384];
                for (int n; (n = in.read(b)) > 0; ) {
                    out.write(b, 0, n);
                    if (out.size() > MAX_BYTES) return null;
                    if (job != mine) throw new IOException();
                }
            }
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }

    private void waitTurn(int mine) {
        while (job == mine) {
            while (!asked.isEmpty() && SystemClock.elapsedRealtime() - asked.peek() >= MINUTE) asked.poll();
            if (asked.size() < A_MINUTE) break;
            SystemClock.sleep(200);
        }
        asked.add(SystemClock.elapsedRealtime());
    }

    private JSONObject read() {
        try {
            return new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        } catch (IOException | JSONException e) {
            return new JSONObject();
        }
    }

    private void save(JSONObject now) throws IOException {
        File part = new File(file.getPath() + ".part");
        Files.write(part.toPath(), now.toString().getBytes(StandardCharsets.UTF_8));
        if (!part.renameTo(file)) throw new IOException();
        theme = now;
    }
}
