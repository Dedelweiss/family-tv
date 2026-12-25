package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/** What stands in front of the stage: words and blocks, and the slow ray that crosses the room at rest. */
public final class FrontView extends View {

    private static final long CROSSING = 60_000, FRAME = 50; // slow enough for 20 pictures a second

    private HomeScene scene;
    private FrontWords words;
    private FrontBlocks blocks;
    private final Paint ray = new Paint(Paint.DITHER_FLAG);
    private long restingSince;
    private final Runnable next = this::invalidate;

    public FrontView(Context context, AttributeSet attrs) {
        super(context, attrs);
        ray.setShader(new LinearGradient(0, 0, 700, 0, new int[] {0x00FFE2AA, 0x1FFFE2AA, 0x1FFFE2AA, 0x00FFE2AA},
                new float[] {.08f, .38f, .62f, .92f}, Shader.TileMode.CLAMP));
    }

    void attach(HomeScene s, FrontWords w, FrontBlocks b) {
        scene = s;
        words = w;
        blocks = b;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (scene == null) return;
        c.scale(getWidth() / 1920f, getHeight() / 1080f);
        words.draw(c);
        blocks.draw(c);
        if (scene.mode != HomeScene.PHOTO && scene.shown == HomeScene.REST) ray(c); else restingSince = 0;
    }

    private void ray(Canvas c) {
        long now = SystemClock.uptimeMillis();
        if (restingSince == 0) restingSince = now;
        float at = ((now - restingSince) % CROSSING) / (float) CROSSING;
        c.save();
        c.translate(-1000 + at * 3400, 0);
        c.skew(-.25f, 0);
        ray.setAlpha(Math.round(255 * scene.view[HomeScene.REST].v));
        c.drawRect(0, 0, 700, 1080, ray);
        c.restore();
        removeCallbacks(next); // only one picture ahead, however many were drawn on the way here
        postDelayed(next, FRAME);
    }
}
