package com.ivantrj.glasslauncher;

import android.os.Handler;
import android.os.SystemClock;

import org.json.JSONArray;

import java.util.List;
import java.util.concurrent.ExecutorService;

/**
 * Keeps the weather of the family's cities fresh. One request every 30 minutes at most,
 * and only while Glass is on screen: HomeActivity calls refreshIfStale() from onStart and
 * on the minute, so nothing runs in the background.
 */
final class Weather {

    private static final long MAX_AGE = 30 * 60_000L, RETRY = 5 * 60_000L;

    private final ExecutorService io;
    private final Handler main;
    private final List<WeatherData.City> cities;
    private final Runnable listener;
    private long nextFetch;
    private boolean fetching;

    Weather(List<WeatherData.City> cities, ExecutorService io, Handler main, Runnable listener) {
        this.cities = cities;
        this.io = io;
        this.main = main;
        this.listener = listener;
    }

    void refreshIfStale() {
        long now = SystemClock.elapsedRealtime();
        if (cities.isEmpty() || fetching || now < nextFetch) return;
        fetching = true;
        String url = WeatherData.url(cities);
        io.execute(() -> {
            JSONArray data = WeatherData.fetch(url);
            main.post(() -> onFetched(data));
        });
    }

    private void onFetched(JSONArray data) {
        fetching = false;
        // Offline or a bad answer: keep the last values, retry in 5 minutes
        nextFetch = SystemClock.elapsedRealtime() + (data == null ? RETRY : MAX_AGE);
        if (data == null) return;
        WeatherData.apply(cities, data);
        listener.run();
    }
}
