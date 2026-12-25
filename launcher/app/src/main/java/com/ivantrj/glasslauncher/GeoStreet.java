package com.ivantrj.glasslauncher;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * The walks of « Où est-ce ? »: the TV picks a place, the phones ask Google for the nearest street, the first
 * answer is where everyone starts. Nothing from Google is kept: neither the views nor where they were taken.
 */
final class GeoStreet extends GeoSource {

    static final String PANO = "[\\w-]{8,200}";
    static final int REACH = 2000; // metres around the place
    private static final int MOST_TRIES = 40;
    private static final float PATIENCE = 8000;
    private static final int SILENCES = 3; // then the family is told

    private final Walks walks;
    private final GeoDeck deck;
    private final List<GeoSpot> spots, taken = new ArrayList<>();
    private final boolean world;
    private final Listener listener;
    private final Random random = new Random();
    private final Handler main = new Handler(Looper.getMainLooper());
    final double[] walked; // metres since the start, by player
    private GeoSpot sought;
    private Ready found;
    private String pano; // where the round starts
    private int id, tries, silences;
    private float waited;
    private boolean closed;
    private GeoWatch watch; // the views on the TV, or null
    String trouble = "";

    GeoStreet(Context context, Walks walks, List<GeoSpot> spots, boolean world, int players, Listener listener) {
        this.walks = walks;
        this.spots = spots;
        this.world = world;
        this.listener = listener;
        walked = new double[players];
        deck = new GeoDeck(new File(context.getFilesDir(), "geo-walked.txt"));
    }

    /** With few enough walkers, the TV shows what each one sees. */
    void watch(Context context, String origin) { if (walked.length <= GeoWatch.MOST) watch = new GeoWatch(context, origin, walks, walked.length); }

    /** Null when the TV shows the roads instead. */
    GeoWatch watch() { return watch != null && watch.works() ? watch : null; }

    @Override
    Ready take() {
        Ready r = found;
        found = null;
        if (r == null) fetch();
        else {
            deck.shown(r.spot);
            Arrays.fill(walked, 0);
        }
        return r;
    }

    @Override
    void refuse(GeoSpot s) { deck.refuse(s); }

    @Override
    void restart() { taken.clear(); }

    @Override
    void fetch() {
        if (sought != null || closed) return;
        tries = silences = 0;
        next();
    }

    private void next() {
        sought = null;
        waited = 0;
        if (walks.left() == 0) {
            stop(walks.monthOver() ? "Les vues gratuites du mois sont toutes utilisées. La balade revient le mois prochain, les photos marchent toujours." : "Assez marché pour aujourd'hui : la limite du jour est atteinte. La balade revient demain matin, les photos marchent toujours.");
            return;
        }
        GeoSpot s = ++tries > MOST_TRIES ? null : deck.pick(spots, taken, world, random);
        if (s == null) {
            stop("Aucune rue à visiter n'a été trouvée. Essayez un autre terrain.");
            return;
        }
        id++;
        taken.add(s);
        sought = s;
    }

    private void stop(String why) {
        sought = null;
        trouble = why;
        main.post(() -> { if (!closed) listener.onGeoPlace(true); });
    }

    /** While the place is awaited: a phone may have gone, or have no internet. */
    void step(float dt) {
        if (sought == null || (waited += dt) < PATIENCE) return;
        if (++silences < SILENCES) next();
        else stop("Google Street View ne répond pas. Vérifiez l'internet des téléphones.");
    }

    /** True when the message was about the walk. */
    boolean onPhone(int player, JSONObject m) {
        switch (m.optString("t")) {
            case "found": if (sought != null && m.optInt("id") == id) found(m.optString("pano"), m.optDouble("lat"), m.optDouble("lon")); return true;
            case "none": if (sought != null && m.optInt("id") == id) { deck.refuse(sought); next(); } return true;
            case "opened": walks.count(); return true;
            case "spent": walks.spent(); next(); return true;
            case "walked": if (m.optDouble("m") >= 0) walked[player] = Math.min(m.optDouble("m"), 1e6); return true;
            case "look": if (watch != null) watch.look(player, m); return true;
            default: return false;
        }
    }

    private void found(String at, double lat, double lon) {
        if (!at.matches(PANO) || !(GeoGame.distance(lat, lon, sought.lat, sought.lon) * 1000 <= REACH * 1.1)) { // a phone is never trusted
            next();
            return;
        }
        pano = at;
        found = new Ready(sought.seen(lat, lon), null);
        sought = null;
        listener.onGeoPlace(false);
    }

    /** What the phone needs to look for the place, then to walk there. The key only goes to those who have the code. */
    JSONObject view(boolean walking) throws JSONException {
        JSONObject v = new JSONObject().put("key", walks.key);
        if (walking) return v.put("pano", pano).put("id", id);
        return sought == null ? v : v.put("seek", new JSONObject().put("id", id).put("lat", sought.lat).put("lon", sought.lon).put("reach", REACH));
    }

    @Override
    void close() {
        closed = true;
        if (watch != null) watch.close();
    }
}
