package com.ivantrj.glasslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.SoundPool;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** The small sounds of the games (assets/sounds, made by tools/sounds/make.py). Silent until opened by GamesActivity. */
final class Sounds {

    private static final String KEY = "sounds";

    private static SoundPool pool;
    private static final Map<String, Integer> ids = new HashMap<>();
    private static boolean on;

    private Sounds() {}

    static void open(Context context) {
        if (pool != null) return;
        on = prefs(context).getBoolean(KEY, true);
        pool = new SoundPool.Builder().setMaxStreams(8).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        try {
            for (String file : context.getAssets().list("sounds")) {
                try (AssetFileDescriptor f = context.getAssets().openFd("sounds/" + file)) {
                    ids.put(file.substring(0, file.indexOf('.')), pool.load(f, 1));
                }
            }
        } catch (IOException ignored) { // the games can be played in silence
        }
    }

    static void close() {
        if (pool != null) pool.release();
        pool = null;
        ids.clear();
    }

    static void play(String name) { play(name, 1, 1); }

    /** {@code pitch}: from .5 to 2, 1 is the sound as it is. */
    static void play(String name, float volume, float pitch) {
        Integer id = on && pool != null ? ids.get(name) : null;
        if (id != null) pool.play(id, volume, volume, 1, 0, pitch);
    }

    static boolean on() { return on; }

    static void toggle(Context context) {
        on = !on;
        prefs(context).edit().putBoolean(KEY, on).apply();
        play("ok");
    }

    private static SharedPreferences prefs(Context context) { return context.getSharedPreferences("games", Context.MODE_PRIVATE); }
}
