package com.ivantrj.glasslauncher;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** The requests to the relay, with the address and the key of the private file relay.json. Off the main thread. */
final class RelayCalls {

    private static final int MAX_BYTES = 1_000_000;

    static final class Answer {
        int code;
        String id, phones; // the note given, and the number that moves with the phones; or null
        byte[] body;
    }

    private final String url, key;
    final RelayLetter letter;

    private RelayCalls(String url, String key) throws Exception {
        this.url = url;
        this.key = key;
        letter = new RelayLetter(key);
    }

    static File file(File filesDir) { return new File(filesDir, "relay.json"); }

    static RelayCalls read(File filesDir) throws Exception {
        JSONObject o = new JSONObject(new String(Files.readAllBytes(file(filesDir).toPath()), StandardCharsets.UTF_8));
        return at(o.getString("url"), o.getString("key"));
    }

    static RelayCalls at(String url, String key) throws Exception {
        if (!url.matches("https://[a-z0-9.-]+|http://127\\.0\\.0\\.1:\\d+")) throw new IOException("address");
        return new RelayCalls(url, key);
    }

    /** What the phone scans: the page of the relay, with the key after the # that browsers never send. */
    String link() { return url + "/#k=" + key; }

    /** The open line to the relay (LiveLink). */
    URI live() { return URI.create(url.replaceFirst("^http", "ws") + "/api/live?side=tv"); }

    /** Any answer but 200 or 204 is a failure. */
    Answer call(String method, String path, byte[] send) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url + path).openConnection();
        try {
            c.setRequestMethod(method);
            c.setInstanceFollowRedirects(false); // the pass is for this address only
            c.setConnectTimeout(8000);
            c.setReadTimeout(15_000);
            c.setRequestProperty("Authorization", "Bearer " + letter.door);
            if (method.equals("POST")) {
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(send == null ? 0 : send.length);
                if (send != null) c.getOutputStream().write(send);
            }
            Answer a = new Answer();
            a.code = c.getResponseCode();
            if (a.code != 200 && a.code != 204) throw new IOException();
            a.id = c.getHeaderField("X-Note");
            a.phones = c.getHeaderField("X-Phones");
            a.body = a.code == 204 ? new byte[0] : read(c);
            return a;
        } finally {
            c.disconnect();
        }
    }

    private static byte[] read(HttpURLConnection c) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = c.getInputStream()) {
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) {
                out.write(b, 0, n);
                if (out.size() > MAX_BYTES) throw new IOException();
            }
        }
        return out.toByteArray();
    }
}
