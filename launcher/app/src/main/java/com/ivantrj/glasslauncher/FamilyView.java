package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The family at the foot of the clock, and above it the two who now have wings. A view of
 * their own, no larger than them: their small movements never have the rest drawn again.
 */
public final class FamilyView extends View {

    private static final float W = 440, H = 470, LEFT = 396, FLOOR = 426; // the ground of the group, inside the view
    private static final long FRAME = 50;
    private static final int FLAPS = 8;

    /** One of them, and the place it was given. */
    private static final class One {
        final FamilyMembers.Member who;
        final Bitmap[] art;
        float x, y;

        One(FamilyMembers.Member who, Bitmap[] art) {
            this.who = who;
            this.art = art;
        }
    }

    private HomeScene scene;
    private Look look;
    private String offer = ""; // what choosing them does
    private String[] sign = {"", "", ""};
    private float chosen, words; // how much shows of the words
    private final List<One> standing = new ArrayList<>(), flying = new ArrayList<>();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), shade = new Paint(Paint.FILTER_BITMAP_FLAG), ground = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final Runnable next = this::invalidate;
    private int light = -1;
    private long cheering; // until then they all jump
    private float seen; // how much of them shows: not over the apps, the forecast or the photos at rest

    public FamilyView(Context context, AttributeSet attrs) {
        super(context, attrs);
        shade.setColorFilter(new PorterDuffColorFilter(0xFF14523A, PorterDuff.Mode.SRC_IN));
        ground.setColor(0x4A0A211B);
    }

    void attach(HomeScene s, Look l, List<FamilyMembers.Member> members) {
        scene = s;
        look = l;
        show(members);
    }

    /** What choosing them does, or nothing; {@code words} stand there when no figure does. */
    void offer(String text, String[] words) {
        boolean same = offer.equals(text) && Arrays.equals(sign, words);
        offer = text;
        sign = words;
        if (same) return;
        follow();
        invalidate();
    }

    private boolean nobody() { return standing.isEmpty() && flying.isEmpty(); }

    /** People behind, pets in front, each row sharing the ground there is. */
    void show(List<FamilyMembers.Member> members) {
        standing.clear();
        flying.clear();
        row(FamilyMembers.of(members, FamilyMembers.PERSON), 192, 64, 270, 0);
        row(FamilyMembers.of(members, FamilyMembers.PET), 194, 136, 280, 15);
        for (FamilyMembers.Member m : FamilyMembers.of(members, FamilyMembers.WINGED)) {
            Bitmap[] beat = new Bitmap[FLAPS];
            for (int i = 0; i < FLAPS; i++) beat[i] = open(m.art + i);
            flying.add(new One(m, beat));
        }
        follow();
        invalidate();
    }

    private void row(List<FamilyMembers.Member> who, float middle, float step, float room, float floor) {
        int n = who.size();
        if (n > 1) step = Math.min(step, room / (n - 1));
        for (int i = 0; i < n; i++) {
            One o = new One(who.get(i), new Bitmap[] {open(who.get(i).art)});
            o.x = middle + (i - (n - 1) / 2f) * step;
            o.y = floor - (i % 2) * 3;
            standing.add(o);
        }
    }

    private Bitmap open(String name) {
        try (InputStream in = getContext().getAssets().open("family/" + name + ".webp")) {
            Bitmap b = BitmapFactory.decodeStream(in);
            b.setHasMipMap(true); // drawn at half its size
            return b;
        } catch (IOException e) {
            throw new IllegalStateException(e); // shipped with the app
        }
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(Math.round(MeasureSpec.getSize(w) * W / 1920), Math.round(MeasureSpec.getSize(h) * H / 1080));
    }

    /** They all jump for a moment, one after the other. */
    void cheer() {
        cheering = SystemClock.uptimeMillis() + 2600;
        invalidate();
    }

    /** The camera moved: they keep their place on the ground. */
    void follow() {
        if (scene == null) return;
        float rest = scene.view[HomeScene.REST].v, k = getWidth() / W, on = scene.raised("family");
        if (on != chosen) {
            if (chosen < .01f && on > chosen) cheering = SystemClock.uptimeMillis() + 1300; // two small jumps
            chosen = on;
            invalidate();
        }
        boolean photo = scene.mode == HomeScene.PHOTO;
        seen = 1 - Math.min(1, Math.max(scene.view[HomeScene.APPS].v, scene.view[HomeScene.FORECAST].v) * 2.2f);
        if (photo) seen *= 1 - rest;
        setVisibility(seen > .01f && !(nobody() && offer.isEmpty()) ? VISIBLE : INVISIBLE);
        float grow = 1 + .16f * (photo ? 0 : rest);
        setPivotX(getWidth() / 2f);
        setPivotY(FLOOR * k);
        setScaleX(grow);
        setScaleY(grow);
        setTranslationX(k * (LEFT + (photo ? 0 : scene.farX() * .6f)));
        setTranslationY(k * (636 - FLOOR + (photo ? 0 : scene.horizon() - 400)));
        setAlpha(Math.max(0, seen));
        if (nobody() && words != (words = scene.names())) invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) { follow(); }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) invalidate(); // back from an app: they move again
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas c) {
        if (scene == null || seen <= .01f) return;
        c.scale(getWidth() / W, getHeight() / H);
        if (nobody()) {
            if (!offer.isEmpty()) sign(c);
            return;
        }
        long now = SystemClock.uptimeMillis();
        WeatherData.City here = scene.places.home;
        double[] sun = here == null ? new double[] {30, 180} : scene.sun(here);
        light(scene.mode == HomeScene.LIGHT ? Daylight.smooth(-8, 5, (float) sun[0]) : 1);
        if (chosen > .01f) spot(c);
        if (scene.mode == HomeScene.LIGHT && sun[0] > 0) for (One o : standing) shadow(c, o, sun, 1 - .7f * scene.cloud(here));
        for (int i = 0; i < standing.size(); i++) stand(c, standing.get(i), i, now);
        float away = 1 - Math.min(1, scene.raised("note")); // the note grows where they fly
        if (away > .02f) {
            for (int i = 0; i < flying.size(); i++) fly(c, flying.get(i), now + i * 3300L, 88 + 108 * i, 1 + .31f * i, away);
        }
        if (chosen > .01f) label(c);
        removeCallbacks(next);
        postDelayed(next, now < cheering ? 16 : FRAME);
    }

    /** The cream of every chosen thing, here on the ground under their feet. */
    private void spot(Canvas c) {
        float on = Math.min(1, chosen);
        ground.setColor(0xFFFFE9C4);
        c.drawOval(192 - 188 * on, FLOOR + 6 - 26 * on, 192 + 188 * on, FLOOR + 6 + 26 * on, ground);
        ground.setColor(0x4A0A211B);
    }

    /** Written like the far city beside it. */
    private void sign(Canvas c) {
        float on = Math.min(1, chosen), x = 20;
        String line = look.cut(on > .5f ? sign[2] : sign[1], 30, 330);
        float wide = Math.max(look.titleWidth(sign[0], 48), look.sayWidth(line, 30) * on);
        if (on > .01f) look.rect(c, x - 14, 280 + 112 * (1 - on), wide + 28, 112 * on, 0xFFFFE9C4);
        int ink = Look.alpha(scene.light().inkFar || on > .5f ? 0xFF0A211B : 0xFFFFE9C4, words);
        look.title(c, sign[0], x, 330, 48, ink, Paint.Align.LEFT);
        look.say(c, line, x, 382, 30, ink, Paint.Align.LEFT);
    }

    private void label(Canvas c) {
        float on = Math.min(1, chosen), w = look.sayWidth(offer, 30) + 32, x = Math.max(2, Math.min(W - w - 2, 192 - w / 2));
        look.rect(c, x, 234 + 50 * (1 - on), w, 50 * on, 0xFFFFE9C4);
        if (on > .6f) look.say(c, offer, x + 16, 269, 30, 0xFF0A211B, Paint.Align.LEFT);
    }

    /** By night they are only lit by the clock. */
    private void light(float day) {
        int step = Math.round(day * 32);
        if (step == light) return;
        light = step;
        float d = step / 32f;
        int r = Math.round(255 * (.56f + .44f * d)), g = Math.round(255 * (.6f + .4f * d)), b = Math.round(255 * (.7f + .3f * d));
        paint.setColorFilter(step == 32 ? null : new LightingColorFilter(r << 16 | g << 8 | b, 0));
    }

    private void stand(Canvas c, One o, int i, long now) {
        float size = o.who.size, floor = FLOOR + o.y, wide = size * (o.who.kind == FamilyMembers.PERSON ? .2f : .34f);
        Bitmap b = o.art[0];
        c.drawOval(o.x - wide, floor - size * .045f, o.x + wide * 1.15f, floor + size * .05f, ground);
        float breath = 1 + .009f * (float) Math.sin(now / 900.0 + i * 1.7), lean = .9f * (float) Math.sin(now / 1700.0 + i * 2.3);
        c.save();
        c.translate(o.x, floor - (now < cheering ? joy(o.who, cheering - now, i) : hop(o.who, now + i * 4111L)));
        c.rotate(o.who.kind == FamilyMembers.PERSON ? lean : 0);
        c.scale(size / b.getWidth(), size / b.getHeight() * breath);
        c.drawBitmap(b, -b.getWidth() / 2f, -b.getHeight() * .975f, paint);
        c.restore();
    }

    private static float joy(FamilyMembers.Member m, long left, int i) {
        float t = (2600 - left - i * 90) / 430f;
        return t < 0 || t > 5 ? 0 : m.size * .2f * (1 - t / 6) * (float) Math.abs(Math.sin(Math.PI * t));
    }

    /** From time to time somebody jumps for joy, the dog more often than the others. */
    private static float hop(FamilyMembers.Member m, long now) {
        if (m.every == 0) return 0;
        float t = now % m.every / 380f;
        return t >= m.hops ? 0 : m.size * .13f * (float) Math.sin(Math.PI * (t % 1));
    }

    /** Lying on the ground, away from the real sun, as the figures of the clock. */
    private void shadow(Canvas c, One o, double[] sun, float strength) {
        double length = Math.min(1.1, 1 / Math.tan(Math.toRadians(Math.max(sun[0], 2)))), a = Math.toRadians(sun[1] - 180);
        Bitmap b = o.art[0];
        float k = (float) o.who.size / b.getWidth(), across = (float) (-Math.sin(a) * length * .75), down = (float) (Math.cos(a) * length * .3);
        matrix.setValues(new float[] {k, -across * k, o.x - b.getWidth() / 2f * k + across * k * b.getHeight() * .975f,
                0, -down * k, FLOOR + o.y + down * k * b.getHeight() * .975f, 0, 0, 1});
        shade.setAlpha(Math.round(95 * strength * Daylight.smooth(0, 4, (float) sun[0])));
        c.drawBitmap(b, matrix, shade);
    }

    /** A slow figure of eight; the wings beat quicker on the way up. */
    private void fly(Canvas c, One o, long now, float y, float pace, float opacity) {
        double t = now / 5200.0 * pace;
        float px = 262 + 40 * (float) Math.sin(t), py = y + 26 * (float) Math.sin(2 * t), lean = 7 * (float) Math.cos(t);
        double beat = now / 150.0 + 1.6 * Math.sin(2 * t);
        Bitmap b = o.art[(int) (beat % FLAPS)];
        float size = o.who.size;
        c.save();
        c.translate(px, py - 5 * (float) Math.cos(beat / FLAPS * 2 * Math.PI));
        c.rotate(lean);
        c.scale(size / b.getWidth(), size / b.getHeight());
        paint.setAlpha(Math.round(255 * opacity));
        c.drawBitmap(b, -b.getWidth() / 2f, -b.getHeight() / 2f, paint);
        paint.setAlpha(255);
        c.restore();
    }
}
