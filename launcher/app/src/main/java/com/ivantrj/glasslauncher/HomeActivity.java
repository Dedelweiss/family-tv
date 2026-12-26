package com.ivantrj.glasslauncher;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static com.ivantrj.glasslauncher.FocusState.CITY;
import static com.ivantrj.glasslauncher.FocusState.CLOCK;
import static com.ivantrj.glasslauncher.FocusState.DOCK;
import static com.ivantrj.glasslauncher.FocusState.GRID;
import static com.ivantrj.glasslauncher.FocusState.MUSIC;
import static com.ivantrj.glasslauncher.FocusState.NOTE;
import static com.ivantrj.glasslauncher.FocusState.TOP;

/**
 * The home screen. This class only wires the pieces together: the lifecycle, the app
 * lists and what each key does. Focus rules live in FocusState, what is shown in
 * HomeScene, drawing in StageView and FrontView, keys in HomeKeys, the background in
 * Ambiance, editing in AppActions.
 */
public class HomeActivity extends Activity implements HomeKeys.Host, Ambiance.Host, AppActions.Host, CalmMode.Host {

    private static final int WIFI = 0, AMBIANCE = 1;

    private StageView stage;
    private FrontView front;
    private FamilyView family;
    private View photoLayer;
    private HomeScene scene;
    private FrontWords words;
    private FrontBlocks blocks;
    private List<String> shownCities;
    private FocusState state;
    private WifiName wifi;
    private Weather weather;
    private NowPlaying nowPlaying;
    private Wallpaper wallpaper;
    private SideMenu menu;
    private Panel panel;
    private CalmMode calm;
    private Ambiance ambiance;
    private SharedAlbum album;
    private AppActions actions;
    private HomeKeys keys;

    /** Away longer than this, the family starts again from the first app. */
    private static final long FORGET_MS = 10 * 60_000L;

