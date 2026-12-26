package com.ivantrj.glasslauncher;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the home screen can do more with a link or a key of one's own. All are off until the household
 * wants them: the tutorial is on the page the TV serves (assets/options). Each is one private file.
 */
enum Option {
    ALBUM("Album iCloud", "gratuit, 2 min", "album.txt"),
    RELAY("Écrire de loin", "gratuit, 10 min", "relay.json"),
    SPOTIFY("Spotify", "compte Premium, 5 min", "spotify.json"),
    STREET("Balade dans les rues", "carte bancaire, 15 min", "street.txt");

    private static final Pattern ALBUM_LINK = Pattern.compile("https://photos\\.icloud\\.com/shared/album/[\\w\\-#%./?=&]+"),
            RELAY_ADDRESS = Pattern.compile("(https://[a-z0-9-]+(?:\\.[a-z0-9-]+)+)/?"), CLIENT = Pattern.compile("[0-9a-f]{32}"), GOOGLE = Pattern.compile("AIza[\\w-]{35}");

    final String name, needs;
    private final String file;

    Option(String name, String needs, String file) {
        this.name = name;
        this.needs = needs;
        this.file = file;
    }

    /** Its name on the page. */
    String slug() { return name().toLowerCase(java.util.Locale.ROOT); }

    static Option of(String slug) {
        for (Option o : values()) if (o.slug().equals(slug)) return o;
        return null;
    }

    static int count(File dir) {
        int n = 0;
        for (Option o : values()) if (o.on(dir)) n++;
        return n;
    }

    boolean on(File dir) { return new File(dir, file).isFile(); }

    void off(File dir) { new File(dir, file).delete(); }

    /** What was pasted, cleaned; null when it is not what is expected here. For Spotify, the Client ID. */
    String read(String pasted) {
        String s = pasted.trim();
        Matcher m = (this == ALBUM ? ALBUM_LINK : this == RELAY ? RELAY_ADDRESS : this == SPOTIFY ? CLIENT : GOOGLE).matcher(s);
        return !m.matches() ? null : this == RELAY ? m.group(1) : s;
    }

    /** Whole or not at all: a cut never leaves half a key. */
    void write(File dir, String text) throws IOException {
        File whole = new File(dir, file), part = new File(dir, file + ".part");
        try (FileOutputStream out = new FileOutputStream(part)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        if (!part.renameTo(whole)) throw new IOException();
    }

    static String relay(String url, String key) throws JSONException { return new JSONObject().put("url", url).put("key", key).toString(); }
}
