package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;

import java.time.ZoneId;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static com.ivantrj.glasslauncher.GiantClock.PAD;
import static com.ivantrj.glasslauncher.GiantClock.VANISH_X;

/**
 * The stage: sky, ground, the two clocks with the shadow the real sun gives them, and the
 * family's note. It is kept as one picture by the graphics chip, and drawn again only
 * when the light, the camera or the minute changes.
 */
public final class StageView extends View {

    private static final int BLACK = 0xFF0A0F0D;

    private HomeScene scene;
    private Look look;
    private final StageLight light = new StageLight(this::invalidate);
    private boolean changed = true;
    private final NotePaper paper = new NotePaper();
    private GiantClock home, far;
    private final GiantClock.Print[] prints = new GiantClock.Print[2];
    private final String[] wanted = new String[2];
    private final long[] minutes = new long[2];
    private final Feast[] trims = new Feast[2];
    private FeastPiece piece, cake; // only on their days
    private Feast stood; // whose piece it is
    private Bunting bunting;
    private final int[] dresses = new int[2];
    private final ZoneId[] zones = new ZoneId[2];
    private final ExecutorService printer = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final Rect source = new Rect();
    private final RectF target = new RectF();

    public StageView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    void attach(HomeScene s, Look l) {
        scene = s;
        look = l;
        home = new GiantClock(getContext(), 1286, 1, 436, 1076, .055f, 38, true);
        far = new GiantClock(getContext(), 322, 2.3f, 178, 452, .045f, 3, false);
    }

    NotePaper paper() { return paper; }

    void release() {
        printer.shutdownNow();
        light.release();
    }

    /** The light, the camera, the minute or the weather moved: a new light has to be mixed. */
    void change() {
        changed = true;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (scene == null) return;
        StageLight.Scene now = changed ? scene.mixLight() : scene.light();
        canvas.scale(getWidth() / 1920f, getHeight() / 1080f);
        if (scene.mode == HomeScene.LIGHT) {
            if (changed) light.mix(now);
            light.drawGround(canvas, scene.horizon());
        } else if (scene.mode == HomeScene.BLACK) {
            canvas.drawColor(BLACK);
        }
        WeatherData.City here = scene.places.home, there = scene.places.far;
        if (there != null && scene.far() > .02f) shade(canvas, far, 1, there);
        if (here != null) shade(canvas, home, 0, here);
        if (scene.mode == HomeScene.LIGHT) {
            light.drawVeil(canvas, scene.horizon());
            light.drawGrain(canvas);
        }
        boolean front = paper.pictured() && scene.raised("note") > .02f; // a chosen picture comes before the far clock
        if (!front) drawNote(canvas);
        if (there != null) stand(canvas, far, 1, there);
        if (!scene.birthday.isEmpty()) { // the cake takes the place of the tree for a day
            if (cake == null) cake = new FeastPiece(getContext(), "birthday", "birthday_lights");
            cake.draw(canvas, scene);
        } else if (scene.feast != null) {
            if (stood != scene.feast) piece = new FeastPiece(getContext(), scene.feast.piece, scene.feast.lamps);
            stood = scene.feast;
            piece.draw(canvas, scene);
        }
        if (front) drawNote(canvas);
        stand(canvas, home, 0, here);
        changed = false;
    }

    // ---------------------------------------------------------------- clocks

    private float offset(GiantClock b) { return b == far ? scene.farX() : scene.clockX(); }

    private void stand(Canvas c, GiantClock b, int i, WeatherData.City city) {
        boolean lamp = city != null && scene.sun(city)[0] < -3;
        ZoneId zone = i == 0 && scene.only != null ? Places.zone(scene.only) : Places.zone(city);
        order(b, i, scene.clockTime() / 60_000, zone, scene.mode == HomeScene.PHOTO ? GiantClock.PHOTO
                : lamp || scene.mode == HomeScene.BLACK ? GiantClock.NIGHT : GiantClock.DAY);
        GiantClock.Print p = prints[i];
        float show = i == 1 ? scene.far() : 1;
        if (p == null || show < .01f) return;
        float k = 1 / (b.distance - scene.step()), s = b.distance * k;
        float x = VANISH_X + (b.x - VANISH_X + offset(b)) * s, y = scene.horizon() + GiantClock.GROUND * k;
        target.set(x - b.w / 2f * s, y - b.base * s, x + b.w / 2f * s, y + (b.h - b.base) * s);
        paint.setColor(0xFF000000);
        paint.setAlpha(Math.round(255 * show));
        c.drawBitmap(p.face, null, target, paint);
        if (i == 0 && !scene.birthday.isEmpty()) {
            if (bunting == null) bunting = new Bunting(look);
            bunting.draw(c, scene.birthday, target.left + (PAD - 14) * s, target.right - (PAD - 14) * s, target.top + (PAD - 8) * s, 34 * s, show);
        }
        float on = i == 0 ? Math.min(1, scene.raised("clock")) : 0;
        if (on > .01f) look.rect(c, target.left + PAD * s, y + 14 * s, b.room * s * on, 12 * s, 0xFFEF4A26);
    }

