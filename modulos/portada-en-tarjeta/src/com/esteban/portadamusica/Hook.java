package com.esteban.portadamusica;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.view.View;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * HyperOS 2 (OS2.0.8 global) media card: replace the two blurred colour circles
 * drawn by PlayerTwoCircleView with the song's cover art.
 * Every hook is wrapped so that any failure falls back to the stock drawing.
 */
public class Hook implements IXposedHookLoadPackage {
    private static final String TAG = "PortadaMusica: ";
    private static final String PANEL = "com.android.systemui.statusbar.notification.mediacontrol.MiuiMediaControlPanel";
    private static final String MEDIA_DATA = "com.android.systemui.media.controls.models.player.MediaData";
    private static final String BG_VIEW = "com.android.systemui.statusbar.notification.mediacontrol.PlayerTwoCircleView";

    private static final String K_SRC = "pm_src";       // Bitmap: original cover
    private static final String K_SCALED = "pm_scaled"; // Bitmap: cover cropped to view size
    private static final int MAX_SRC = 720;

    private static int failures = 0;
    private static boolean hooked = false;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (!"com.android.systemui".equals(lp.packageName) || hooked) return;
        try {
            lp.classLoader.loadClass(PANEL); // other class loaders (plugins) don't have it: ignore quietly
        } catch (Throwable notHere) {
            return;
        }
        hooked = true;
        try {
            XposedHelpers.findAndHookMethod(PANEL, lp.classLoader, "bindPlayer",
                    MEDIA_DATA, String.class, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            try {
                                onBind(p.thisObject, p.args[0]);
                            } catch (Throwable t) {
                                fail(t);
                            }
                        }
                    });
            XposedHelpers.findAndHookMethod(BG_VIEW, lp.classLoader, "onDraw",
                    Canvas.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            try {
                                if (draw((View) p.thisObject, (Canvas) p.args[0])) p.setResult(null);
                            } catch (Throwable t) {
                                fail(t);
                            }
                        }
                    });
            XposedBridge.log(TAG + "hooks ready");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "could not hook, staying stock");
            XposedBridge.log(t);
        }
    }

    private static void fail(Throwable t) {
        if (failures++ < 5) {
            XposedBridge.log(TAG + "error, falling back to stock drawing");
            XposedBridge.log(t);
        }
    }

    private static void onBind(Object panel, Object mediaData) {
        Object holder = XposedHelpers.getObjectField(panel, "mMediaViewHolder");
        if (holder == null) return;
        View bg = (View) XposedHelpers.getObjectField(holder, "mediaBg");
        if (bg == null) return;
        Icon icon = (Icon) XposedHelpers.getObjectField(mediaData, "artwork");
        Bitmap src = null;
        if (icon != null) {
            Context ctx = bg.getContext();
            Drawable d = icon.loadDrawable(ctx);
            src = toBitmap(d);
        }
        Bitmap old = (Bitmap) XposedHelpers.getAdditionalInstanceField(bg, K_SRC);
        if (src == null) {
            if (old != null) {
                XposedHelpers.removeAdditionalInstanceField(bg, K_SRC);
                XposedHelpers.removeAdditionalInstanceField(bg, K_SCALED);
                bg.invalidate();
            }
            return;
        }
        if (old != null && sameImage(old, src)) return;
        XposedHelpers.setAdditionalInstanceField(bg, K_SRC, src);
        XposedHelpers.removeAdditionalInstanceField(bg, K_SCALED);
        bg.invalidate();
    }

    private static boolean sameImage(Bitmap a, Bitmap b) {
        if (a == b) return true;
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        int w = a.getWidth(), h = a.getHeight();
        for (int i = 1; i <= 5; i++) {
            for (int j = 1; j <= 5; j++) {
                int x = w * i / 6, y = h * j / 6;
                if (a.getPixel(x, y) != b.getPixel(x, y)) return false;
            }
        }
        return true;
    }

    private static Bitmap toBitmap(Drawable d) {
        if (d == null) return null;
        Bitmap b;
        if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) {
            b = ((BitmapDrawable) d).getBitmap();
        } else {
            int w = d.getIntrinsicWidth(), h = d.getIntrinsicHeight();
            if (w <= 0 || h <= 0) return null;
            float s = Math.min(1f, (float) MAX_SRC / Math.max(w, h));
            w = Math.max(1, Math.round(w * s));
            h = Math.max(1, Math.round(h * s));
            b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            d.setBounds(0, 0, w, h);
            d.draw(c);
            return b;
        }
        if (b.getWidth() < 4 || b.getHeight() < 4) return null;
        if (b.getConfig() == Bitmap.Config.HARDWARE) b = b.copy(Bitmap.Config.ARGB_8888, false);
        if (Math.max(b.getWidth(), b.getHeight()) > MAX_SRC) {
            float s = (float) MAX_SRC / Math.max(b.getWidth(), b.getHeight());
            b = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * s)),
                    Math.max(1, Math.round(b.getHeight() * s)), true);
        }
        return b;
    }

    /** @return true if the cover was drawn (stock drawing must be skipped). */
    private static boolean draw(View v, Canvas canvas) {
        Bitmap src = (Bitmap) XposedHelpers.getAdditionalInstanceField(v, K_SRC);
        if (src == null || src.isRecycled()) return false;
        int w = v.getWidth(), h = v.getHeight();
        if (w <= 0 || h <= 0) return false;
        Bitmap scaled = (Bitmap) XposedHelpers.getAdditionalInstanceField(v, K_SCALED);
        if (scaled == null || scaled.getWidth() != w || scaled.getHeight() != h) {
            scaled = build(src, w, h);
            XposedHelpers.setAdditionalInstanceField(v, K_SCALED, scaled);
        }
        canvas.drawBitmap(scaled, 0, 0, null);
        return true;
    }

    /** Centre-crop the cover to the card and add a soft dark layer so white text stays readable. */
    private static Bitmap build(Bitmap src, int w, int h) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        int sw = src.getWidth(), sh = src.getHeight();
        float target = (float) w / h;
        int cw = sw, ch = sh;
        if ((float) sw / sh > target) cw = Math.max(1, Math.round(sh * target));
        else ch = Math.max(1, Math.round(sw / target));
        // Keep the upper-middle part of the cover (faces/titles usually live there).
        int top = Math.max(0, Math.min(sh - ch, Math.round((sh - ch) * 0.4f)));
        Rect from = new Rect((sw - cw) / 2, top, (sw - cw) / 2 + cw, top + ch);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        c.drawBitmap(src, from, new Rect(0, 0, w, h), p);
        c.drawColor(0x59000000);
        Paint shade = new Paint();
        shade.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x73000000, 0x26000000, 0x99000000}, new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, shade);
        // Slightly darker on the left, where the title and artist are.
        Paint side = new Paint();
        side.setShader(new LinearGradient(0, 0, w * 0.6f, 0,
                new int[]{0x4D000000, 0x00000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, side);
        return out;
    }
}
