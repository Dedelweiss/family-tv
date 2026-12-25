package com.ivantrj.glasslauncher;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Finds a city by its name with Open-Meteo's geocoder, which only receives that name, and adds it to the home screen. */
public class CityActivity extends Activity {

    private static final int FOUND = 5, LONGEST = 22;

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private Look look;
    private Bitmap scene;
    private NameEntry entry;
    private Choices choices; // over the keyboard: the cities found, or why there is none
    private View view;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        look = new Look(this);
        scene = look.scene(1);
        entry = new NameEntry("Quelle ville ?", LONGEST, "", this::search, this::finish);
        view = new View(this) {
            @Override
            protected void onDraw(Canvas c) {
                c.scale(getWidth() / (float) Look.W, getHeight() / (float) Look.H);
                look.scenery(c, scene, 1);
                if (choices != null) choices.draw(look, c);
                else entry.draw(look, c);
            }
        };
        setContentView(view);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    private void search(String name) {
        choices = new Choices("Un instant", "Recherche de " + name + ".", new String[] {"Annuler"}, () -> choices = null);
        Choices waiting = choices;
        String url = Cities.search(name, FOUND);
        io.execute(() -> {
            JSONArray answer = WeatherData.fetch(url);
            view.post(() -> {
                if (choices != waiting || isDestroyed()) return;
                show(name, answer);
                view.invalidate();
            });
        });
    }

    private void show(String name, JSONArray answer) {
        JSONObject first = answer == null ? null : answer.optJSONObject(0);
        JSONArray found = first == null ? null : first.optJSONArray("results");
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (int i = 0; found != null && i < found.length(); i++) {
            JSONObject o = found.optJSONObject(i);
            String row = Cities.row(o);
            if (row == null) continue;
            String area = o.optString("admin1"), country = o.optString("country");
            labels.add(o.optString("name") + (area.isEmpty() || area.equals(o.optString("name")) ? "" : ", " + area) + (country.isEmpty() ? "" : ", " + country));
            actions.add(() -> add(row));
        }
        boolean none = labels.isEmpty();
        labels.add("Écrire un autre nom");
        actions.add(() -> choices = null);
        String title = first == null ? "Pas de réponse" : none ? "Introuvable" : "Laquelle ?";
        String line = first == null ? "La télé n'arrive pas à joindre Internet." : none ? "Aucune ville ne s'appelle " + name + "." : "Plusieurs villes ont parfois le même nom.";
        choices = new Choices(title, line, labels.toArray(new String[0]), actions.toArray(new Runnable[0]));
    }

    private void add(String row) {
        List<String> rows = Cities.rows(this);
        rows.removeIf(r -> Cities.name(r).equals(Cities.name(row)));
        if (rows.size() < Cities.MOST) rows.add(row);
        Cities.save(this, rows);
        finish(); // the home screen sees the change when it comes back
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int key = e.getKeyCode() == KeyEvent.KEYCODE_ENTER ? KeyEvent.KEYCODE_DPAD_CENTER : e.getKeyCode();
        boolean back = key == KeyEvent.KEYCODE_BACK;
        if (!back && (key < KeyEvent.KEYCODE_DPAD_UP || key > KeyEvent.KEYCODE_DPAD_CENTER)) return super.dispatchKeyEvent(e);
        if (e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() > 0 && (back || key == KeyEvent.KEYCODE_DPAD_CENTER)) return true;
        if (back && choices != null) choices = null;
        else if (back) entry.onBack();
        else if (choices != null) choices.onKey(key);
        else entry.onKey(key);
        view.invalidate();
        return true;
    }
}
