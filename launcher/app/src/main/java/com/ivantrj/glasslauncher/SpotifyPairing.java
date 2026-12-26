package com.ivantrj.glasslauncher;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Links a Spotify account without a computer. The person signs in on Spotify's own page, which then opens an
 * address nobody answers (Spotify only allows HTTPS or 127.0.0.1): they paste that address back, and the TV
 * trades the code in it for its keys. The password is never seen here.
 */
final class SpotifyPairing {

    static final String BACK = "http://127.0.0.1:8898/callback"; // the same as tools/spotify.py
    private static final String SCOPE = "user-read-currently-playing user-modify-playback-state", TOKENS = "https://accounts.spotify.com/api/token";

    private final String client, proof = random(48), state = random(18), tokens;

    SpotifyPairing(String client) { this(client, TOKENS); }

    SpotifyPairing(String client, String tokens) {
        this.client = client;
        this.tokens = tokens;
    }

    private static String random(int n) {
        byte[] b = new byte[n];
        new SecureRandom().nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    /** Where to sign in. */
    String page() throws Exception {
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(proof.getBytes(StandardCharsets.US_ASCII)));
        return "https://accounts.spotify.com/authorize?response_type=code&code_challenge_method=S256&client_id=" + client + "&redirect_uri=" + encode(BACK)
                + "&scope=" + encode(SCOPE) + "&state=" + state + "&code_challenge=" + challenge;
    }

    /** The code in the address pasted back; null when it is not an answer to this very request. */
    String code(String pasted) {
        try {
            URI at = URI.create(pasted.trim());
            if (!pasted.trim().startsWith(BACK + "?") || at.getRawQuery() == null) return null;
            String code = null, back = null;
            for (String pair : at.getRawQuery().split("&")) {
                if (pair.startsWith("code=")) code = URLDecoder.decode(pair.substring(5), "UTF-8");
                if (pair.startsWith("state=")) back = URLDecoder.decode(pair.substring(6), "UTF-8");
            }
            return state.equals(back) && code != null && !code.isEmpty() ? code : null;
        } catch (IllegalArgumentException | IOException e) {
            return null;
        }
    }

    /** What goes into spotify.json. Off the main thread. */
    String keys(String code) throws Exception {
        String form = "grant_type=authorization_code&code=" + encode(code) + "&redirect_uri=" + encode(BACK) + "&client_id=" + client + "&code_verifier=" + proof;
        HttpURLConnection c = (HttpURLConnection) new URL(tokens).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(8000);
            c.setReadTimeout(15_000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            c.getOutputStream().write(form.getBytes(StandardCharsets.US_ASCII));
            if (c.getResponseCode() != 200) throw new IOException("refused"); // never the answer itself: it could hold keys
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] b = new byte[4096];
                for (int n; (n = in.read(b)) > 0 && out.size() < 100_000; ) out.write(b, 0, n);
            }
            return new JSONObject().put("client", client).put("refresh", new JSONObject(out.toString("UTF-8")).getString("refresh_token")).toString();
        } finally {
            c.disconnect();
        }
    }

    private static String encode(String s) throws IOException { return URLEncoder.encode(s, "UTF-8"); }
}