    /** Has the figures painted when they change; the old ones stay until the new ones are dry. */
    private void order(GiantClock b, int i, long minute, ZoneId zone, int dress) {
        Feast trim = !scene.birthday.isEmpty() && FeastTrim.hung(scene.feast) ? null : scene.feast; // the name hangs there
        if (minute == minutes[i] && dress == dresses[i] && trim == trims[i] && zone.equals(zones[i])) return;
        minutes[i] = minute;
        dresses[i] = dress;
        trims[i] = trim;
        zones[i] = zone;
        String text = Places.clock(minute * 60_000, zone), want = text + dress + trim;
        if (want.equals(wanted[i])) return;
        wanted[i] = want;
        if (printer.isShutdown()) return;
        printer.execute(() -> {
            if (!want.equals(wanted[i])) return; // the hour has been pushed further meanwhile
            GiantClock.Print p = b.print(text, dress, trim);
            main.post(() -> {
                prints[i] = p;
                invalidate();
            });
        });
    }

    /** The shadow by day, the glow of the figures on the ground by night. */
    private void shade(Canvas c, GiantClock b, int i, WeatherData.City city) {
        GiantClock.Print p = prints[i];
        if (p == null || scene.mode == HomeScene.PHOTO) return;
        double[] sun = scene.sun(city);
        float show = (i == 1 ? scene.far() : 1) * scene.ground();
        if (scene.mode == HomeScene.BLACK || sun[0] < -3) {
            cast(c, b, p.glow, 24, 180, 0xFFFF9E42, show * .8f);
        } else {
            cast(c, b, p.shadow, sun[0], sun[1], 0xFF1C6C4C, show * Daylight.smooth(-.8f, 3, (float) sun[0]) * (1 - scene.cloud(city) * .7f));
        }
    }

    /** Lays the shape of the figures on the ground, away from the sun: one flat perspective matrix. */
    private void cast(Canvas c, GiantClock b, Bitmap shape, double altitude, double azimuth, int color, float strength) {
        if (strength < .01f) return;
        double length = Math.min(b.reach, 1 / Math.tan(Math.toRadians(Math.max(altitude, 1.2)))), a = Math.toRadians(azimuth - 180);
        float r = b.distance, sin = (float) (r * length * Math.sin(a)), cos = (float) (r * length * Math.cos(a) / GiantClock.FOCAL);
        float wc = r - scene.step() - b.base * cos, hy = scene.horizon();
        float xc = (b.x - VANISH_X + offset(b)) * r - b.w / 2f * r - b.base * sin;
        matrix.setValues(new float[] {r, VANISH_X * cos + sin, VANISH_X * wc + xc, 0, hy * cos, hy * wc + GiantClock.GROUND, 0, cos, wc});
        // What would fall behind the viewer is cut off: it is below the screen anyway
        float top = cos > 0 ? Math.max(0, (.16f - wc) / cos) : 0;
        if (top >= b.base) return;
        float k = GiantClock.SHADE_SCALE;
        source.set(0, Math.round(top * k), shape.getWidth(), Math.round(b.base * k));
        target.set(0, source.top / k, b.w, source.bottom / k);
        c.save();
        c.concat(matrix);
        paint.setColor(color);
        paint.setAlpha(Math.round(255 * Math.min(1, strength)));
        c.drawBitmap(shape, source, target, paint);
        c.restore();
    }

    // ---------------------------------------------------------------- note

    private void drawNote(Canvas c) {
        float away = Math.max(scene.view[HomeScene.APPS].v, scene.view[HomeScene.FORECAST].v);
        if (away > .98f) return;
        c.save();
        boolean photo = scene.mode == HomeScene.PHOTO;
        c.translate(photo ? 0 : scene.farX() * .3f, (photo ? 0 : (scene.horizon() - 400) * .8f) - away * 520);
        float lit = 1;
        if (scene.places.far != null && !photo) lit = Daylight.smooth(-8, 6, (float) scene.sun(scene.places.far)[0]) * .6f + .4f;
        paper.draw(c, look, Math.min(1.1f, scene.raised("note")), scene.written.v, lit);
        c.restore();
    }
}
