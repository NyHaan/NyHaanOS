package com.esteban.nyhaanos;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.BatteryManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Al conectar el cargador en el bloqueo. secure nyhaan_carga: 1 = corazon roto que se llena y se cose (la elegida), 2 = rosa que florece, 0 = la de Xiaomi. */
final class Charge {
    private static final String C = "com.miui.charge.container.MiuiChargeAnimationView";

    static void hook(ClassLoader cl) {
        try {
            Class<?> c = cl.loadClass(C);
            XposedBridge.hookAllConstructors(c, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    try { put(p.thisObject); } catch (Throwable t) { Hook.log(t); }
                }
            });
            XposedHelpers.findAndHookMethod(c, "setProgress", int.class, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    Heart h = (Heart) XposedHelpers.getAdditionalInstanceField(p.thisObject, "nyhaan");
                    if (h != null) h.level((Integer) p.args[0]);
                }
            });
            // MIUI solo la activa tras encender el telefono; si SystemUI se reinicia a solas, se activa aqui
            XposedBridge.hookAllConstructors(cl.loadClass("com.miui.charge.MiuiChargeController"), new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    final Object o = p.thisObject;
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                        @Override public void run() { try { XposedHelpers.setBooleanField(o, "mStateInitialized", true); } catch (Throwable t) { Hook.log(t); } }
                    }, 15000);
                }
            });
        } catch (Throwable t) { XposedBridge.log("NyHaanOS: carga no disponible"); Hook.log(t); }
    }

    private static void put(Object v) {
        if (XposedHelpers.getAdditionalInstanceField(v, "nyhaan") != null) return;
        Context x = ((View) v).getContext();
        if (Settings.Secure.getInt(x.getContentResolver(), "nyhaan_carga", 1) <= 0 || Art.get("izq") == null) return;
        ViewGroup root = (ViewGroup) XposedHelpers.getObjectField(v, "mParentContainer");
        if (root == null) return;
        Heart h = new Rose(x); // MIUI guarda la vista: cual de las dos se pinta se decide cada vez que aparece
        root.addView(h, new ViewGroup.LayoutParams(-1, -1));
        ((View) XposedHelpers.getObjectField(v, "mChargeContainerView")).setVisibility(View.GONE);
        ((View) XposedHelpers.getObjectField(v, "itemContainer")).setVisibility(View.GONE);
        XposedHelpers.setAdditionalInstanceField(v, "nyhaan", h);
    }

    static class Heart extends View {
        private static final float K = 4.4f, TX = K, TY = 56 * K; // punta del corazon, donde giran las mitades
        private final Paint pink = Art.tint(Art.PINK), smoke = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Matrix m = new Matrix();
        private final Path wave = new Path();
        private BitmapShader shader;
        private long start;
        private int level = -1;
        float shown;
        private boolean broken;

        Heart(Context x) { super(x); smoke.setColorFilter(new android.graphics.PorterDuffColorFilter(0xFF6E4A66, android.graphics.PorterDuff.Mode.SRC_IN)); }

        void level(int l) { level = Math.max(0, Math.min(100, l)); invalidate(); }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            start = SystemClock.uptimeMillis();
            shown = 0f;
            Intent i = getContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (i != null) level(i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)));
        }

        void bmp(Canvas c, String n, float x, float y, float scale, float alpha) {
            Bitmap b = Art.get(n);
            if (b == null || alpha <= 0f) return;
            pink.setAlpha(Math.round(255 * Art.clamp(alpha)));
            m.setScale(scale, scale);
            m.postTranslate(x, y);
            c.drawBitmap(b, m, pink);
        }

        private void half(Canvas c, String n, int sg, float gap, float beat, float t, float in) {
            int s = c.save();
            c.translate(sg * gap, 0);
            c.rotate(sg * gap * 0.42f, TX, TY);
            bmp(c, n + "_g", -380, -350, 4f, in * (0.62f + 0.38f * beat));
            bmp(c, n + "_f", -380, -350, 1f, in * 0.13f);
            int s2 = c.save();
            float top = TY - 119 * K * shown;
            wave.rewind();
            wave.moveTo(-380, 400);
            for (int x = -380; x <= 380; x += 20)
                wave.lineTo(x, top + (shown >= 1f ? -40 : (float) (9 * Math.sin(x / 62f + t * 2.6f) + 5 * Math.sin(x / 31f - t * 3.7f))));
            wave.lineTo(380, 400);
            wave.close();
            c.clipPath(wave);
            bmp(c, n + "_f", -380, -350, 1f, in * (0.60f + 0.18f * beat));
            c.restoreToCount(s2);
            bmp(c, n, -380, -350, 1f, in);
            c.restoreToCount(s);
        }

        @Override protected void onDraw(Canvas c) {
            if (broken) return;
            try { paint(c); } catch (Throwable t) { broken = true; Hook.log(t); return; }
            if (isAttachedToWindow() && isShown()) postInvalidateOnAnimation();
        }

        private void paint(Canvas c) { paint(c, (SystemClock.uptimeMillis() - start) / 1000f, getWidth(), getHeight()); }

        void digits(Canvas c, float y, float in) {
            String num = String.valueOf(Math.round(shown * 100f));
            float step = 112f, all = num.length() * step + 138f, x = -all / 2f;
            for (int i = 0; i < num.length(); i++, x += step) bmp(c, "n" + num.charAt(i), x, y, 1f, in);
            bmp(c, "np", x + 14, y + 48, 0.78f, in * 0.9f);
        }

        /** Fondo negro con humo y avance suave del porcentaje. */
        float back(Canvas c, float t, float w, float h) {
            c.drawColor(0xFF000000);
            float in = Art.ease(t / 0.45f), target = Math.max(0, level) / 100f;
            shown = t < 1.9f ? target * Art.ease((t - 0.25f) / 1.5f) : Math.abs(target - shown) < .002f ? target : shown + (target - shown) * .07f;
            if (shader == null) {
                shader = new BitmapShader(Art.get("humo"), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                smoke.setShader(shader);
            }
            float k = h / 256f;
            m.setScale(k * 0.8f, k);
            m.postTranslate((float) Math.sin(t * 0.35f) * 60, -t * 70 % (256 * k));
            shader.setLocalMatrix(m);
            smoke.setAlpha(Math.round(150 * in));
            c.drawRect(0, 0, w, h, smoke);
            return in;
        }

        void paint(Canvas c, float t, float w, float h) {
            float in = back(c, t, w, h), z = Math.min(w, h) / 1080f;
            float u = (t % 1.33f) / 1.33f, beat = t < 1f ? 0f : (float) (Math.exp(-Math.pow((u - .08f) / .05f, 2)) + .7f * Math.exp(-Math.pow((u - .27f) / .06f, 2)));
            float gap = shown >= 1f ? 0f : 4f + 15f * (1f - shown) + 3f * beat;
            c.save();
            c.translate(w / 2f, h * 0.41f);
            c.scale(z, z);
            c.save();
            float s = (0.90f + 0.10f * in) * (1f + 0.022f * beat);
            c.scale(s, s, TX, TY);
            half(c, "izq", -1, gap, beat, t, in);
            half(c, "der", 1, gap, beat, t, in);
            for (int i = 0; i < 4; i++) bmp(c, "punto" + i, -380, -350, 1f, Art.ease((shown * 100f - 25f * (i + 1) + 1.5f) / 1.5f)); // una puntada cada 25 %
            c.restore();

            digits(c, 350, in);
            bmp(c, "rayo", -30, 610, 0.62f, in * (0.55f + 0.45f * (float) Math.sin(t * 3.2f)));
            c.restore();
            bmp(c, "firma", w / 2f - 450 * 0.46f * z, h - 330 * z, 0.46f * z, in * 0.9f);
        }
    }

    /** Rosa negra: el tallo sale primero y las capas de petalos se abren con la bateria. Medidas en 360 x 800. */
    static final class Rose extends Heart {
        private static final float[] PETAL = {-.42f, .1f, -.62f, -.5f, -.3f, -1f, .05f, -.9f, .36f, -1.03f, .62f, -.45f, .4f, .1f},
                STEM = {184, 612, 176, 540, 187, 470, 180, 390, 180, 320}, LEAF = {0, 0, 18, -22, 44, -30, 66, -20, 46, -4, 20, 2, 0, 0}, VEIN = {6, -3, 30, -16, 54, -19},
                HEART = {4, 2, -6, -4, 0, -13, 11, -7, 9, 8, -7, 12, -16, 0, -9, -16};
        private static final int[] FILL = {0xFF4A1D40, 0xFF3A1633, 0xFF2B1027, 0xFF1F0B1C, 0xFF150713};
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        private boolean rose;
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); pick(); }
        @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); if (v == VISIBLE) pick(); }
        private void pick() { rose = Settings.Secure.getInt(getContext().getContentResolver(), "nyhaan_carga", 1) == 2; }

        Rose(Context x) { super(x); pen.setStyle(Paint.Style.STROKE); pen.setStrokeCap(Paint.Cap.ROUND); pen.setStrokeJoin(Paint.Join.ROUND); }

        private void line(Canvas c, float[] p, float sx, float sy, float lw, float upto, float a, boolean glow) {
            float all = 0;
            for (int i = 2; i < p.length; i += 2) all += Math.hypot((p[i] - p[i - 2]) * sx, (p[i + 1] - p[i - 1]) * sy);
            float left = all * Art.clamp(upto);
            if (left <= 0 || a <= 0) return;
            ink.setColor(Art.PINK); ink.setAlpha(Math.round(255 * Art.clamp(a)));
            path.rewind(); path.moveTo(p[0] * sx, p[1] * sy); c.drawCircle(p[0] * sx, p[1] * sy, lw * .68f, ink);
            for (int i = 2; i < p.length && left > 0; i += 2) {
                float x0 = p[i - 2] * sx, y0 = p[i - 1] * sy, dx = p[i] * sx - x0, dy = p[i + 1] * sy - y0, d = (float) Math.hypot(dx, dy), q = d == 0 ? 1 : Math.min(1, left / d);
                path.lineTo(x0 + dx * q, y0 + dy * q); c.drawCircle(x0 + dx * q, y0 + dy * q, lw * .68f, ink); left -= d;
            }
            pen.setColor(Art.PINK);
            if (glow) for (float g = 6; g > 1.5f; g -= 1.1f) { pen.setStrokeWidth(lw * g); pen.setAlpha(Math.round(13 * Art.clamp(a))); c.drawPath(path, pen); }
            pen.setStrokeWidth(lw); pen.setAlpha(Math.round(255 * Art.clamp(a))); c.drawPath(path, pen);
        }
        private void fill(Canvas c, float[] p, float sx, float sy, int color, float a) {
            path.rewind(); path.moveTo(p[0] * sx, p[1] * sy);
            for (int i = 2; i < p.length; i += 2) path.lineTo(p[i] * sx, p[i + 1] * sy);
            path.close(); ink.setColor(color); ink.setAlpha(Math.round(255 * Art.clamp(a))); c.drawPath(path, ink);
        }

        @Override void paint(Canvas c, float t, float w, float h) {
            if (!rose) { super.paint(c, t, w, h); return; }
            float in = back(c, t, w, h), z = Math.min(w / 360f, h / 800f), n = shown;
            c.save();
            c.translate(w / 2f, h / 2f); c.scale(z, z); c.translate(-180, -400);
            line(c, STEM, 1, 1, 4.5f, t / .9f, in, true);
            float[][] th = {{177, 548, -1, .05f}, {186, 474, 1, .14f}, {181, 420, -1, .22f}}, le = {{180, 520, 1, .1f}, {183, 450, -1, .26f}};
            for (float[] q : th) line(c, new float[]{q[0], q[1] + 8, q[0] + q[2] * 13, q[1] - 3, q[0], q[1] - 6}, 1, 1, 3, (n - q[3]) * 9, in, false);
            for (float[] q : le) {
                float u = Art.ease((n - q[3]) * 5);
                if (u < .02f) continue;
                c.save(); c.translate(q[0], q[1]);
                fill(c, LEAF, q[2] * u, u, 0xFF180A16, u); line(c, LEAF, q[2] * u, u, 3, 1, u, true); line(c, VEIN, q[2] * u, u, 1.8f, 1, u * .7f, false);
                c.restore();
            }
            float br = (1 + .012f * (float) Math.sin(t * 2.2f)) * Art.ease((t - .5f) / .7f);
            c.save(); c.translate(180, 290); c.scale(br, br);
            for (int k = 4; k >= 0; k--) {
                float u = k == 0 ? 1 : Art.ease((n - k * .17f) / .3f);
                if (u <= .01f) continue;
                int m = k == 0 ? 3 : k + 3;
                float r = k == 0 ? 24 * (.75f + .25f * n) : (26 + k * 17) * u, sx = r * (k < 2 ? 1.15f : 1.02f);
                for (int i = 0; i < m; i++) {
                    c.save(); c.rotate((float) Math.toDegrees(i / (float) m * 2 * Math.PI + k * .71f + (1 - u) * .6f));
                    fill(c, PETAL, sx, r, FILL[k], u); line(c, PETAL, sx, r, 2.6f, 1, u, k > 2);
                    c.restore();
                }
            }
            line(c, HEART, 1, 1, 2.6f, 1, 1, false);
            c.restore();
            c.save(); c.translate(180, 640); c.scale(.29f, .29f); digits(c, 0, in); c.restore();
            c.restore();
            bmp(c, "firma", w / 2f - 450 * 0.31f * z / 3f, h - 200 * z / 3f, 0.31f * z / 3f, in * 0.9f);
        }
    }
}
