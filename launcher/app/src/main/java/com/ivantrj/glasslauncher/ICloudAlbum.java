package com.ivantrj.glasslauncher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads an iCloud shared album whose "Public Website" is on, the way its web page does: the
 * link gives a 20-minute anonymous token, the token gives the photos. Apple does not document
 * this, so anything unexpected is an error and the copies already on the TV stay.
 * Apple's answer also names the album's owner: that part is never read, kept or logged.
 */
final class ICloudAlbum implements AlbumSync.Source {

    /** The link no longer opens the album: Public Website is off, or the album is gone. */
    static final class ClosedException extends IOException {
        ClosedException() { super("the album is not public"); }
    }

    private static final String RESOLVE = "https://ckdatabasews.icloud.com";
    private static final String DATABASE = "/database/1/com.apple.photos.cloud/production/";
    private static final Pattern LINK =
            Pattern.compile("https://(?:photos|www)\\.icloud\\.com/(?:shared/album|photos)/([A-Za-z0-9_-]{10,100})/?(?:#.*)?");
    private static final String[] KEYS = {"itemType", "masterRef", "assetDate", "assetBatchId", "caption", "isDeleted", "isHidden", "trashReason",
            "resOriginalRes", "resOriginalFileType", "resJPEGMedRes", "resJPEGFullRes", "resJPEGThumbRes"};
    private static final int MAX_JSON = 6 * 1024 * 1024, MAX_IMAGE = 40 * 1024 * 1024;
    private static final int PAGE = 200, MAX_PAGES = 20;

    private final String id, resolveBase;
    private final Map<String, String> notes = new LinkedHashMap<>();

    ICloudAlbum(String id) { this(id, RESOLVE); }

    ICloudAlbum(String id, String resolveBase) {
        this.id = id;
        this.resolveBase = resolveBase;
    }

    /** The album's id in a link copied from Photos; null when it is not such a link. */
    static String idFrom(String link) {
        Matcher m = LINK.matcher(link.trim());
        return m.matches() ? m.group(1) : null;
    }

    // ---------------------------------------------------------------- the list

    @Override
    public Map<String, String> list(BooleanSupplier cancelled) throws IOException, JSONException {
        JSONObject album = open();
        JSONObject access = album.getJSONObject("anonymousPublicAccess");
        String base = access.getString("databasePartition");
        if (!isApple(base)) throw new IOException("unexpected server");
        String url = base + DATABASE + "shared/changes/zone?remapEnums=true&publicAccessAuthToken="
                + URLEncoder.encode(access.getString("token"), "UTF-8");
        // Records come in any order and a later page may update an earlier one: read all first
        Map<String, JSONObject> records = new LinkedHashMap<>();
        String next = null;
        for (int i = 0; i < MAX_PAGES && !cancelled.getAsBoolean(); i++) {
            JSONObject zone = page(url, album.getJSONObject("zoneID"), next);
            JSONArray list = zone.getJSONArray("records");
            for (int k = 0; k < list.length(); k++) {
                JSONObject r = list.getJSONObject(k);
                records.put(r.getString("recordName"), r);
            }
            if (!zone.optBoolean("moreComing")) return photos(records);
            next = zone.getString("syncToken");
        }
        throw new IOException(cancelled.getAsBoolean() ? "cancelled" : "album too long");
    }

    private JSONObject open() throws IOException, JSONException {
        JSONObject guid = new JSONObject().put("value", id);
        JSONObject body = new JSONObject().put("shortGUIDs", new JSONArray().put(guid));
        JSONObject answer = post(resolveBase + DATABASE + "public/records/resolve?remapEnums=true", body);
        JSONObject album = answer.getJSONArray("results").getJSONObject(0);
        if (album.optBoolean("requireAppleLogin") || !album.has("anonymousPublicAccess")) throw new ClosedException();
        return album;
    }

    private static JSONObject page(String url, JSONObject zoneId, String next) throws IOException, JSONException {
        JSONObject ask = new JSONObject().put("zoneID", zoneId).put("resultsLimit", PAGE).put("desiredKeys", new JSONArray(KEYS));
        if (next != null) ask.put("syncToken", next);
        return post(url, new JSONObject().put("zones", new JSONArray().put(ask))).getJSONArray("zones").getJSONObject(0);
    }

