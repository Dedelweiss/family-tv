package com.ivantrj.glasslauncher;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Keeps the TV's copy of the family's iCloud album up to date: every hour at most, and only
 * while Glass is on screen. The link is in album.txt (configure.sh album); without it, the
 * copies are removed. One worker thread; leaving the home screen cancels the sync.
 */
final class SharedAlbum {

    private static final long SYNC_EVERY = 60 * 60_000L, RETRY = 10 * 60_000L;

    private final File link;
    private final PhotoStore store;
    private final SharedPreferences prefs;
    private final Handler main;
    private final Runnable onChanged;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile int job; // the current job's number: an older one stops by itself
    private volatile boolean busy;
    private long retryAt;     // main thread
    private String problem;   // main thread; null when the last sync went well

    /** {@code onChanged} runs on the main thread after each sync. */
    SharedAlbum(File filesDir, PhotoStore store, SharedPreferences prefs, Handler main, Runnable onChanged) {
        link = new File(filesDir, "album.txt");
        this.store = store;
        this.prefs = prefs;
        this.main = main;
        this.onChanged = onChanged;
    }

    boolean configured() { return link.isFile(); }

    PhotoStore store() { return store; }

    int count() { return store.count(); }

    long lastSync() { return prefs.getLong("synced", 0); }

    /** Why the last sync failed, in plain words, or null. */
    String problem() { return problem; }

    void syncIfStale() {
        if (!configured()) {
            forget();
            return;
        }
        long age = System.currentTimeMillis() - lastSync();
        boolean fresh = age >= 0 && age < SYNC_EVERY && prefs.getLong("link", 0) == link.lastModified() && notes().isFile();
        if (!busy && !fresh && SystemClock.elapsedRealtime() >= retryAt) sync(onChanged);
    }

    /** {@code done} runs on the main thread, unless another sync or stop() came in between. */
    void sync(Runnable done) {
        int mine = ++job;
        long stamp = link.lastModified();
        busy = true;
        worker.execute(() -> {
            String error = null;
            boolean finished = false;
            try {
                String id = ICloudAlbum.idFrom(new String(Files.readAllBytes(link.toPath()), StandardCharsets.UTF_8));
                if (id == null) error = "Le lien enregistré n'est pas celui d'un album iCloud.";
                else {
                    ICloudAlbum album = new ICloudAlbum(id);
                    finished = new AlbumSync(album, store, PhotoStore.MAX_PHOTOS).run(() -> job != mine);
                    if (finished) write(album.notes());
                }
            } catch (ICloudAlbum.ClosedException e) {
                error = "L'album n'est plus public. Les photos déjà reçues restent.";
            } catch (Exception e) {
                // The class only: a message could hold the album's private address
                Log.w("GlassAlbum", e.getClass().getSimpleName() + (e.getClass() == IOException.class ? ": " + e.getMessage() : ""));
                error = "iCloud ne répond pas. Nouvel essai dans 10 minutes.";
            }
            finish(mine, stamp, finished, error, done);
        });
    }

    private File notes() { return new File(link.getParentFile(), TripPhoto.NOTES); }

    /** Read by the Voyage screen. */
    private void write(Map<String, String> notes) throws IOException {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, String> e : notes.entrySet()) lines.add(e.getKey() + "\t" + e.getValue());
        File part = new File(link.getParentFile(), "notes.part");
        Files.write(part.toPath(), lines, StandardCharsets.UTF_8);
        if (!part.renameTo(notes())) throw new IOException("notes not written");
    }

    private void finish(int mine, long stamp, boolean finished, String error, Runnable done) {
        main.post(() -> {
            if (job != mine) return;
            busy = false;
            problem = error;
            retryAt = error == null ? 0 : SystemClock.elapsedRealtime() + RETRY;
            if (finished) prefs.edit().putLong("synced", System.currentTimeMillis()).putLong("link", stamp).apply();
            done.run();
        });
    }

    private void forget() {
        if (busy || store.count() == 0) return;
        store.deleteAll();
        //noinspection ResultOfMethodCallIgnored
        notes().delete();
        prefs.edit().clear().apply();
        main.post(onChanged);
    }

    /** Leaving the home screen: a film must not share the Wi-Fi with a download. */
    void stop() {
        job++;
        busy = false;
    }

    void shutdown() {
        stop();
        worker.shutdownNow();
    }
}
