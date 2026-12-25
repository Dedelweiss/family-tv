package com.ivantrj.glasslauncher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Voyage: follows somebody's journey from voyage.txt and the photos of the shared album. Nothing is sent. */
public class TripActivity extends Activity implements TripScreen.Host {

    static final String FILE = "voyage.txt";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private Trip trip;
    private TripScreen screen;
    private SharedAlbum album;
    private Weather weather, toldWeather;

    static Trip read(File filesDir) {
        try {
            return Trip.read(Files.readAllLines(new File(filesDir, FILE).toPath(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        trip = read(getFilesDir());
        if (trip == null) {
            finish();
            return;
        }
        screen = new TripScreen(this, new Look(this), trip, this);
        setContentView(screen);
        weather = new Weather(screen.cities, io, main, screen::invalidate);
        album = new SharedAlbum(getFilesDir(), new PhotoStore(getFilesDir(), PhotoStore.ALBUM), getSharedPreferences("album", MODE_PRIVATE), main, this::readPhotos);
        readPhotos();
    }

    private final BroadcastReceiver minute = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            screen.minute();
            refresh();
        }
    };

    private void refresh() {
        weather.refreshIfStale();
        if (toldWeather != null) toldWeather.refreshIfStale();
        album.syncIfStale();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (trip == null) return;
        registerReceiver(minute, new IntentFilter(Intent.ACTION_TIME_TICK));
        screen.minute();
        refresh();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (trip == null) return;
        unregisterReceiver(minute);
        album.stop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
        if (album != null) album.shutdown();
    }

    // ---------------------------------------------------------------- photos

    private void readPhotos() {
        Trip.Stop first = trip.stops.get(0);
        long start = first.from.atStartOfDay(first.zone).toInstant().toEpochMilli();
        io.execute(() -> {
            List<TripPhoto> photos = TripPhoto.since(getFilesDir(), start);
            WeatherData.City city = told(photos);
            main.post(() -> {
                screen.setPhotos(photos);
                screen.setTold(city);
                toldWeather = city == null ? null : new Weather(java.util.Collections.singletonList(city), io, main, screen::invalidate);
                if (toldWeather != null) toldWeather.refreshIfStale();
            });
        });
    }

    /** The place written under the newest photo of the present step. A name that is not a step is looked up once. */
    private WeatherData.City told(List<TripPhoto> photos) {
        int now = trip.at(System.currentTimeMillis());
        for (TripPhoto p : photos) {
            String name = Trip.told(p.caption);
            if (name == null) continue;
            if (now < 0 || trip.at(p.taken) != now) return null;
            Trip.Stop near = trip.stops.get(now);
            if (name.equalsIgnoreCase(near.name)) return null;
            SharedPreferences known = getSharedPreferences("places", MODE_PRIVATE);
            String row = known.getString(name, null);
            if (row == null && (row = Cities.nearest(name, near.lat, near.lon)) != null) known.edit().putString(name, row).apply();
            return row == null ? null : WeatherData.parse(new String[] {row}).get(0);
        }
        return null;
    }

    @Override
    public void load(TripPhoto photo, boolean large) {
        io.execute(() -> {
            Bitmap bmp = Wallpaper.decode(photo.file.getPath(), large ? Look.W : 480);
            main.post(() -> screen.onPicture(photo, large, bmp));
        });
    }

    @Override
    public void leave() { finish(); }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int key = e.getKeyCode() == KeyEvent.KEYCODE_ENTER ? KeyEvent.KEYCODE_DPAD_CENTER : e.getKeyCode();
        boolean back = key == KeyEvent.KEYCODE_BACK;
        if (screen == null || !back && (key < KeyEvent.KEYCODE_DPAD_UP || key > KeyEvent.KEYCODE_DPAD_CENTER)) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() > 0 && (back || key == KeyEvent.KEYCODE_DPAD_CENTER)) return true;
        if (back) screen.back();
        else screen.key(key);
        return true;
    }
}
