package com.esteban.nyhaanos;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;

import java.io.InputStream;
import java.util.HashMap;

/** Piezas dibujadas a mano (blanco + transparencia) y colores de NyHaanOS. */
final class Art {
    static final int PINK = 0xFFF4A6E0;
    private static final HashMap<String, Bitmap> CACHE = new HashMap<>();

    static synchronized Bitmap get(String name) {
        Bitmap b = CACHE.get(name);
        if (b == null) {
            try (InputStream in = Art.class.getClassLoader().getResourceAsStream("assets/" + name + ".png")) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inScaled = false;
                b = BitmapFactory.decodeStream(in, null, o);
            } catch (Throwable t) { Hook.log(t); }
            if (b != null) CACHE.put(name, b);
        }
        return b;
    }
    static synchronized void drop() { CACHE.clear(); }

    static Paint tint(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        return p;
    }
    static float clamp(float x) { return Math.max(0f, Math.min(1f, x)); }
    static float ease(float x) { x = clamp(x); return x * x * (3 - 2 * x); }
    static float lerp(float a, float b, float t) { return a + (b - a) * t; }
}
