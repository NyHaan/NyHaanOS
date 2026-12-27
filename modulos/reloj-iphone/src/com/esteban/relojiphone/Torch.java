package com.esteban.relojiphone;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.widget.ImageView;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Linterna en el boton de abajo a la izquierda del bloqueo. secure reloj_iphone_linterna = 0 lo devuelve al de MIUI. */
final class Torch {
    private static Object control;
    private static ImageView button;
    private static boolean hold, done;
    private static float x0, y0;
    private static int bad;

    static void hook(ClassLoader cl) {
        try {
            Class<?> c = cl.loadClass("com.android.systemui.controlcenter.policy.MiuiFlashlightControllerImpl");
            XposedBridge.hookAllConstructors(c, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) { control = p.thisObject; }
            });
            XposedHelpers.findAndHookMethod(c, "dispatchModeChanged", boolean.class, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    final ImageView b = button;
                    if (b != null) b.post(new Runnable() { @Override public void run() { paint(b); } });
                }
            });
            XposedHelpers.findAndHookMethod("com.android.keyguard.injector.KeyguardBottomAreaInjector", cl, "updateLeftIcon", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (bad > 5) return;
                    try {
                        ImageView b = (ImageView) XposedHelpers.getObjectField(p.thisObject, "mLeftButton");
                        if (b != null) { button = b; paint(b); }
                    } catch (Throwable t) { fail(t); }
                }
            });
        } catch (Throwable t) { bad = 99; XposedBridge.log("RelojIphone: linterna no disponible"); XposedBridge.log(t); }
    }

    /** Quita la pagina de atajos que sale al deslizar a la derecha en el bloqueo. secure reloj_iphone_atajos = 1 la devuelve. */
    static void hideShortcuts(ClassLoader cl) {
        try {
            Class<?> m = cl.loadClass("com.android.keyguard.KeyguardMoveHelper");
            boolean[] ok = new boolean[2];
            for (final java.lang.reflect.Method k : m.getDeclaredMethods()) {
                final boolean move = k.getName().equals("setTranslation"), end = k.getName().equals("endMotion");
                if (!move && !end) continue;
                ok[move ? 0 : 1] = true;
                XposedBridge.hookMethod(k, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        if (bad > 5) return;
                        try {
                            // solo desde el centro: al volver de la camara no se toca nada
                            if ((Integer) XposedHelpers.getObjectField(p.thisObject, "mCurrentScreen") != 1 || shortcuts(p.thisObject)) return;
                            if (move) { if ((Float) p.args[0] > 0f) p.args[0] = 0f; }
                            else if ((Float) XposedHelpers.getObjectField(p.thisObject, "mTranslation") >= 0f) p.args[1] = true;
                        } catch (Throwable t) { fail(t); }
                    }
                });
            }
            if (!ok[0] || !ok[1]) XposedBridge.log("RelojIphone: pagina de atajos no encontrada");
        } catch (Throwable t) { XposedBridge.log("RelojIphone: pagina de atajos no disponible"); XposedBridge.log(t); }
    }

    private static boolean shortcuts(Object helper) {
        android.content.Context x = (android.content.Context) XposedHelpers.getObjectField(helper, "mContext");
        return Settings.Secure.getInt(x.getContentResolver(), "reloj_iphone_atajos", 0) == 1;
    }

    private static void fail(Throwable t) {
        if (bad++ < 6) { XposedBridge.log("RelojIphone: error en la linterna"); XposedBridge.log(t); }
    }

    private static boolean on(View v) {
        return bad <= 5 && control != null && Settings.Secure.getInt(v.getContext().getContentResolver(), "reloj_iphone_linterna", 1) == 1;
    }

    private static boolean lit() {
        try { return (Boolean) XposedHelpers.callMethod(control, "isEnabled"); } catch (Throwable t) { fail(t); return false; }
    }

    /** Circulo de fondo de los accesos de abajo. */
    static void circle(View b, int color) {
        if (b == null || b.getWidth() == 0) return;
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        int i = (b.getWidth() - 150) / 2, j = (b.getHeight() - 150) / 2;
        b.setBackground(new InsetDrawable(d, i, j, i, j));
    }

    /** Vista del boton izquierdo: la llama tambien el reloj al prepararse. */
    static void paint(View v) {
        if (v == null) return;
        try {
            if (!(v instanceof ImageView) || !on(v)) { circle(v, 0x38FFFFFF); return; }
            ImageView b = button = (ImageView) v;
            boolean lit = lit();
            Icon i = b.getDrawable() instanceof Icon ? (Icon) b.getDrawable() : null;
            if (i == null) {
                Drawable o = b.getDrawable();
                i = new Icon(o == null || o.getIntrinsicWidth() <= 0 ? 75 : o.getIntrinsicWidth(), o == null || o.getIntrinsicHeight() <= 0 ? 75 : o.getIntrinsicHeight());
                i.lit = lit;
                b.setImageDrawable(i);
            }
            i.lit = lit;
            i.invalidateSelf();
            b.invalidate();
            b.setContentDescription(lit ? "Apagar linterna" : "Encender linterna");
            circle(b, lit ? 0xF2FFFFFF : 0x38FFFFFF);
        } catch (Throwable t) { fail(t); }
    }

    private static final Runnable HELD = new Runnable() { @Override public void run() { if (hold && !done) toggle(true); } };

    /** Pulsar o mantener sobre el boton. Devuelve true si el gesto es de la linterna. */
    static boolean touch(MotionEvent e) {
        try {
            int a = e.getActionMasked();
            ImageView b = button;
            if (a == MotionEvent.ACTION_DOWN) {
                hold = false;
                if (b == null || !b.isShown() || !on(b)) return false;
                float alpha = 1f;
                for (View v = b; v != null; ) {
                    alpha *= v.getAlpha();
                    ViewParent p = v.getParent();
                    v = p instanceof View ? (View) p : null;
                }
                if (alpha < 0.6f) return false;
                int[] l = new int[2];
                b.getLocationInWindow(l);
                float cx = l[0] + b.getWidth() / 2f, cy = l[1] + b.getHeight() / 2f;
                if (Math.abs(e.getX() - cx) > 95 || Math.abs(e.getY() - cy) > 95) return false;
                hold = true; done = false;
                x0 = e.getX(); y0 = e.getY();
                b.animate().scaleX(1.12f).scaleY(1.12f).setDuration(160).start();
                b.postDelayed(HELD, 280);
                return true;
            }
            if (!hold) return false;
            if (a == MotionEvent.ACTION_MOVE) {
                if (!done && (Math.abs(e.getX() - x0) > 60 || Math.abs(e.getY() - y0) > 60)) { done = true; rest(b); }
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                if (a == MotionEvent.ACTION_UP && !done) toggle(false);
                rest(b);
                hold = false;
            }
            return true;
        } catch (Throwable t) { hold = false; fail(t); return false; }
    }

    private static void rest(View b) {
        b.removeCallbacks(HELD);
        b.animate().scaleX(1f).scaleY(1f).setDuration(200).start();
    }

    private static void toggle(boolean held) {
        done = true;
        final boolean want = !lit();
        button.performHapticFeedback(held ? HapticFeedbackConstants.LONG_PRESS : HapticFeedbackConstants.VIRTUAL_KEY);
        new Thread(new Runnable() {
            @Override public void run() {
                try { XposedHelpers.callMethod(control, "setFlashlight", want); } catch (Throwable t) { fail(t); }
            }
        }).start();
    }

    /** Dibujo de la linterna, en una caja de 24x24. */
    static final class Icon extends Drawable {
        final int w, h;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path s = new Path();
        boolean lit;

        Icon(int w, int h) {
            this.w = w; this.h = h;
            s.setFillType(Path.FillType.EVEN_ODD);
            s.addRoundRect(6.6f, 1.2f, 17.4f, 4.3f, 1.1f, 1.1f, Path.Direction.CW);
            s.moveTo(6.6f, 5.6f); s.lineTo(17.4f, 5.6f);
            s.cubicTo(17.4f, 8.6f, 15.2f, 9.2f, 15.2f, 11.6f);
            s.lineTo(15.2f, 21.2f);
            s.cubicTo(15.2f, 22.2f, 14.6f, 22.8f, 13.6f, 22.8f);
            s.lineTo(10.4f, 22.8f);
            s.cubicTo(9.4f, 22.8f, 8.8f, 22.2f, 8.8f, 21.2f);
            s.lineTo(8.8f, 11.6f);
            s.cubicTo(8.8f, 9.2f, 6.6f, 8.6f, 6.6f, 5.6f);
            s.close();
            s.addRoundRect(11f, 11.6f, 13f, 15.4f, 1f, 1f, Path.Direction.CW);
        }
        @Override public int getIntrinsicWidth() { return w; }
        @Override public int getIntrinsicHeight() { return h; }
        @Override public void draw(Canvas c) {
            float k = 64f / 24f; // el mismo tamano que se ve la camara
            c.save();
            c.translate(getBounds().exactCenterX() - 12 * k, getBounds().exactCenterY() - 12 * k);
            c.scale(k, k);
            p.setColor(lit ? 0xFF111111 : 0xFFFFFFFF);
            c.drawPath(s, p);
            c.restore();
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