    /** An asset is a photo as the album shows it; its master holds the files. */
    private Map<String, String> photos(Map<String, JSONObject> records) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, JSONObject> e : records.entrySet()) {
            JSONObject asset = e.getValue();
            if (!"CPLAsset".equals(asset.optString("recordType")) || asset.optBoolean("deleted")) continue;
            if (number(asset, "isDeleted") + number(asset, "isHidden") + number(asset, "trashReason") > 0) continue;
            JSONObject ref = value(asset, "masterRef");
            JSONObject master = ref == null ? null : records.get(ref.optString("recordName"));
            JSONObject file = master == null || master.optBoolean("deleted") ? null : file(asset, master);
            String url = file == null ? "" : file.optString("downloadURL");
            // The file's checksum is in the name: a photo edited in the album is fetched again
            if (url.isEmpty()) continue;
            String name = AlbumSync.fileName(e.getKey() + file.optString("fileChecksum"));
            out.put(name, url);
            notes.put(name, note(asset, records));
        }
        return out;
    }

    /** After list(): for each file, when it was taken and what was written when it was shared, with a tab between. */
    Map<String, String> notes() { return notes; }

    /** The words belong to the group of photos shared together. */
    private static String note(JSONObject asset, Map<String, JSONObject> records) {
        JSONObject taken = field(asset, "assetDate"), post = records.get(text(asset, "assetBatchId"));
        String words = post == null ? "" : text(post, "caption").replaceAll("\\s+", " ").trim();
        return (taken == null ? 0 : Math.max(0, taken.optLong("value"))) + "\t" + words.substring(0, Math.min(160, words.length()));
    }

    /** An edited version first, then the web-size picture, then the original; no videos. */
    private static JSONObject file(JSONObject asset, JSONObject master) {
        String type = text(master, "itemType");
        if (type.contains("movie") || type.contains("video") || type.contains("mpeg")) return null;
        for (JSONObject record : new JSONObject[] {asset, master}) {
            for (String size : new String[] {"resJPEGMedRes", "resJPEGFullRes"}) {
                if (value(record, size) != null) return value(record, size);
            }
        }
        String original = text(master, "resOriginalFileType");
        boolean readable = original.matches("public\\.(jpeg|png|heic|heif|webp)|org\\.webmproject\\.webp");
        return readable && value(master, "resOriginalRes") != null ? value(master, "resOriginalRes") : value(master, "resJPEGThumbRes");
    }

    private static JSONObject field(JSONObject record, String name) {
        JSONObject fields = record.optJSONObject("fields");
        return fields == null ? null : fields.optJSONObject(name);
    }

    private static JSONObject value(JSONObject record, String name) {
        JSONObject f = field(record, name);
        return f == null ? null : f.optJSONObject("value");
    }

    private static String text(JSONObject record, String name) {
        JSONObject f = field(record, name);
        return f == null ? "" : f.optString("value");
    }

    private static int number(JSONObject record, String name) {
        JSONObject f = field(record, name);
        return f == null ? 0 : f.optInt("value");
    }

    // ---------------------------------------------------------------- HTTP

    @Override
    public byte[] image(String url) throws IOException {
        if (!isApple(url)) throw new IOException("unexpected server");
        return call(url.replace("${f}", "photo.jpg"), null, MAX_IMAGE);
    }

    /** Addresses come from the answer: only Apple's own hosts are ever called. */
    static boolean isApple(String url) {
        try {
            URL u = new URL(url);
            return u.getProtocol().equals("https")
                    && (u.getHost().endsWith(".icloud.com") || u.getHost().endsWith(".icloud-content.com"));
        } catch (Exception e) {
            return false;
        }
    }

    private static JSONObject post(String url, JSONObject body) throws IOException, JSONException {
        return new JSONObject(new String(call(url, body.toString(), MAX_JSON), StandardCharsets.UTF_8));
    }

    private static byte[] call(String url, String body, int max) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(10_000);
            c.setReadTimeout(20_000);
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "text/plain");
                c.setRequestProperty("Origin", "https://photos.icloud.com");
                try (OutputStream out = c.getOutputStream()) { out.write(body.getBytes(StandardCharsets.UTF_8)); }
            }
            int status = c.getResponseCode();
            if (status / 100 != 2) throw new IOException("Apple answered " + status);
            try (InputStream in = c.getInputStream()) { return read(in, max); }
        } finally {
            c.disconnect();
        }
    }

    private static byte[] read(InputStream in, int max) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] b = new byte[16_384];
        for (int n; (n = in.read(b)) > 0; ) {
            if (buf.size() + n > max) throw new IOException("answer too large");
            buf.write(b, 0, n);
        }
        return buf.toByteArray();
    }
}
