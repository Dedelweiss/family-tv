package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The storyteller: says sentences one after the other, with the family's own recording when there
 * is one (files/voice, sent by configure.sh), and the wind under the night to cover the taps.
 */
final class WolfVoice {

    private static final AudioAttributes SOUND = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();

    private final Context context;
    private final File own;
    private final Map<String, String> lines = new HashMap<>();
    private final Deque<String> queue = new ArrayDeque<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable next = this::next;
    private final AudioManager audio;
    private final AudioFocusRequest focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(SOUND).build();
    private MediaPlayer player, wind;
    private boolean speaking, paused, night;
    private String text = "", said = "";
    private int scenes;     // of death, already played
    private boolean mute;   // the sentences are only read
    private boolean staged; // one is being played: the story waits for sceneDone()

    WolfVoice(Context context) {
        this.context = context;
        own = new File(context.getFilesDir(), "voice");
        audio = context.getSystemService(AudioManager.class);
        audio.requestAudioFocus(focus); // music stops for the story
        try (BufferedReader r = new BufferedReader(new InputStreamReader(context.getAssets().open("conteur.txt"), StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) {
                int at = l.indexOf(" = ");
                if (at > 0 && !l.startsWith("#")) lines.put(l.substring(0, at), l.substring(at + 3).trim());
            }
        } catch (IOException ignored) { // the game can be played without the story
        }
    }

    /** What is being said, or was said last. */
    String text() { return text; }

    /** The scene is set, but the role not called yet, or the dead not named: nothing to show in advance. */
    boolean holding() { return speaking && said.matches("night.*|morning|dead_.*|verdict|tie.*|shot"); }

    boolean speaking() { return speaking; }

    /** The key of the sentence being said, or said last. */
    String said() { return said; }

    void setMute(boolean on) { mute = on; }

    /** The death to play now, counted from 0, or -1. */
    int scene() { return staged ? scenes : -1; }

    /** How many deaths may be shown for what they were. */
    int scenes() { return scenes; }

    void sceneDone() {
        staged = false;
        scenes++;
        next();
    }

    void say(List<String> names) {
        hush();
        scenes = 0;
        queue.addAll(names);
        speaking = true;
        next();
    }

    /** Straight to the end of what was being said. */
    void hush() {
        main.removeCallbacks(next);
        queue.clear();
        drop();
        scenes = Integer.MAX_VALUE; // nothing left to wait for
        staged = false;
        speaking = false;
    }

    private void drop() {
        if (player != null) player.release();
        player = null;
    }

    private void next() {
        drop();
        String name = queue.poll();
        speaking = name != null;
        if (name == null) return;
        said = name;
        staged = name.equals(WolfStory.SCENE);
        if (staged) return;
        text = lines.getOrDefault(name, "");
        player = mute ? null : open(name);
        if (player == null) {
            if (!paused) main.postDelayed(next, 800 + 65L * text.length()); // the time to read it
            return;
        }
        player.setOnCompletionListener(p -> main.postDelayed(next, 350));
        if (!paused) player.start();
    }

    private MediaPlayer open(String name) {
        MediaPlayer p = new MediaPlayer();
        try {
            p.setAudioAttributes(SOUND);
            File mine = new File(own, name + ".m4a");
            if (mine.isFile()) {
                p.setDataSource(mine.getPath());
            } else {
                try (AssetFileDescriptor f = context.getAssets().openFd("voice/" + name + ".m4a")) {
                    p.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength());
                }
            }
            p.prepare();
            return p;
        } catch (IOException | RuntimeException e) {
            p.release();
            return null;
        }
    }

    void setNight(boolean on) {
        night = on;
        if (wind == null && on && (wind = open("wind")) != null) {
            wind.setLooping(true);
            wind.setVolume(.18f, .18f);
        }
        if (wind == null) return;
        if (on && !paused) wind.start();
        else if (wind.isPlaying()) wind.pause();
    }

    void setPaused(boolean on) {
        if (paused == on) return;
        paused = on;
        if (player != null && on && player.isPlaying()) player.pause();
        else if (player != null && !on) player.start();
        else if (player == null && speaking && !staged) { // only read: the sentence is given its time again
            main.removeCallbacks(next);
            if (!on) main.postDelayed(next, 800 + 65L * text.length());
        }
        setNight(night);
    }

    void release() {
        hush();
        if (wind != null) wind.release();
        wind = null;
        audio.abandonAudioFocusRequest(focus);
    }
}
