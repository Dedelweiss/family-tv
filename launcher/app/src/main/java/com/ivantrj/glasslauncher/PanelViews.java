package com.ivantrj.glasslauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.Collections;

/** The building blocks shared by the panels: a centred column, a line of text, a QR code. */
final class PanelViews {

    static final int WORDS = 0xFFFFE9C4, QUIET = 0xFFA9C0B0;

    private PanelViews() {}

    static LinearLayout column(Context context) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        return box;
    }

    static TextView text(Context context, String s, int sp, int color) {
        TextView t = new TextView(context);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(Fonts.text(context));
        t.setGravity(Gravity.CENTER);
        // Wrap, not the default match_parent: the box would shrink to the QR code's width
        t.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        t.setPadding(0, Math.round(6 * context.getResources().getDisplayMetrics().density), 0, 0);
        return t;
    }

    static ImageView qr(Context context, String url) {
        int size = Math.round(200 * context.getResources().getDisplayMetrics().density);
        ImageView v = new ImageView(context);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.setMargins(0, size / 10, 0, size / 10);
        v.setLayoutParams(lp);
        setQr(v, url);
        return v;
    }

    static void setQr(ImageView v, String url) {
        Bitmap bmp = qrBitmap(url, v.getLayoutParams().width);
        v.setImageBitmap(bmp);
        v.setVisibility(bmp == null ? View.GONE : View.VISIBLE);
    }

    static Bitmap qrBitmap(String url, int size) {
        try {
            BitMatrix m = new QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, size, size,
                    Collections.singletonMap(EncodeHintType.MARGIN, 2));
            int[] pixels = new int[size * size];
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) pixels[y * size + x] = m.get(x, y) ? Color.BLACK : Color.WHITE;
            return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.RGB_565);
        } catch (Exception e) {
            return null;
        }
    }
}
