package com.ivantrj.glasslauncher;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Just enough HTTP/1.1 to read one request: the request line, the headers and a body
 * of known length. No chunked bodies; anything unexpected reads as null.
 */
final class HttpRequest {

    private static final int MAX_HEAD = 8 * 1024;

    String method, path;
    final Map<String, String> query = new HashMap<>();
    byte[] body; // null when Content-Length was over the limit

    private HttpRequest() {}

    String query(String key) { return query.get(key); }

    static HttpRequest read(InputStream in, int maxBody) throws IOException {
        String head = readHead(in);
        if (head == null) return null;
        String[] lines = head.split("\r\n");
        String[] first = lines[0].split(" ");
        if (first.length < 2) return null;
        HttpRequest r = new HttpRequest();
        r.method = first[0];
        r.parseTarget(first[1]);
        long length = contentLength(lines);
        if (length < 0) return null;
        if (length > maxBody) return r; // body stays null: the caller answers 413
        r.body = readBody(in, (int) length);
        return r.body == null ? null : r;
    }

    private void parseTarget(String target) {
        int q = target.indexOf('?');
        path = q < 0 ? target : target.substring(0, q);
        if (q < 0) return;
        for (String pair : target.substring(q + 1).split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            try {
                query.put(pair.substring(0, eq), URLDecoder.decode(pair.substring(eq + 1), "UTF-8"));
            } catch (Exception ignored) {
            }
        }
    }

    /** Bytes up to the blank line, as ASCII; null when the head is too long or the stream ends. */
    private static String readHead(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int matched = 0;
        while (buf.size() < MAX_HEAD) {
            int b = in.read();
            if (b < 0) return null;
            buf.write(b);
            matched = (b == "\r\n\r\n".charAt(matched)) ? matched + 1 : (b == '\r' ? 1 : 0);
            if (matched == 4) return buf.toString("US-ASCII");
        }
        return null;
    }

    private static long contentLength(String[] lines) {
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].toLowerCase(Locale.ROOT);
            if (line.startsWith("transfer-encoding:")) return -1;
            if (line.startsWith("content-length:")) {
                try {
                    return Long.parseLong(line.substring(15).trim());
                } catch (NumberFormatException e) {
                    return -1;
                }
            }
        }
        return 0;
    }

    private static byte[] readBody(InputStream in, int length) throws IOException {
        byte[] body = new byte[length];
        int off = 0;
        while (off < length) {
            int n = in.read(body, off, length - off);
            if (n < 0) return null;
            off += n;
        }
        return body;
    }
}
