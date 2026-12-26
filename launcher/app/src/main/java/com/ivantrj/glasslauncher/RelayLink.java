package com.ivantrj.glasslauncher;

import android.content.SharedPreferences;
import android.os.Handler;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

/**
 * The notes written from far away, and the greetings ("coucou") sent back. The TV asks its relay
 * (relay/, set by "configure.sh relay") every minute, and at once when the line it keeps open says so
 * (LiveLink), only while the home screen shows. Nothing can reach the TV from outside: it always
 * calls first.
 */
final class RelayLink {

    interface Listener {
        void onFarNote(FamilyNote note);
        void onWaveSeen(String news);
    }

    /** What became of a greeting: how many phones were told, or one of these. */
    static final int FAILED = -1, KEPT = 0;

    private static final String TAG = "GlassRelay", TAKEN = "letters", PHONES = "phones", REVISION = "phonesRevision";
    private static final int REMEMBERED = 30, AT_ONCE = 10;
    private static final long OLDEST = 90 * 86_400_000L;

    private final File dir;
    private final SharedPreferences prefs;
    private final Handler main;
    private final Listener listener;
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
    private final LiveLink live;
    private boolean on;
    private int failures, minutes;
    private FamilyNote arrived; // while the home screen was away

    RelayLink(File filesDir, SharedPreferences prefs, Handler main, Listener listener) {
        dir = filesDir;
        this.prefs = prefs;
        this.main = main;
        this.listener = listener;
        worker.allowCoreThreadTimeOut(true);
        live = new LiveLink(() -> main.post(this::ask));
    }

    static boolean configured(File filesDir) { return RelayCalls.file(filesDir).isFile(); }

    boolean troubled() { return failures > 0; }

    void start() {
        on = true;
        failures = 0;
        if (arrived != null) show(arrived);
        ask();
        openLine();
    }

    /** {@code asleep}: the TV was put to sleep, not another app opened. */
    void stop(boolean asleep) {
        on = false;
        live.close(asleep);
    }

    /** After three failures in a row, only every five minutes. */
    void onMinute() {
        openLine();
        if (failures < 3 || ++minutes % 5 == 0) ask();
    }

