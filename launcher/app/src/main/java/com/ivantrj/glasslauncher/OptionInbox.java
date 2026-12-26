package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * The tutorials of the options, and where their keys are pasted. A key goes in and never comes out:
 * the page only learns whether an option is on. Nothing pasted is ever logged.
 */
final class OptionInbox extends CodeInbox {

    interface Listener {
        void onLinked(Option option);
        void onLocked();
    }

    private static final int MAX_BODY = 4096;
    private static final String NEXT_KEY = "relay_next", CSP = "Content-Security-Policy: default-src 'none'; script-src 'self'; style-src 'self'; font-src 'self'; connect-src 'self'; "
            + "base-uri 'none'; form-action 'none'; frame-ancestors 'none'\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\n";
    /** What is served, and nothing else. */
    private static final Map<String, String[]> FILES = new HashMap<>();

    static {
        FILES.put("/", new String[] {"options/index.html", "text/html; charset=utf-8"});
        FILES.put("/options.css", new String[] {"options/options.css", "text/css; charset=utf-8"});
        FILES.put("/options.js", new String[] {"options/options.js", "text/javascript; charset=utf-8"});
        FILES.put("/title.ttf", new String[] {"fonts/Anybody.ttf", "font/ttf"});
    }

    private final File dir;
    private final SharedPreferences kept;
    private String address = "";
    private volatile Listener listener;
    private SpotifyPairing spotify; // between its two steps

    OptionInbox(Context context) {
        super(context, MAX_BODY);
        dir = context.getFilesDir();
        kept = context.getSharedPreferences("options", Context.MODE_PRIVATE);
    }

    boolean start(InetAddress ip, Listener l) {
        listener = l;
        address = ip.getHostAddress();
        return open(ip);
    }

    @Override
    void stop() {
        listener = null;
        super.stop();
    }

    @Override
    void onLocked() {
        Listener l = listener;
        if (l != null) l.onLocked();
    }

    @Override
    void handle(HttpRequest req, OutputStream out) throws Exception {
        String[] file = req.method.equals("GET") ? FILES.get(req.path) : null;
        if (file != null) {
            reply(out, 200, file[1], asset(file[0]), CSP);
        } else if (req.path.equals("/info") && req.method.equals("GET")) {
            if (!refused(req, out)) reply(out, 200, "application/json", info().toString());
        } else if (req.path.equals("/save") && req.method.equals("POST")) {
            if (!refused(req, out)) save(req, out);
        } else {
            reply(out, 404, "text/plain", "not found");
        }
    }

    private JSONObject info() throws Exception {
        JSONObject on = new JSONObject();
        for (Option o : Option.values()) on.put(o.slug(), o.on(dir));
        return new JSONObject().put("on", on).put("door", new RelayLetter(nextKey()).doorHash())
                .put("referrer", "http://" + address + ":" + PhonePage.PORT + "/*").put("back", SpotifyPairing.BACK);
    }

    /** The key the relay is being prepared for: the same until it is used, even if this screen is closed meanwhile. */
    private String nextKey() {
        String key = kept.getString(NEXT_KEY, "");
        if (key.isEmpty()) kept.edit().putString(NEXT_KEY, key = RelayLetter.newKey()).commit();
        return key;
    }

    private void save(HttpRequest req, OutputStream out) throws IOException {
        Option option = Option.of(req.query("option"));
        String pasted = req.body == null ? "" : new String(req.body, StandardCharsets.UTF_8);
        String error = "network", page = null;
        try {
            if (option == null) error = "value";
            else if (option == Option.SPOTIFY && !pasted.trim().startsWith("http")) error = (page = signIn(pasted)) == null ? "value" : null;
            else error = link(option, pasted);
        } catch (Exception ignored) { // its words could hold a key
        }
        reply(out, error == null ? 200 : 422, "application/json", error != null ? "{\"error\":\"" + error + "\"}" : page != null ? "{\"page\":" + JSONObject.quote(page) + "}" : "{\"ok\":true}");
        Listener l = listener;
        if (error == null && page == null && l != null) l.onLinked(option);
    }

    private String signIn(String client) throws Exception {
        String id = Option.SPOTIFY.read(client);
        spotify = id == null ? null : new SpotifyPairing(id);
        return id == null ? null : spotify.page();
    }

    /** Tries it when that costs nothing, then keeps it. Null when all is well. */
    private String link(Option option, String pasted) throws Exception {
        if (option == Option.SPOTIFY) {
            String code = spotify == null ? null : spotify.code(pasted);
            if (code == null) return "value";
            option.write(dir, spotify.keys(code));
            spotify = null;
            return null;
        }
        String value = option.read(pasted);
        if (value == null) return "value";
        if (option == Option.RELAY) {
            String key = nextKey();
            RelayCalls.at(value, key).call("GET", "/api/state", null); // it must open with this very key
            option.write(dir, Option.relay(value, key));
            kept.edit().remove(NEXT_KEY).apply();
        } else {
            option.write(dir, value + "\n");
        }
        return null;
    }
}