    private boolean stopped = true;
    private long leftAt;
    private long loadedConfigStamp;
    private SharedPreferences prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        prefs = getSharedPreferences("focus", MODE_PRIVATE);
        stage = findViewById(R.id.stage);
        front = findViewById(R.id.front);
        photoLayer = findViewById(R.id.photoLayer);
        menu = findViewById(R.id.menu);
        panel = new Panel(findViewById(R.id.panelOverlay), findViewById(R.id.panelBox));
        state = new FocusState(FrontWords.TOP.length);
        setUpScene();
        setUpAmbiance();
        actions = new AppActions(this, menu, state, this);
        keys = new HomeKeys(this);
        if (System.currentTimeMillis() - prefs.getLong("leftAt", 0) < FORGET_MS) state.restore(prefs);
        registerReceiver(packageReceiver, packageFilter());
        loadApps();
    }

    private void setUpScene() {
        Look look = new Look(this);
        List<WeatherData.City> cities = WeatherData.parse((shownCities = Cities.rows(this)).toArray(new String[0]));
        Places places = new Places(cities);
        state.setCities(places.far != null, places.row.size());
        scene = new HomeScene(state, places, this::redraw);
        nowPlaying = new NowPlaying(this, main, this::onMusic);
        weather = new Weather(cities, io, main, this::refresh);
        stage.attach(scene, look);
        NoteBook.open(getFilesDir());
        stage.paper().set(FamilyNote.load(getFilesDir()));
        words = new FrontWords(scene, look, nowPlaying, stage.paper());
        blocks = new FrontBlocks(scene, look);
        front.attach(scene, words, blocks);
        family = findViewById(R.id.family);
        family.attach(scene, look, FamilyMembers.shown(getSharedPreferences("glass", MODE_PRIVATE)));
        menu.attach(look);
        wifi = new WifiName(this, main, name -> {
            words.wifi = look.cut(name, 32, 300);
            scene.motion.wake();
        });
    }

    private void setUpAmbiance() {
        SharedPreferences glass = getSharedPreferences("glass", MODE_PRIVATE);
        calm = new CalmMode(this, main, glass);
        wallpaper = new Wallpaper(findViewById(R.id.wallpaper), getFilesDir(), io, main);
        PhotoStore store = new PhotoStore(getFilesDir(), PhotoStore.PHONE);
        PhotoStore albumStore = new PhotoStore(getFilesDir(), PhotoStore.ALBUM);
        album = new SharedAlbum(getFilesDir(), albumStore, getSharedPreferences("album", MODE_PRIVATE), main,
                () -> ambiance.onPhotosChanged());
        PhotoBackground photos = new PhotoBackground(findViewById(R.id.photoA), findViewById(R.id.photoB), io, main, file -> words.credit(ambiance == null ? "" : ambiance.credit(file)));
        ambiance = new Ambiance(wallpaper, photoLayer, photos, store, album, menu, calm, glass, io, main, this);
    }

    private static IntentFilter packageFilter() {
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addDataScheme("package");
        return f;
    }

    @Override
    protected void onStart() {
        super.onStart();
        stopped = false;
        if (leftAt > 0 && System.currentTimeMillis() - leftAt > FORGET_MS && state.toDock()) focus(false);
        IntentFilter timeFilter = new IntentFilter(Intent.ACTION_TIME_TICK);
        timeFilter.addAction(Intent.ACTION_TIME_CHANGED);
        timeFilter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(timeReceiver, timeFilter);
        wifi.start();
        weather.refreshIfStale();
        nowPlaying.start();
        ambiance.start();
        calm.start();
        wallpaper.load();
        refresh();
        snow();
        main.post(this::onCities); // one may have been added by its name
        if (configStamp() != loadedConfigStamp) loadApps(); // dock.txt / hidden.txt edited
    }

    @Override
    protected void onStop() {
        super.onStop();
        stopped = true;
        snow();
        leftAt = System.currentTimeMillis();
        prefs.edit().putLong("leftAt", leftAt).apply();
        unregisterReceiver(timeReceiver);
        wifi.stop();
        nowPlaying.stop();
        ambiance.stop();
        calm.stop();
        if (scene.shown == HomeScene.FORECAST) scene.closeForecast();
        menu.close();
        panel.close(); // the phone's inbox never stays open behind an app
    }

    @Override
    protected void onPause() {
        super.onPause();
        state.save(prefs);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(packageReceiver);
        io.shutdownNow();
        stage.release();
        album.shutdown();
    }

    /** Home pressed. From an app: keep the remembered focus. Already home: go back to the dock. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.getBooleanExtra("reload", false)) { // sent by configure.sh
            loadApps();
            wallpaper.forceReload();
            ambiance.onPhotosChanged();
            return;
        }
        menu.close();
        panel.close();
        if (scene.shown == HomeScene.FORECAST) scene.closeForecast();
        if (!stopped && state.toDock()) focus(true);
    }

    private final BroadcastReceiver timeReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            weather.refreshIfStale();
            ambiance.onMinute();
            refresh();
            if (System.currentTimeMillis() / 60_000 % 10 == 0) snow();
        }
    };

    // ---------------------------------------------------------------- drawing

    private void redraw(boolean stageMoved) {
        if (stageMoved) stage.change();
        front.invalidate();
        family.follow();
        if (scene.mode == HomeScene.PHOTO) photoLayer.getForeground().setAlpha(Math.round(255 - 140 * scene.view[HomeScene.REST].v));
    }

    /** The minute, the weather or the background changed. */
    private void refresh() {
        words.refresh();
        meetFamily(); // the days go by
        SharedPreferences glass = getSharedPreferences("glass", MODE_PRIVATE);
        scene.feast = Feast.shown(glass, LocalDate.now());
        scene.birthday = Birthdays.shown(glass, Birthdays.family(getFilesDir()), LocalDate.now());
        stage.change();
        scene.motion.wake();
    }

    private void focus(boolean animate) {
        scene.focus(animate);
        blocks.scrollToFocus();
    }

    // ---------------------------------------------------------------- apps and music

    private void loadApps() {
        loadedConfigStamp = configStamp();
        Context app = getApplicationContext();
        io.execute(() -> {
            AppLoader.Result result = AppLoader.load(app);
            main.post(() -> {
                state.setApps(result.dock, result.grid);
                actions.hidden = result.hidden;
                meetFamily();
                focus(false);
            });
        });
    }

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { loadApps(); }
    };

    /** Changes whenever dock.txt or hidden.txt is added, edited or removed. */
    private long configStamp() {
        long stamp = 0;
        for (String name : new String[] {"dock.txt", "hidden.txt"}) {
            File f = new File(getFilesDir(), name);
            if (f.isFile()) stamp = stamp * 31 + f.lastModified() + f.length();
        }
        return stamp;
    }

    private void onMusic() {
        if (state.setMusic(nowPlaying.shown())) focus(true);
        scene.motion.wake();
    }

    // ---------------------------------------------------------------- keys (HomeKeys.Host)

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        return keys.dispatch(event) || super.dispatchKeyEvent(event);
    }

    @Override
    public boolean wake() {
        ambiance.onKey();
        return calm.onKey();
    }

    @Override
    public boolean modalKey(int key) {
        if (panel.isOpen()) panel.onKey(key);
        else if (menu.isOpen()) menu.onKey(key);
        else if (actions.isMoving()) actions.onMoveKey(key);
        else if (scene.shown == HomeScene.FORECAST) forecastKey(key);
        else return false;
        return true;
    }

    /** Left and Right go from city to city, anything else leaves. */
    private void forecastKey(int key) {
        int d = key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
        if (d == 0) {
            scene.closeForecast();
            return;
        }
        int i = state.cityIdx + d;
        if (scene.places.at(i) == null) return;
        state.cityIdx = i;
        scene.focus(true);
        scene.openForecast(scene.places.at(i));
        stage.change();
    }

    @Override
    public void move(int key) {
        if (state.zone == CLOCK && (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            scene.pushHour(key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
            return;
        }
        boolean moved;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT: moved = state.left(); break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: moved = state.right(); break;
            case KeyEvent.KEYCODE_DPAD_UP: moved = state.up(); break;
            case KeyEvent.KEYCODE_DPAD_DOWN: moved = state.down(); break;
            default: moved = state.toDock(); break; // Back
        }
        if (moved) focus(true);
    }

    @Override
    public void select() {
        switch (state.zone) {
            case TOP:
                if (state.topIdx == AMBIANCE) ambiance.showMenu();
                else AppActions.openSettings(this, state.topIdx == WIFI);
                break;
            case MUSIC: nowPlaying.togglePlayPause(); break;
            case NOTE: writeNote(); break;
            case FocusState.FAMILY: ambiance.showPeople(); break;
            case CITY: scene.openForecast(scene.places.at(state.cityIdx)); break;
            case CLOCK:
                if (state.toDock()) focus(true);
                break;
            default:
                AppInfo app = state.focusedApp();
                if (app == null) return;
                launch(app.launchIntent);
        }
    }

    @Override
    public void longSelect() {
        boolean onApp = state.zone == DOCK || state.zone == GRID;
        if (onApp) actions.showFor(state.focusedApp());
        else ambiance.showMenu();
    }

    // ---------------------------------------------------------------- rest, note and background

    @Override public void rest() {
        menu.close();
        if (state.zone != DOCK && state.toDock()) focus(true);
        scene.rest();
    }

    @Override public void wakeUp() { scene.wakeUp(); }

    @Override public void onBackground(int mode) {
        scene.mode = mode;
        if (scene.shown == HomeScene.REST) scene.show(HomeScene.REST, 600);
        refresh();
    }

    @Override public void openFamily() { startActivity(new Intent(this, GamesActivity.class).putExtra(GamesActivity.FAMILY, true)); }
    @Override public void onSeason() {
        refresh();
        snow();
    }

    private void snow() {
        SnowFall snow = findViewById(R.id.snow);
        boolean party = !scene.birthday.isEmpty();
        if ((scene.feast != null || party) && !stopped) snow.shower(party ? null : scene.feast); else snow.stop();
    }

    /** An option was linked or taken away: everything that uses it starts again. */
    @Override public void onOptions() { recreate(); }

    /** The whole scene is built around its cities: it starts again with the new ones. */
    @Override public void onCities() { if (!Cities.rows(this).equals(shownCities)) recreate(); }
    @Override public void showFamily(List<FamilyMembers.Member> members) {
        family.show(members);
        meetFamily();
    }

    /** They can be chosen while they have something to offer. */
    private void meetFamily() {
        String offer = FamilyMenu.offer(this);
        family.offer(offer, FamilyMenu.sign(this));
        if (state.setFamily(!offer.isEmpty())) focus(true);
    }

    @Override public int hiddenApps() { return actions.hidden.size(); }

    @Override public void showHiddenApps() { actions.showHidden(); }

    @Override public boolean hasNote() { return !stage.paper().empty(); }

    @Override public void writeNote() {
        PhotoStore store = new PhotoStore(getFilesDir(), PhotoStore.PHONE);
        panel.show(new PairingPanel(this, store, PairingPanel.NOTE, main, panel::close, ambiance::onPhotosChanged, this::onNote, name -> {}));
    }

    /** The pen writes it again on the TV, in the order it was written on the phone. */
    @Override public void onNote(FamilyNote note) {
        NoteBook.add(getFilesDir(), note);
        note.save(getFilesDir());
        stage.paper().replace(note);
        scene.written.set(-1);
        scene.written.go(0, 1500, Motion.LINEAR, () -> scene.written.go(1, Math.min(9000, 900 + note.points * 9L), Motion.SETTLE));
    }

    @Override public void announce(String text) {
        words.say(text);
        main.removeCallbacks(hush);
        main.postDelayed(hush, 12_000);
    }

    private final Runnable hush = () -> words.say("");

    @Override public void cheer() {
        if (state.toDock()) focus(true); // the grid hides them, and what is said
        family.cheer();
    }

    @Override public void eraseNote() {
        FamilyNote.delete(getFilesDir());
        stage.paper().set(null);
        refresh();
    }

    // ---------------------------------------------------------------- what the menus ask for

    @Override public void showPanel(Panel.Content c) { panel.show(c); }

    @Override public void closePanel() { panel.close(); }

    @Override public void reloadApps() { loadApps(); }

    @Override public void refocus() { focus(true); }

    @Override public void setMoving(boolean moving) {
        scene.moving = moving;
        scene.motion.wake();
    }

    @Override public void launch(Intent intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "Impossible d'ouvrir ceci", Toast.LENGTH_SHORT).show();
        }
    }
}
