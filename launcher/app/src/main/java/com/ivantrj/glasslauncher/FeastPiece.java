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
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.io.IOException;
import java.io.InputStream;

/** What a feast puts between the two clocks, on the same ground and under the same sun: the Christmas tree, the pumpkins, the birthday cake. */
final class FeastPiece {

    private static final float X = 656, DISTANCE = 2.36f, SIZE = 292, FOOT = .93f; // SIZE: side of the picture seen from home

    private final Bitmap tree, lamps;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), glow = new Paint(), shade = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();
    private final Matrix matrix = new Matrix();

    /** {@code lamps}: only what shines, for the night. */
    FeastPiece(Context context, String name, String lamps) {
        tree = open(context, name);
        this.lamps = open(context, lamps);
        glow.setShader(new RadialGradient(0, 0, 1, new int[] {0x66FFA94A, 0x22FF9A3A, 0}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
        shade.setColorFilter(new PorterDuffColorFilter(0xFF14523A, PorterDuff.Mode.SRC_IN));
    }

    private static Bitmap open(Context context, String name) {
        try (InputStream in = context.getAssets().open("family/" + name + ".webp")) {
            Bitmap b = BitmapFactory.decodeStream(in);
            b.setHasMipMap(true); // drawn at half its size
            return b;
        } catch (IOException e) {
            throw new IllegalStateException(e); // shipped with the app
        }
    }

    void draw(Canvas c, HomeScene scene) {
        boolean photo = scene.mode == HomeScene.PHOTO;
        float show = photo ? 1 - scene.view[HomeScene.REST].v : 1; // at rest the photo is alone with the hour
        if (show < .02f) return;
        float k = 1 / (DISTANCE - scene.step()), s = DISTANCE * k, size = SIZE * s;
        float x = GiantClock.VANISH_X + (X - GiantClock.VANISH_X + scene.farX()) * s, y = scene.horizon() + GiantClock.GROUND * k;
        double[] sun = scene.places.home == null ? new double[] {30, 180} : scene.sun(scene.places.home);
        float day = scene.mode == HomeScene.LIGHT ? Daylight.smooth(-8, 5, (float) sun[0]) : photo ? .75f : 0;
        if (scene.mode == HomeScene.LIGHT && sun[0] > 0) shadow(c, x, y, size, sun, 1 - .7f * scene.cloud(scene.places.home));
        if (day < .9f) {
            c.save();
            c.translate(x, y - size * .4f);
            c.scale(size * .8f, size * .8f);
            glow.setAlpha(Math.round(255 * show * (1 - day)));
            c.drawRect(-1, -1, 1, 1, glow);
            c.restore();
        }
        box.set(x - size / 2, y - size * FOOT, x + size / 2, y + size * (1 - FOOT));
        int r = Math.round(255 * (.6f + .4f * day)), g = Math.round(255 * (.64f + .36f * day)), b = Math.round(255 * (.72f + .28f * day));
        paint.setColorFilter(new LightingColorFilter(r << 16 | g << 8 | b, 0));
        paint.setAlpha(Math.round(255 * show));
        c.drawBitmap(tree, null, box, paint);
        paint.setColorFilter(null);
        paint.setAlpha(Math.round(255 * show * (1 - .7f * day)));
        c.drawBitmap(lamps, null, box, paint);
    }

    /** Lying on the ground, away from the real sun, as the figures of the clock. */
    private void shadow(Canvas c, float x, float y, float size, double[] sun, float strength) {
        double length = Math.min(1.6, 1 / Math.tan(Math.toRadians(Math.max(sun[0], 2)))), a = Math.toRadians(sun[1] - 180);
        float k = size / tree.getWidth(), across = (float) (-Math.sin(a) * length * .75), down = (float) (Math.cos(a) * length * .22), foot = tree.getHeight() * FOOT;
        matrix.setValues(new float[] {k, -across * k, x - size / 2 + across * k * foot, 0, -down * k, y + down * k * foot, 0, 0, 1});
        shade.setAlpha(Math.round(95 * strength * Daylight.smooth(0, 4, (float) sun[0])));
        c.drawBitmap(tree, matrix, shade);
    }
}
