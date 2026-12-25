package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** The journey: the map, one step at a time with its hour and its weather, and the photos sent from there. */
final class TripScreen extends View {

    interface Host {
        /** Read off the main thread, then {@code onPicture}. */
        void load(TripPhoto photo, boolean large);
        void leave();
    }

    private static final float X = 96, FLOOR = 1040, HIGH = 118;

    private final Look look;
    private final Trip trip;
    private final Host host;
    private final TripMap map;
    private final Paint veil = new Paint(), foot = new Paint();
    final List<WeatherData.City> cities = new ArrayList<>(); // one for each step, then where the traveller says to be
    private List<TripPhoto> photos = new ArrayList<>();
    private WeatherData.City told;     // the place written under the last photo, when it is another one
    private int focus, open = -1;      // the step chosen; the photo shown large, among those of the step
    private boolean near;              // the map stands close to the step
    private TripPhoto printed, shown;  // whose pictures these are
    private Bitmap print, large;
    private long last;

    TripScreen(Context context, Look look, Trip trip, Host host) {
        super(context);
        this.look = look;
        this.trip = trip;
        this.host = host;
        map = new TripMap(context, look, trip);
        for (Trip.Stop s : trip.stops) cities.add(new WeatherData.City(s.name, "" + s.lat, "" + s.lon, s.zone));
        veil.setShader(new LinearGradient(0, 0, 1060, 0, new int[] {0xF0081C18, 0xD0081C18, 0x00081C18}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
        foot.setShader(new LinearGradient(0, 780, 0, 1080, 0x00081C18, 0xE0081C18, Shader.TileMode.CLAMP));
        focus = Math.max(0, now());
        minute();
    }

    private int now() { return trip.at(System.currentTimeMillis()); }

    void minute() {
        map.light(System.currentTimeMillis());
        invalidate();
    }

    void setPhotos(List<TripPhoto> list) {
        photos = list;
        open = -1;
        choose();
    }

    /** {@code city}: where the last photo was taken, by its caption; null when the calendar is right. */
    void setTold(WeatherData.City city) {
        told = city;
        invalidate();
    }

    void onPicture(TripPhoto photo, boolean big, Bitmap bmp) {
        if (big && photo == shown) large = bmp;
        else if (!big && photo == printed) print = bmp;
        invalidate();
    }

    /** The photos of the chosen step, the newest first. */
    private List<TripPhoto> here() {
        List<TripPhoto> out = new ArrayList<>();
        for (TripPhoto p : photos) if (trip.at(p.taken) == focus) out.add(p);
        return out;
    }

    private void choose() {
        List<TripPhoto> list = here();
        TripPhoto first = list.isEmpty() ? null : list.get(0);
        if (first != printed) {
            printed = first;
            print = null;
            if (first != null) host.load(first, false);
        }
        invalidate();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas c) {
        long time = SystemClock.uptimeMillis();
        float dt = last == 0 ? 16 : Math.min(50, time - last);
        last = time;
        c.scale(getWidth() / (float) Look.W, getHeight() / (float) Look.H);
        if (open >= 0) {
            photo(c);
            return;
        }
        int now = now();
        long ms = System.currentTimeMillis();
        boolean travelling = now >= 0 && !trip.over(ms);
        double[] traveller = !travelling ? null : told != null ? new double[] {told.latitude, told.longitude} : place(now);
        boolean moving = map.move(!near ? null : focus == now && traveller != null ? traveller : place(focus), dt);
        map.draw(c, now, focus, traveller);
        c.drawRect(0, 0, 1060, Look.H, veil);
        c.drawRect(0, 780, Look.W, Look.H, foot);
        words(c, now, travelling, ms);
        paper(c, now, ms);
        steps(c, now);
        if (moving) postInvalidateOnAnimation();
        else last = 0;
    }

    private double[] place(int i) { return new double[] {trip.stops.get(i).lat, trip.stops.get(i).lon}; }

    private void words(Canvas c, int now, boolean travelling, long ms) {
        Trip.Stop s = trip.stops.get(focus);
        boolean today = travelling && focus == now;
        WeatherData.City city = today && told != null ? told : cities.get(focus);
        ZoneId zone = Places.zone(city);
        long before = trip.daysBefore(focus, ms);
        String line = today ? trip.who + " est ici" : before <= 0 ? "Étape passée" : now < 0 && focus == 0 ? "Départ dans " + days(before) : "Dans " + days(before);
        look.say(c, line, X, 96, 40, Look.PLAYERS[1], Paint.Align.LEFT);
        float size = Math.min(132, 132 * 700 / Math.max(700, look.titleWidth(city.name, 132)));
        look.solidTitle(c, city.name, X, 236, size, Look.CREAM, 0xFFB23A1E);
        look.titleFit(c, Places.clock(ms, zone), X, 452, 210, 620, Look.CREAM, Paint.Align.LEFT);
        float y = 520;
        String sky = (city.loaded() ? Math.round(city.temp) + "°, " : "") + Places.line(city, ms);
        for (String text : new String[] {"heure de là-bas", sky, dates(s, today, ms), today ? Trip.call(ZoneId.systemDefault(), zone, ms) : ""}) {
            for (String part : look.wrap(text, 34, 620)) {
                look.say(c, part, X, y, 34, Look.CREAM, Paint.Align.LEFT);
                y += 48;
            }
        }
    }

    private static String days(long n) { return n == 1 ? "1 jour" : n + " jours"; }

    private static String dates(Trip.Stop s, boolean today, long ms) {
        if (!today) return Trip.dates(s, ms);
        long day = java.time.temporal.ChronoUnit.DAYS.between(s.from, Trip.day(ms, s.zone)) + 1;
        return Trip.dates(s, ms) + ", jour " + day;
    }

    /** The last photo of the step, printed and laid on the sea; before that, where they will come from. */
    private void paper(Canvas c, int now, long ms) {
        if (printed == null && focus > Math.max(0, now)) return;
        float w = 420, h = 372, x = 1404, y = 500;
        c.save();
        c.rotate(2.6f, x + w / 2, y + h / 2);
        look.rect(c, x + 14, y + 16, w, h, Look.alpha(Look.INK, .45f));
        look.rect(c, x, y, w, h, 0xFFFFF4E0);
        look.rect(c, x + 16, y + 16, w - 32, 270, 0xFFDCCFB4);
        if (printed == null) look.piece(c, "suitcase0", x + w / 2, y + 268, 210);
        if (print != null) crop(c, print, x + 16, y + 16, w - 32, 270);
        String title = "", under = "";
        if (printed != null) {
            title = Trip.words(printed.caption);
            under = Trip.ago(printed.taken, ms, Places.zone(cities.get(focus))) + (here().size() > 1 ? ", OK : les " + here().size() + " photos" : ", OK : en grand");
        } else {
            title = now < 0 ? "Bientôt" : "Pas encore de photo";
            under = now < 0 ? "La première photo se posera ici" : "Les prochaines se poseront ici";
        }
        if (title.isEmpty()) look.say(c, under, x + 20, y + 338, 26, Look.INK, Paint.Align.LEFT);
        else {
            look.titleFit(c, look.cut(title, 34, w), x + 20, y + 322, 34, w - 40, Look.INK, Paint.Align.LEFT);
            look.say(c, look.cut(under, 24, w - 40), x + 20, y + 354, 24, Look.INK, Paint.Align.LEFT);
        }
        c.restore();
    }

    /** Fills the frame, like a print. */
    private void crop(Canvas c, Bitmap b, float x, float y, float w, float h) {
        float k = Math.max(w / b.getWidth(), h / b.getHeight()), pw = b.getWidth() * k, ph = b.getHeight() * k;
        c.save();
        c.clipRect(x, y, x + w, y + h);
        look.sheet(c, b, x + (w - pw) / 2, y + (h - ph) * .4f, pw, ph);
        c.restore();
    }

    private void steps(Canvas c, int now) {
        int n = trip.stops.size();
        float step = 1728f / n, w = step - 18;
        for (int i = 0; i < n; i++) {
            Trip.Stop s = trip.stops.get(i);
            boolean on = i == focus;
            float x = X + i * step, h = HIGH + (on ? 22 : 0);
            int face = on ? Look.PLAYERS[1] : i == now ? 0xFFB23A1E : i < now ? 0xFF2F6F58 : Look.SLAB, ink = Look.readableOn(face);
            look.block(c, x, FLOOR - h, w, h, 16, face);
            look.titleFit(c, s.name, x + 20, FLOOR - h + 58, 44, w - 40, ink, Paint.Align.LEFT);
            look.say(c, look.cut(Trip.date(s.from, 0) + " – " + Trip.date(s.to, s.from.getYear()), 26, w - 30), x + 20, FLOOR - h + 98, 26, ink, Paint.Align.LEFT);
        }
    }

    private void photo(Canvas c) {
        List<TripPhoto> list = here();
        c.drawColor(0xFF081C18);
        if (large != null) {
            float k = Math.min(1920f / large.getWidth(), 1080f / large.getHeight()), w = large.getWidth() * k, h = large.getHeight() * k;
            look.sheet(c, large, (1920 - w) / 2, (1080 - h) / 2, w, h);
        }
        c.drawRect(0, 780, Look.W, Look.H, foot);
        String title = Trip.words(shown.caption), when = Trip.ago(shown.taken, System.currentTimeMillis(), Places.zone(cities.get(focus)));
        if (!title.isEmpty()) look.titleFit(c, title, X, 976, 60, 1500, Look.CREAM, Paint.Align.LEFT);
        look.say(c, trip.stops.get(focus).name + ", " + when, X, 1030, 34, Look.CREAM, Paint.Align.LEFT);
        look.say(c, open + 1 + " / " + list.size(), Look.W - X, 1030, 34, Look.CREAM, Paint.Align.RIGHT);
    }

    // ---------------------------------------------------------------- keys

    void key(int key) {
        int d = key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
        if (open >= 0) {
            if (d == 0) close();
            else show(Math.max(0, Math.min(here().size() - 1, open + d)));
        } else if (d != 0) {
            focus = Math.max(0, Math.min(trip.stops.size() - 1, focus + d));
            near = true;
            choose();
        } else if (key == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (!here().isEmpty()) show(0);
            else near = !near;
        }
        invalidate();
    }

    private void show(int i) {
        open = i;
        TripPhoto p = here().get(i);
        if (p == shown) return;
        shown = p;
        large = null;
        host.load(p, true);
    }

    private void close() {
        open = -1;
        shown = null;
        large = null;
    }

    /** From the photo to the step, to the whole map, then home. */
    void back() {
        if (open >= 0) close();
        else if (near) {
            near = false;
            focus = Math.max(0, now());
            choose();
        } else host.leave();
        invalidate();
    }
}
