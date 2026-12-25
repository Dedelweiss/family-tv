package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The photos of a game, fetched one after the other from Wikimedia while the family plays. Some stay on the TV
 * for the next game, and for a day without internet. Nothing but the address of the photo is asked for.
 */
final class GeoPhotos extends GeoSource {

    private static final String FOLDER = "photos-geo";
    private static final int AHEAD = 2, SPARE = 10, MAX_BYTES = 12 * 1024 * 1024; // two pictures in memory are enough for a small TV

    private final PhotoStore store;
    private final GeoDeck deck;
    private final List<GeoSpot> spots;
    private final boolean world; // France is one country, not a hundred departments
    private final Listener listener;
    private final Random random = new Random();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayDeque<Ready> ready = new ArrayDeque<>();
    private final List<GeoSpot> taken = new ArrayList<>(); // main thread
    private boolean busy;
    private volatile boolean closed;

    GeoPhotos(Context context, List<GeoSpot> spots, boolean world, Listener listener) {
        this.spots = spots;
        this.world = world;
        this.listener = listener;
        store = new PhotoStore(context.getFilesDir(), FOLDER);
        deck = new GeoDeck(new File(context.getFilesDir(), "geo-seen.txt"));
    }

    static List<GeoSpot> world(Context context) {
        List<String> lines = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(context.getAssets().open("geo/photos.txt"), StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) lines.add(line);
        } catch (IOException ignored) { // shipped with the app
        }
        return GeoSpot.read(lines);
    }

    @Override
    Ready take() {
        Ready r = ready.poll();
        if (r != null) deck.shown(r.spot);
        fetch();
        return r;
    }

    @Override
    void refuse(GeoSpot s) { deck.refuse(s); }

    /** The same places may come again in a new game, if there are no others. */
    @Override
    void restart() {
        taken.clear();
        for (Ready r : ready) taken.add(r.spot);
        fetch();
    }

    @Override
    void fetch() {
        if (busy || closed || ready.size() >= AHEAD) return;
        busy = true;
        List<GeoSpot> mine = new ArrayList<>(taken);
        GeoSpot spot = deck.pick(spots, mine, world, random);
        if (spot != null) mine.add(spot);
        Set<String> stored = store.names();
        List<GeoSpot> here = new ArrayList<>();
        for (GeoSpot s : spots) if (s.file == null && stored.contains(name(s))) here.add(s);
        GeoSpot instead = deck.pick(here, mine, world, random); // without internet
        worker.execute(() -> get(spot, instead));
    }

    private void get(GeoSpot spot, GeoSpot instead) {
        GeoSpot got = spot;
        Bitmap picture = null;
        boolean trouble = spot == null;
        try {
            if (spot != null) picture = picture(spot);
        } catch (IOException e) {
            Log.w("GlassGeo", e.getClass().getSimpleName() + " " + (e.getClass() == IOException.class ? e.getMessage() : "")); // a code, never an address
            got = instead;
            if (instead != null) picture = Wallpaper.decode(new File(folder(), name(instead)).getPath(), Look.W);
            trouble = picture == null;
        }
        GeoSpot shown = got;
        Bitmap bmp = picture;
        boolean none = trouble;
        main.post(() -> {
            busy = false;
            if (closed) return;
            if (shown != null) taken.add(shown); // also one that is gone from Commons: it is not asked for again in this game
            if (bmp != null) ready.add(new Ready(shown, bmp));
            if (bmp != null || none) listener.onGeoPlace(none);
            if (!none) fetch();
        });
    }

    private File folder() { return store.folder(); }

    private static String name(GeoSpot s) { return Integer.toHexString(s.title.hashCode()) + ".jpg"; }

    /** Null when the photo is no longer there. */
    private Bitmap picture(GeoSpot s) throws IOException {
        if (s.file != null) return Wallpaper.decode(s.file.getPath(), Look.W);
        File kept = new File(folder(), name(s));
        if (!kept.isFile()) {
            byte[] data = download(s.url());
            if (data == null || !store.add(name(s), data)) return null;
            tidy(kept);
        }
        return Wallpaper.decode(kept.getPath(), Look.W);
    }

    /** The oldest go; those left are for a day without internet. */
    private void tidy(File fresh) {
        List<File> files = store.list();
        files.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (int i = SPARE; i < files.size(); i++) if (!files.get(i).equals(fresh)) store.remove(files.get(i).getName());
    }

    private static byte[] download(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setRequestProperty("User-Agent", "tv-photo-game/1.0");
            c.setConnectTimeout(8000);
            c.setReadTimeout(15_000);
            int code = c.getResponseCode();
            if (code == 404 || code == 400 || code == 410) return null;
            if (code != 200) throw new IOException("" + code);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] b = new byte[16_384];
                for (int n; (n = in.read(b)) > 0; ) {
                    out.write(b, 0, n);
                    if (out.size() > MAX_BYTES) return null;
                }
            }
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }

    @Override
    void close() {
        closed = true;
        worker.shutdownNow();
        ready.clear();
    }

    /** The photos of the journey that can be placed: by the name written under them if it is known, else by the step of that day. */
    static List<GeoSpot> journey(Context context) {
        List<GeoSpot> out = new ArrayList<>();
        Trip trip = TripActivity.read(context.getFilesDir());
        if (trip == null) return out;
        Trip.Stop first = trip.stops.get(0);
        android.content.SharedPreferences known = context.getSharedPreferences("places", Context.MODE_PRIVATE);
        Set<String> done = new HashSet<>();
        for (TripPhoto p : TripPhoto.since(context.getFilesDir(), first.from.atStartOfDay(first.zone).toInstant().toEpochMilli())) {
            int i = trip.at(p.taken);
            if (i < 0 || !done.add(p.file.getName())) continue;
            Trip.Stop s = trip.stops.get(i);
            String told = Trip.told(p.caption), row = told == null ? null : known.getString(told, null);
            WeatherData.City city = row == null || !Cities.valid(row) ? null : WeatherData.parse(new String[] {row}).get(0);
            out.add(city != null ? GeoSpot.own(p.file, city.latitude, city.longitude, city.name) : GeoSpot.own(p.file, s.lat, s.lon, s.name));
        }
        return out;
    }
}
