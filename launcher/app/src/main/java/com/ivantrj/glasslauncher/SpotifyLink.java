package com.ivantrj.glasslauncher;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * What a linked Spotify account plays on any device: a phone, a speaker. The link is made on the
 * computer (tools/spotify.py) and kept in the private file spotify.json. Asks only while the home
 * screen shows: often during a song, rarely when nothing plays.
 */
final class SpotifyLink {

    static final class Track {
        String id = "", title = "", artist = "", picture = "";
        boolean playing;
        long left; // ms to the end of the song
    }

    private static final String TAG = "GlassSpotify", API = "https://api.spotify.com/v1/me/player/";
    private static final long PLAYING = 8_000, SILENT = 30_000, TROUBLE = 120_000, PAUSED = 5 * 60_000;

    private final File file;
    private final Handler main;
    private final Runnable changed;
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
    private final Runnable ask = this::ask;
    private boolean on;
    private String token = "";   // worker thread only, like the next one
    private long tokenEnds;
    private String pictureOf = "";
    private long played;         // last seen playing

    volatile Track track; // null when nothing plays; set on the main thread
    volatile Bitmap cover;

    SpotifyLink(File filesDir, Handler main, Runnable changed) {
        file = new File(filesDir, "spotify.json");
        this.main = main;
        this.changed = changed;
        worker.allowCoreThreadTimeOut(true);
    }

    void start() {
        on = file.isFile();
        main.removeCallbacks(ask);
        if (on) ask();
        else track = null;
    }

    void stop() {
        on = false;
        main.removeCallbacks(ask);
    }

    private void ask() {
        worker.execute(() -> {
            Track t = track; // a network hiccup does not take the song away
            long next = TROUBLE;
            try {
                t = read(call("GET", API + "currently-playing"));
                next = t == null || !t.playing ? SILENT : Math.max(1500, Math.min(PLAYING, t.left + 600));
            } catch (Exception e) { // never the message: it could hold the account's keys
                Log.w(TAG, e.getClass().getSimpleName() + (e instanceof LinkException ? ": " + e.getMessage() : ""));
            }
            if (t != null && next == TROUBLE && (t.left -= TROUBLE) < 0) t = null; // but not for ever
            Bitmap picture = picture(t);
            Track found = t;
            long wait = next;
            main.post(() -> show(found, picture, wait));
        });
    }

    private void show(Track t, Bitmap picture, long wait) {
        if (!on) return;
        if (t != null && t.playing) played = SystemClock.elapsedRealtime();
        else if (SystemClock.elapsedRealtime() - played > PAUSED || played == 0) t = null; // a song left in pause does not stay all evening
        boolean same = t == null ? track == null : track != null && track.id.equals(t.id) && track.playing == t.playing;
        track = t;
        cover = picture;
        if (!same) changed.run();
        main.removeCallbacks(ask);
        main.postDelayed(ask, wait);
    }

    void toggle() {
        Track t = track;
        if (t == null) return;
        t.playing = !t.playing; // seen at once, checked just after
        changed.run();
        String url = API + (t.playing ? "play" : "pause");
        worker.execute(() -> {
            try {
                call("PUT", url);
            } catch (Exception e) {
                Log.w(TAG, e.getClass().getSimpleName());
            }
            main.post(() -> {
                main.removeCallbacks(ask);
                if (on) main.postDelayed(ask, 900);
            });
        });
    }

    /** A song or an episode; null for silence, an advert, or something else. */
    static Track read(String answer) throws JSONException {
        if (answer.isEmpty()) return null;
        JSONObject all = new JSONObject(answer), item = all.optJSONObject("item");
        if (item == null) return null;
        Track t = new Track();
        t.id = item.optString("id");
        t.title = item.optString("name");
        t.playing = all.optBoolean("is_playing");
        t.left = Math.max(0, item.optLong("duration_ms") - all.optLong("progress_ms"));
        JSONArray artists = item.optJSONArray("artists");
        StringBuilder names = new StringBuilder();
        for (int i = 0; artists != null && i < artists.length(); i++) names.append(i > 0 ? ", " : "").append(artists.optJSONObject(i).optString("name"));
        JSONObject show = item.optJSONObject("show"), album = item.optJSONObject("album");
        t.artist = show != null ? show.optString("name") : names.toString();
        JSONArray images = item.optJSONArray("images");
        if (images == null && album != null) images = album.optJSONArray("images");
        for (int i = 0; images != null && i < images.length(); i++) { // the smallest one that is large enough
            JSONObject o = images.optJSONObject(i);
            if (t.picture.isEmpty() || o.optInt("width") >= 200) t.picture = o.optString("url");
        }
        return t.title.isEmpty() ? null : t;
    }

    // ---------------------------------------------------------------- the network

    private static final class LinkException extends IOException {
        LinkException(String message) { super(message); }
    }

    private Bitmap picture(Track t) {
        if (t == null || t.picture.isEmpty()) {
            pictureOf = "";
            return null;
        }
        if (t.picture.equals(pictureOf)) return cover;
        try {
            URL url = new URL(t.picture);
            if (!url.getProtocol().equals("https") || !(url.getHost().endsWith(".scdn.co") || url.getHost().endsWith(".spotifycdn.com"))) return null;
            byte[] data = bytes((HttpURLConnection) url.openConnection());
            pictureOf = t.picture;
            return BitmapFactory.decodeByteArray(data, 0, data.length);
        } catch (IOException e) {
            return null;
        }
    }

    private String call(String method, String url) throws IOException, JSONException {
        if (System.currentTimeMillis() > tokenEnds) renew();
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method);
        c.setRequestProperty("Authorization", "Bearer " + token);
        if (method.equals("PUT")) {
            c.setDoOutput(true);
            c.setFixedLengthStreamingMode(0);
        }
        return new String(bytes(c), StandardCharsets.UTF_8);
    }

    /** A new key for an hour; Spotify may also replace the lasting one. */
    private void renew() throws IOException, JSONException {
        JSONObject link = new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        HttpURLConnection c = (HttpURLConnection) new URL("https://accounts.spotify.com/api/token").openConnection();
        c.setDoOutput(true);
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.getOutputStream().write(("grant_type=refresh_token&client_id=" + URLEncoder.encode(link.getString("client"), "UTF-8")
                + "&refresh_token=" + URLEncoder.encode(link.getString("refresh"), "UTF-8")).getBytes(StandardCharsets.UTF_8));
        JSONObject o = new JSONObject(new String(bytes(c), StandardCharsets.UTF_8));
        String fresh = o.optString("refresh_token");
        if (!fresh.isEmpty() && !fresh.equals(link.getString("refresh"))) {
            File part = new File(file.getPath() + ".new"); // never half a file
            Files.write(part.toPath(), link.put("refresh", fresh).toString().getBytes(StandardCharsets.UTF_8));
            if (!part.renameTo(file)) throw new LinkException("link not saved");
        }
        token = o.getString("access_token");
        tokenEnds = System.currentTimeMillis() + (o.optLong("expires_in", 3600) - 60) * 1000;
    }

    private byte[] bytes(HttpURLConnection c) throws IOException {
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        try {
            int code = c.getResponseCode();
            if (code == 401) tokenEnds = 0;
            if (code / 100 != 2) throw new LinkException("answer " + code);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0 && out.size() < 2_000_000; ) out.write(b, 0, n);
            }
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }
}
