package com.ivantrj.glasslauncher;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.ivantrj.glasslauncher.Motion.OUT;
import static com.ivantrj.glasslauncher.Motion.RISE;
import static com.ivantrj.glasslauncher.Motion.SETTLE;
import static com.ivantrj.glasslauncher.Motion.TRAVEL;

/**
 * What the home screen is showing: where the camera stands, what hour the light is at,
 * which place is in front and what is chosen. StageView and FrontView only draw it.
 */
final class HomeScene {

    static final int LIGHT = 0, PHOTO = 1, BLACK = 2;
    static final int HOME = 0, APPS = 1, FORECAST = 2, REST = 3;
    static final float HOUR = 3_600_000f;

    /** Horizon, step forward, far city shown, names shown, ground shown, sideways: clock, far clock, far name. */
    private static final float[][] CAMERAS = {
            {400, 0, 1, 1, 1, 0, 0, 0}, {236, -.85f, 1, 0, 1, 737, -319, -531},
            {400, 0, 0, 1, 1, 0, 0, 0}, {520, .1f, 1, 1, 1, -87, 37, 0}};
    private static final float[] PHOTO_REST = {888, -1, 0, 0, 0, -1514, 0, 0};

    final FocusState state;
    final Places places;
    final Motion motion;
    private final Motion.Value[] camera = new Motion.Value[8];
    /** Hours added to the real time by pushing the clock, or by the replay of the day. */
    final Motion.Value shift;
    /** How much one city's light has taken the stage, and the note being written. */
    final Motion.Value over, written;
    final Motion.Value[] view = new Motion.Value[4];
    final Motion.Value pushing;
    private final Map<String, Motion.Value> chosen = new HashMap<>();
    private StageLight.Scene light = new StageLight.Scene();
    private String chosenKey = "";
    WeatherData.City only;
    int mode = LIGHT, shown = HOME;
    Feast feast; // what stands between the clocks and lies on everything, or null
    String birthday = ""; // whose, today: the cake, and the name across the clock
    boolean moving; // a block of the dock is being moved

    HomeScene(FocusState state, Places places, Motion.Frame frame) {
        this.state = state;
        this.places = places;
        motion = new Motion(frame);
        for (int i = 0; i < camera.length; i++) camera[i] = motion.value(CAMERAS[HOME][i], true);
        shift = motion.value(0, true);
        over = motion.value(0, true);
        written = motion.value(1, true);
        for (int i = 0; i < view.length; i++) view[i] = motion.value(i == HOME ? 1 : 0, false);
        pushing = motion.value(0, false);
    }

    float horizon() { return camera[0].v; }
    float step() { return camera[1].v; }
    float far() { return camera[2].v; }
    float names() { return camera[3].v; }
    float ground() { return camera[4].v; }
    float clockX() { return camera[5].v; }
    float farX() { return camera[6].v; }
    float farNameX() { return camera[7].v; }

    long time() { return System.currentTimeMillis() + (long) (shift.v * HOUR); }

    // ---------------------------------------------------------------- what is on the stage

    void show(int what, long ms) {
        shown = what;
        float[] to = what == REST && mode == PHOTO ? PHOTO_REST : CAMERAS[what];
        for (int i = 0; i < camera.length; i++) camera[i].go(to[i], ms, TRAVEL);
        for (int i = 0; i < view.length; i++) view[i].go(i == what ? 1 : 0, Math.min(ms, 1200), TRAVEL);
    }

    void openForecast(WeatherData.City city) {
        only = city;
        over.go(1, 800, TRAVEL);
        if (shown != FORECAST) show(FORECAST, 900);
        motion.wake();
    }

    void closeForecast() {
        over.go(0, 800, TRAVEL, () -> only = null);
        show(HOME, 900);
    }

    /** The day plays again from sunrise while the apps sink, then stops at the present minute. */
    void rest() {
        show(REST, 2600);
        if (mode != LIGHT || places.home == null) return;
        long now = System.currentTimeMillis();
        Sun.Day day = places.home.sun(now);
        float from = now > day.rise + HOUR ? (day.rise - now) / HOUR - .6f : -10;
        shift.go(from, 1400, TRAVEL, () -> shift.go(0, 6500, TRAVEL));
    }

    void wakeUp() {
        show(HOME, 600);
        shift.go(0, 600, OUT);
    }

    // ---------------------------------------------------------------- what is chosen

