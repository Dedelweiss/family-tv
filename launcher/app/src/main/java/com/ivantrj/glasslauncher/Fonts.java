package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Typeface;

/** Instrument Sans (SIL OFL 1.1) for the few screens made of ordinary views. */
final class Fonts {
    private static Typeface text;

    static Typeface text(Context context) {
        if (text == null) {
            text = new Typeface.Builder(context.getAssets(), "fonts/InstrumentSans.ttf")
                    .setFontVariationSettings("'wght' 600, 'wdth' 92").build();
        }
        return text;
    }

    private Fonts() {}
}
