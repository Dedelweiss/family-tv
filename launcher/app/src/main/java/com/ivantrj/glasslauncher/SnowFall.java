package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import java.util.Random;

/** A quiet shower in front of the stage, of snow or confetti, or what the feast sends (FeastSky). It passes, then nothing is drawn any more: the screen has to rest too. */
public final class SnowFall extends View {

    private static final long LASTS = 45_000, FADE = 4000, FRAME = 33;
    private static final int FLAKES = 70;

    private final float[][] flakes = new float[FLAKES][]; // x, y, size, speed, phase
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Runnable next = this::invalidate;
    private static final int[] PAPER = {0xFFEF4A26, 0xFFFFC765, 0xFF3AA893, 0xFF7A5FE0, 0xFF2E86D1, 0xFFFFF4E0};
    private long since = -LASTS;
    private final FeastSky sky = new FeastSky();
    private Feast feast;

    public SnowFall(Context context, AttributeSet attrs) {
        super(context, attrs);
        Random r = new Random(24);
        for (int i = 0; i < FLAKES; i++) {
            float near = r.nextFloat();
            flakes[i] = new float[] {r.nextFloat() * 2000 - 40, r.nextFloat() * 1120, 1.8f + near * near * 5, 38 + near * 62, r.nextFloat() * 6.28f};
        }
        setVisibility(GONE);
    }

    /** Null for the confetti of a birthday. */
    void shower(Feast feast) {
        this.feast = feast;
        long now = SystemClock.uptimeMillis();
        since = now - since < LASTS ? Math.max(since, now - FADE) : now; // one already falling goes on, without a new start
        setVisibility(VISIBLE);
        invalidate();
    }

    void stop() {
        since = SystemClock.uptimeMillis() - LASTS;
        setVisibility(GONE);
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis(), age = now - since;
        removeCallbacks(next);
        if (age >= LASTS) {
            post(() -> { if (SystemClock.uptimeMillis() - since >= LASTS) setVisibility(GONE); });
            return;
        }
        float show = Math.min(1, Math.min(age, LASTS - age) / (float) FADE), t = now % 10_000_000 / 1000f;
        c.scale(getWidth() / 1920f, getHeight() / 1080f);
        if (feast != null && feast != Feast.CHRISTMAS) sky.draw(c, feast, flakes, t, show);
        else for (float[] f : flakes) {
            float y = (f[1] + t * f[3]) % 1120 - 20, x = f[0] + 26 * (float) Math.sin(t * .5f + f[4]);
            if (feast == null) {
                paper(c, f, x, y, t, show);
                continue;
            }
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha(Math.round(show * (110 + 16 * f[2])));
            c.drawCircle(x, y, f[2], paint);
        }
        postDelayed(next, FRAME);
    }

    /** A strip of paper that turns over as it falls. */
    private void paper(Canvas c, float[] f, float x, float y, float t, float show) {
        paint.setColor(PAPER[(int) (f[4] * 10) % PAPER.length]);
        paint.setAlpha(Math.round(235 * show));
        c.save();
        c.translate(x, y);
        c.rotate((t * 60 + f[4] * 57) % 360);
        c.scale(1, (float) Math.cos(t * 2.4 + f[4] * 3));
        float w = 4 + f[2] * 1.3f;
        c.drawRect(-w, -w * .55f, w, w * .55f, paint);
        c.restore();
    }
}