    /** 1 when chosen, a little more on the way up: things stand up with a small spring. */
    float raised(String key) {
        Motion.Value v = chosen.get(key);
        return v == null ? 0 : v.v;
    }

    static String app(boolean dock, int i) { return (dock ? "dock" : "grid") + i; }

    private String key() {
        switch (state.zone) {
            case FocusState.TOP: return "top" + state.topIdx;
            case FocusState.DOCK: return app(true, state.dockIdx);
            case FocusState.GRID: return app(false, state.gridIdx);
            case FocusState.CITY: return "city" + state.cityIdx;
            case FocusState.CLOCK: return "clock";
            case FocusState.MUSIC: return "music";
            case FocusState.FAMILY: return "family";
            default: return "note";
        }
    }

    void focus(boolean animate) {
        String key = key();
        boolean stage = key.equals("note") || key.equals("clock");
        if (!key.equals(chosenKey)) {
            Motion.Value old = chosen.get(chosenKey);
            if (old != null) old.go(0, animate ? 220 : 1, SETTLE);
            chosenKey = key;
        }
        Motion.Value now = chosen.computeIfAbsent(key, k -> motion.value(0, stage));
        now.go(1, animate ? 420 : 1, RISE);
        boolean clock = state.zone == FocusState.CLOCK;
        if (!clock && pushing.target() == 1) shift.go(0, 900, TRAVEL);
        pushing.go(clock ? 1 : 0, 600, TRAVEL);
        int want = state.zone == FocusState.GRID ? APPS : HOME;
        if (shown == HOME || shown == APPS) show(want, animate ? 700 : 1);
        motion.wake();
    }

    /** Left and Right on the clock: a quarter of an hour each time, on round quarters. */
    void pushHour(int direction) {
        long now = System.currentTimeMillis(), quarter = 15 * 60_000L;
        long goal = Math.round((now + shift.target() * (double) HOUR + direction * quarter) / quarter) * quarter;
        shift.go((goal - now) / HOUR, 260, OUT);
    }

    /** The time written on the clocks: it jumps from quarter to quarter while the light glides. */
    long clockTime() {
        boolean push = pushing.target() == 1;
        return System.currentTimeMillis() + (push ? Math.round(shift.target() * (double) HOUR) : 0);
    }

    // ---------------------------------------------------------------- light

    /** Altitude and azimuth over a city right now; when one city takes the stage the others follow it. */
    double[] sun(WeatherData.City c) {
        long ms = time();
        double[] s = Sun.at(ms, c.latitude, c.longitude);
        if (only != null && over.v > 0) {
            double[] o = Sun.at(ms, only.latitude, only.longitude);
            s[0] += (o[0] - s[0]) * over.v;
            if (over.v > .5f) s[1] = o[1];
        }
        return s;
    }

    float cloud(WeatherData.City c) { return only == null ? c.cloud() : c.cloud() + (only.cloud() - c.cloud()) * over.v; }

    StageLight.Scene light() { return light; }

    /** The light of this very moment; each one is a new object, mixed on another thread. */
    StageLight.Scene mixLight() {
        StageLight.Scene s = new StageLight.Scene();
        List<WeatherData.City> near = places.lights();
        int n = near.size();
        for (int i = 0; i < Places.ROW; i++) {
            WeatherData.City c = n == 0 ? places.far : near.get(n > Places.ROW ? Math.round(i * (n - 1) / (Places.ROW - 1f)) : Math.min(i, n - 1));
            s.row[i] = c == null ? Daylight.tone(16, 0) : Daylight.tone(sun(c)[0], cloud(c));
        }
        s.far = places.far == null ? null : Daylight.tone(sun(places.far)[0], cloud(places.far));
        s.farShare = far();
        s.horizon = horizon();
        s.veil = names();
        s.top = 1 - view[APPS].v;
        double az = places.home == null ? 180 : sun(places.home)[1];
        s.sunX = 960 + (float) Math.tan(Math.toRadians(Math.max(-70, Math.min(70, az - 180)))) * 900;
        boolean plain = mode == LIGHT;
        s.inkRight = plain && Daylight.inkOn(s.row[2][0]);
        s.inkLeft = plain && Daylight.inkOn(s.far == null || far() < .5f ? s.row[0][0] : s.far[0]);
        s.inkRow = plain && Daylight.inkOn(Daylight.mix(s.row[1][2], s.row[1][3], .5f));
        s.inkFar = plain && s.far != null && Daylight.inkOn(Daylight.mix(s.far[2], s.far[3], .4f));
        light = s;
        return s;
    }
}
