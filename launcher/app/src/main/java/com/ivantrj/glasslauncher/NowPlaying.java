package com.ivantrj.glasslauncher;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;

import java.util.Collections;
import java.util.List;

/**
 * What Spotify (or any app with a media session) is playing: cover, title, artist,
 * for the top line. OK on it plays or pauses. Listens only while Glass is
 * on screen, and stays hidden when the notification listener grant is missing. When the TV
 * itself is silent, shows what a linked Spotify account plays elsewhere (SpotifyLink).
 */
final class NowPlaying {

    interface Listener { void onMusic(); }

    private final MediaSessionManager sessions;
    private final ComponentName grant;
    private final Handler main;
    private final Listener listener;
    private final SpotifyLink link;
    private MediaController controller;
    private boolean shown, playing;
    private String title = "", artist = "";
    private Bitmap cover;

    NowPlaying(Context context, Handler main, Listener listener) {
        sessions = context.getSystemService(MediaSessionManager.class);
        grant = new ComponentName(context, MediaListener.class);
        this.main = main;
        this.listener = listener;
        link = new SpotifyLink(context.getFilesDir(), main, listener::onMusic);
    }

    boolean shown() { return shown || link.track != null; }

    /** The song comes from the linked account: the TV has nothing better. */
    private boolean elsewhere() { return link.track != null && !playing && (link.track.playing || !shown); }

    boolean playing() { return elsewhere() ? link.track.playing : playing; }

    String title() { return elsewhere() ? link.track.title : title; }

    String artist() { return elsewhere() ? link.track.artist : artist; }

    /** Null when the app gives no picture. */
    Bitmap cover() { return elsewhere() ? link.cover : cover; }

    void start() {
        link.start();
        try {
            sessions.addOnActiveSessionsChangedListener(sessionsChanged, grant, main);
            onSessions(sessions.getActiveSessions(grant));
        } catch (SecurityException e) {
            onSessions(Collections.emptyList()); // not granted: the card never shows
        }
    }

    void stop() {
        link.stop();
        try {
            sessions.removeOnActiveSessionsChangedListener(sessionsChanged);
        } catch (Exception ignored) {
        }
        attach(null);
    }

    void togglePlayPause() {
        if (elsewhere()) {
            link.toggle();
            return;
        }
        if (controller == null) return;
        PlaybackState s = controller.getPlaybackState();
        if (s != null && s.getState() == PlaybackState.STATE_PLAYING) controller.getTransportControls().pause();
        else controller.getTransportControls().play();
    }

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsChanged = list ->
            onSessions(list == null ? Collections.emptyList() : list);

    /** Prefer a session that is playing; otherwise the first paused one. */
    private void onSessions(List<MediaController> list) {
        MediaController pick = null;
        for (MediaController c : list) {
            int s = c.getPlaybackState() == null ? PlaybackState.STATE_NONE : c.getPlaybackState().getState();
            if (s == PlaybackState.STATE_PLAYING) { pick = c; break; }
            if (pick == null && s == PlaybackState.STATE_PAUSED) pick = c;
        }
        attach(pick);
    }

    private void attach(MediaController c) {
        if (controller != null) controller.unregisterCallback(callback);
        controller = c;
        if (c != null) c.registerCallback(callback, main);
        render();
    }

    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { render(); }
        @Override public void onMetadataChanged(MediaMetadata m) { render(); }
        @Override public void onSessionDestroyed() { attach(null); }
    };

    private void render() {
        MediaMetadata m = controller == null ? null : controller.getMetadata();
        PlaybackState s = controller == null ? null : controller.getPlaybackState();
        int st = s == null ? PlaybackState.STATE_NONE : s.getState();
        shown = m != null && (st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_PAUSED
                || st == PlaybackState.STATE_BUFFERING);
        playing = shown && st != PlaybackState.STATE_PAUSED;
        if (shown) read(m);
        listener.onMusic();
    }

    private void read(MediaMetadata m) {
        title = text(m, MediaMetadata.METADATA_KEY_TITLE);
        artist = text(m, MediaMetadata.METADATA_KEY_ARTIST);
        if (artist.isEmpty()) artist = text(m, MediaMetadata.METADATA_KEY_ALBUM);
        cover = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (cover == null) cover = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (cover == null) cover = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
    }

    private static String text(MediaMetadata m, String key) {
        String s = m.getString(key);
        return s == null ? "" : s;
    }
}
