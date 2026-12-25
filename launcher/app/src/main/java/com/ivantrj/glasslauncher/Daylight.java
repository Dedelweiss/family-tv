package com.ivantrj.glasslauncher;

/** The colours of the hour: what the sky and the ground look like for a height of the sun. Colours are {r, g, b}, 0 to 255. */
final class Daylight {

    static final int SKY = 0, HORIZON = 1, FAR = 2, NEAR = 3;
    static final float[] INK = {10, 33, 27}, CREAM = {255, 233, 196};
    /** Ink reads best above this luminance, cream below. */
    private static final float INK_FROM = .185f;
    private static final float CONTRAST = 5f;

    /** Sun altitude, then: top of the sky, sky at the horizon, far ground, near ground. */
    private static final int[][] LIGHT = {
            {-16, 0x061F24, 0x17504E, 0x123F3C, 0x071F20},
            {-8, 0x0D3A40, 0x7C5A48, 0x2B4B3F, 0x0D2C2B},
            {-4, 0x17594F, 0xE0743A, 0x6D6A3C, 0x214A3A},
            {0, 0x2A8479, 0xF79A48, 0xA99043, 0x3F7A4C},
            {5, 0x3A9F8C, 0xFFCB70, 0xC3B44E, 0x5F9A52},
            {16, 0x3AA893, 0xF3E3A0, 0xCDC866, 0x6FAE5E},
            {60, 0x2AA59C, 0xD8EFD2, 0xD6D377, 0x86BD68}};

    private Daylight() {}

    /** The four colours for a sun altitude, calmed by clouds (0 to 1). */
    static float[][] tone(double altitude, float cloud) {
        int i = 1;
        while (i < LIGHT.length - 1 && altitude > LIGHT[i][0]) i++;
        int[] a = LIGHT[i - 1], b = LIGHT[i];
        float t = clamp((float) (altitude - a[0]) / (b[0] - a[0]));
        float[][] out = new float[4][];
        for (int k = 0; k < 4; k++) {
            float[] c = mix(rgb(a[k + 1]), rgb(b[k + 1]), t);
            float y = .3f * c[0] + .59f * c[1] + .11f * c[2];
            out[k] = mix(c, new float[] {y * .84f, y * .96f, y * 1.06f}, cloud * .32f);
        }
        return out;
    }

    static float[] rgb(int c) { return new float[] {c >> 16 & 255, c >> 8 & 255, c & 255}; }

    static float[] mix(float[] a, float[] b, float t) {
        return new float[] {a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    static int argb(float[] c, float alpha) {
        return Math.round(255 * clamp(alpha)) << 24 | Math.round(c[0]) << 16 | Math.round(c[1]) << 8 | Math.round(c[2]);
    }

    static float luminance(float[] c) {
        double sum = 0;
        double[] weight = {.2126, .7152, .0722};
        for (int i = 0; i < 3; i++) {
            double v = c[i] / 255;
            sum += weight[i] * (v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4));
        }
        return (float) sum;
    }

    static float contrast(float[] a, float[] b) {
        float x = luminance(a) + .05f, y = luminance(b) + .05f;
        return x > y ? x / y : y / x;
    }

    static boolean inkOn(float[] c) { return luminance(c) > INK_FROM; }

    /** The same colour, moved just enough for ink (or cream) words to stand out: dusk sits between the two. */
    static float[] under(float[] c, boolean ink) {
        float[] words = ink ? INK : CREAM, away = ink ? CREAM : INK, out = c;
        for (float t = .08f; t < .9f && contrast(out, words) < CONTRAST; t += .08f) out = mix(c, away, t);
        return out;
    }

    static float clamp(float x) { return Math.max(0, Math.min(1, x)); }

    static float smooth(float a, float b, float x) {
        float t = clamp((x - a) / (b - a));
        return t * t * (3 - 2 * t);
    }
}