    /** For the QR code; null when relay.json cannot be read. */
    String link() {
        try {
            return RelayCalls.read(dir).link();
        } catch (Exception e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- the open line

    /** Tried again every minute; the first thing said is who lives here. */
    private void openLine() {
        if (!on || !configured(dir) || live.isOpen()) return;
        worker.execute(() -> {
            try {
                RelayCalls relay = RelayCalls.read(dir);
                String house = house(relay.letter, Family.read(familyFile()));
                main.post(() -> {
                    if (on) live.open(relay.live(), relay.letter.door, house);
                });
            } catch (Exception e) {
                Log.w(TAG, e.getClass().getSimpleName());
            }
        });
    }

    private String familyFile() throws IOException {
        File f = new File(dir, "family.txt");
        return f.isFile() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : "";
    }

    /** The first names and the figures, so that a phone can say whose it is. No birthday, no result. */
    static String house(RelayLetter letter, Family family) throws Exception {
        JSONArray people = new JSONArray();
        for (Family.Person p : family.people) people.put(new JSONObject().put("name", p.name).put("figure", Party.SHAPES[p.shape]));
        String id = RelayLetter.newId(), sealed = letter.sealHouse(id, new JSONObject().put("people", people).toString().getBytes(StandardCharsets.UTF_8));
        return new JSONObject().put("t", "house").put("id", id).put("body", sealed).toString();
    }

    // ---------------------------------------------------------------- notes

    private void ask() {
        if (!on || !configured(dir) || !worker.getQueue().isEmpty()) return;
        worker.execute(() -> {
            boolean fine = false;
            try {
                fetch(RelayCalls.read(dir));
                fine = true;
            } catch (Exception e) { // never the message: it could hold the key
                Log.w(TAG, e.getClass().getSimpleName());
            }
            boolean ok = fine;
            main.post(() -> failures = ok ? 0 : failures + 1);
        });
    }

    /** Everything that waits goes into the book; the last one goes on the sign. */
    private void fetch(RelayCalls relay) throws IOException {
        FamilyNote last = null;
        int others = -1;
        try {
            for (int i = 0; i < AT_ONCE; i++) {
                RelayCalls.Answer a = relay.call("GET", "/api/note", null);
                phones(relay, a.phones);
                if (a.code == 204) return;
                if (a.id == null || !a.id.matches("[A-Za-z0-9_-]{22}")) throw new IOException();
                byte[] plain = relay.letter.open(a.id, a.body);
                FamilyNote note = plain == null || plain.length > FamilyNote.MAX_BYTES ? null : FamilyNote.read(plain);
                if (note != null && !taken().contains(a.id)) { // else unreadable, or already here: it only leaves the relay
                    note.at = when(note.at, System.currentTimeMillis());
                    NoteBook.add(dir, note);
                    remember(a.id);
                    last = note;
                    others++;
                }
                relay.call("POST", "/api/taken?id=" + a.id + "&fine=" + (note == null ? 0 : 1), null);
            }
        } finally { // those that did arrive are shown, whatever happened to the next one
            if (last != null) {
                FamilyNote note = last;
                note.far = true;
                note.others = others;
                main.post(() -> show(note));
            }
        }
    }

    private void show(FamilyNote note) {
        arrived = on ? null : note;
        if (on) listener.onFarNote(note);
    }

    private List<String> taken() { return Arrays.asList(prefs.getString(TAKEN, "").split(",")); }

    private void remember(String id) {
        List<String> all = new ArrayList<>(taken());
        all.add(id);
        prefs.edit().putString(TAKEN, String.join(",", all.subList(Math.max(0, all.size() - REMEMBERED), all.size()))).apply();
    }

    /** The hour of the phone that wrote it, unless its clock is wrong. */
    static long when(long at, long now) { return at > now || at < now - OLDEST ? now : at; }

    // ---------------------------------------------------------------- greetings

    WavePhones phones() { return WavePhones.read(prefs.getString(PHONES, "[]")); }

    /** {@code by} is a first name, or nothing for the whole family; {@code to} some phones, or none for all. */
    void wave(String by, List<String> to, IntConsumer done) {
        worker.execute(() -> {
            int told = FAILED;
            try {
                RelayCalls relay = RelayCalls.read(dir);
                String id = RelayLetter.newId(), said = new JSONObject().put("by", by).put("at", System.currentTimeMillis()).toString();
                String sealed = relay.letter.sealWave(id, said.getBytes(StandardCharsets.UTF_8));
                String path = "/api/wave?id=" + id + (to.isEmpty() ? "" : "&to=" + String.join(",", to));
                RelayCalls.Answer a = relay.call("POST", path, sealed.getBytes(StandardCharsets.US_ASCII));
                told = new JSONObject(new String(a.body, StandardCharsets.UTF_8)).optInt("reached", KEPT);
            } catch (Exception e) {
                Log.w(TAG, e.getClass().getSimpleName());
            }
            int result = told;
            main.post(() -> done.accept(result));
        });
    }

    /** Asked again only when something changed: a phone, a name, or a greeting that was seen. */
    private void phones(RelayCalls relay, String revision) throws IOException {
        if (revision == null || revision.equals(prefs.getString(REVISION, "0"))) return;
        WavePhones before = phones(), now;
        try {
            now = WavePhones.open(relay.call("GET", "/api/phones", null).body, relay.letter);
        } catch (JSONException e) {
            throw new IOException();
        }
        prefs.edit().putString(PHONES, now.write()).putString(REVISION, revision).apply();
        String news = now.news(before);
        if (!news.isEmpty()) main.post(() -> listener.onWaveSeen(news));
    }
}
