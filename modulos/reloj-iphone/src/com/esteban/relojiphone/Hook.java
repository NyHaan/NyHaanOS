package com.esteban.relojiphone;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.*;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.TextView;

import java.io.InputStream;
import java.util.Calendar;
import java.util.Locale;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Reloj de bloqueo estilo iPhone sobre el diseno "classic_plus" de HyperOS 2.
 * Solo cambia el dibujo: si algo falla se ve el reloj normal de MIUI.
 */
public class Hook implements IXposedHookLoadPackage {
    private static final String TAG = "RelojIphone: ";
    private static final String TIME = "com.miui.clock.MiuiTextGlassView";
    private static final String DATE = "com.miui.clock.classic.ClassicTextAreaView";
    private static final float BOTTOM = 1262f; // borde inferior de los numeros (pantalla de 1080x2400)
    private static final float MIN_H = 200f;

    private static boolean hooked;
    private static int failures;
    private static Bitmap mask;
    private static boolean maskTried;

    /** Estado de cada reloj en pantalla. */
    static final class St {
        float h = -1, target = -1;
        String key = "";
        Path path;
        boolean ready;
        int[] nsslLoc = new int[2];
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (!"com.android.systemui".equals(lp.packageName) || hooked) return;
        try { lp.classLoader.loadClass(TIME); } catch (Throwable no) { return; }
        hooked = true;
        try {
            XposedHelpers.findAndHookMethod(TIME, lp.classLoader, "onDraw", Canvas.class, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (failures > 5) return;
                    try { if (drawTime((TextView) p.thisObject, (Canvas) p.args[0])) p.setResult(null); }
                    catch (Throwable t) { fail(t); }
                }
            });
            XposedHelpers.findAndHookMethod(DATE, lp.classLoader, "onDraw", Canvas.class, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (failures > 5) return;
                    try { if (drawDate((TextView) p.thisObject, (Canvas) p.args[0])) p.setResult(null); }
                    catch (Throwable t) { fail(t); }
                }
            });
            // MIUI tine los textos del reloj con su mezcla de colores: en estos dos no
            Class<?> blur = lp.classLoader.loadClass("com.miui.clock.utils.MiuiBlurUtils");
            XC_MethodHook skip = new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (failures > 5) return;
                    try {
                        for (Object a : p.args) if (a instanceof View && mine((View) a)) {
                            p.setResult(((java.lang.reflect.Method) p.method).getReturnType() == boolean.class ? (Object) false : null);
                            return;
                        }
                    } catch (Throwable t) { fail(t); }
                }
            };
            for (java.lang.reflect.Method m : blur.getDeclaredMethods()) {
                String n = m.getName();
                if (n.startsWith("set") || n.startsWith("add")) XposedBridge.hookMethod(m, skip);
            }
            Cascade.hook(lp.classLoader);
            Torch.hook(lp.classLoader);
            Torch.hideShortcuts(lp.classLoader);
            XposedBridge.log(TAG + "listo");
        } catch (Throwable t) { XposedBridge.log(TAG + "no se pudo enganchar"); XposedBridge.log(t); }
    }

    private static void fail(Throwable t) {
        if (failures++ < 6) { XposedBridge.log(TAG + "error, reloj normal"); XposedBridge.log(t); }
    }

    /** El reloj grande de la pantalla de bloqueo (no vistas previas ni el reloj pequeno). */
    private static View clockOf(View v) {
        ViewParent p = v.getParent();
        while (p instanceof View) {
            String n = p.getClass().getName();
            if (n.equals("com.miui.clock.classic.ClassicPlusClockView") || n.equals("com.miui.clock.classic.ClassicPlusClock2ndView")) return (View) p;
            p = p.getParent();
        }
        return null;
    }

    /** secure reloj_iphone_alto = 0: tamano normal (9:41); 1 o vacio: numeros altos, misma letra. */
    private static boolean tall(View v) {
        return Settings.Secure.getInt(v.getContext().getContentResolver(), "reloj_iphone_alto", 1) == 1;
    }

    private static float full(View v, boolean tall) {
        return tall ? Math.max(MIN_H, BOTTOM - restTop(v) - (v.getHeight() * 0.10f + 34f)) : Digits.CLASSIC_H;
    }

    private static boolean mine(View v) {
        String n = v.getClass().getName();
        return (n.equals(TIME) || n.equals(DATE)) && clockOf(v) != null;
    }

    private static int id(View v, String n) { return v.getResources().getIdentifier(n, "id", "com.android.systemui"); }

    private static float restTop(View v) {
        float y = v.getTop();
        for (ViewParent p = v.getParent(); p instanceof View; p = p.getParent()) y += ((View) p).getTop();
        return y;
    }

    private static float restLeft(View v) {
        float x = v.getLeft();
        for (ViewParent p = v.getParent(); p instanceof View; p = p.getParent()) x += ((View) p).getLeft();
        return x;
    }

    private static boolean drawTime(TextView v, Canvas c) throws Exception {
        if (clockOf(v) == null || v.getWidth() == 0) return false;
        CharSequence cs = v.getText();
        String s = cs == null ? "" : cs.toString().trim();
        if (!s.matches("\\d{1,2}:\\d{2}")) return false;
        if (s.length() == 5 && s.charAt(0) == '0') s = s.substring(1);
        St st = (St) XposedHelpers.getAdditionalInstanceField(v, "ri");
        if (st == null) { st = new St(); XposedHelpers.setAdditionalInstanceField(v, "ri", st); }
        if (!st.ready) prepare(v, st);
        float top = (v.getHeight() * 0.10f + 34f), y0 = restTop(v) + top;
        boolean tall = tall(v);
        float full = full(v, tall);
        if (st.h < 0) { st.target = target(v, st, full); st.h = st.target; }
        String key = tall + s + "|" + Math.round(st.h);
        if (!key.equals(st.key)) { st.path = Digits.font(s, st.h); st.key = key; }

        float x0 = 540f - restLeft(v);
        int save = c.saveLayer(-restLeft(v), top - 60, 1080 - restLeft(v), top + st.h + 60, null);
        c.save();
        c.translate(x0, top);
        Digits.paint(c, st.path, st.h);
        c.restore();
        Bitmap m = mask(v.getContext());
        if (m != null) {
            Paint q = new Paint(Paint.FILTER_BITMAP_FLAG);
            q.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            float l = -restLeft(v), t = -restTop(v);
            c.drawBitmap(m, null, new RectF(l, t, l + 1080, t + 2400), q);
        }
        c.restoreToCount(save);
        return true;
    }

    private static boolean hasLetters() {
        Paint p = new Paint();
        p.setTypeface(Digits.face());
        return p.hasGlyph("J") && p.hasGlyph("m");
    }

    private static boolean drawDate(TextView v, Canvas c) {
        if (clockOf(v) == null || v.getWidth() == 0 || v.getText() == null || v.getText().length() == 0) return false;
        Calendar k = Calendar.getInstance();
        Locale es = v.getResources().getConfiguration().getLocales().get(0);
        String s = new java.text.SimpleDateFormat("EEE d MMM", es).format(k.getTime()).replace(".", "");
        if (!"es".equals(es.getLanguage())) s = new java.text.SimpleDateFormat("EEE MMM d", es).format(k.getTime());
        s = s.substring(0, 1).toUpperCase(es) + s.substring(1);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Digits.face().equals(Typeface.DEFAULT) || !hasLetters() ? Typeface.create(Typeface.DEFAULT, 600, false) : Digits.face());
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        p.setStrokeWidth(1.6f);
        p.setTextSize(56f);
        p.setColor(0xF2FFFFFF);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(s, 540f - restLeft(v), v.getHeight() - 18f, p);
        return true;
    }

    private static Bitmap mask(Context x) {
        try {
            // solo vale para la foto con la que se hizo el recorte
            int ok = Settings.Secure.getInt(x.getContentResolver(), "reloj_iphone_fondo", -1);
            if (ok < 0 || ok != WallpaperManager.getInstance(x).getWallpaperId(WallpaperManager.FLAG_LOCK)) return null;
        } catch (Throwable t) { return null; }
        if (!maskTried) {
            maskTried = true;
            try (InputStream in = Hook.class.getClassLoader().getResourceAsStream("assets/mascara.png")) {
                mask = BitmapFactory.decodeStream(in);
            } catch (Throwable t) { fail(t); }
            if (mask == null) XposedBridge.log(TAG + "sin mascara");
        }
        return mask;
    }

    /** Alto deseado: completo, o encogido hasta la primera notificacion. */
    private static float target(View v, St st, float full) {
        View n = v.getRootView().findViewById(id(v, "notification_stack_scroller"));
        if (!(n instanceof ViewGroup) || n.getVisibility() != View.VISIBLE) return full;
        ViewGroup g = (ViewGroup) n;
        n.getLocationInWindow(st.nsslLoc);
        float min = Float.MAX_VALUE;
        for (int i = 0; i < g.getChildCount(); i++) {
            View k = g.getChildAt(i);
            String c = k.getClass().getSimpleName();
            if (c.contains("Shelf") || c.contains("Footer") || c.contains("Empty") || c.contains("Header") && !c.contains("Media")) continue;
            if (k.getVisibility() != View.VISIBLE || k.getHeight() < 20 || k.getAlpha() < 0.1f) continue;
            min = Math.min(min, st.nsslLoc[1] + k.getY());
        }
        if (min == Float.MAX_VALUE) return full;
        float y0 = restTop(v) + (v.getHeight() * 0.10f + 34f);
        return Math.max(MIN_H, Math.min(full, min - 45f - y0));
    }

    private static void prepare(final TextView v, final St st) {
        st.ready = true;
        for (ViewParent p = v.getParent(); p instanceof ViewGroup; p = p.getParent()) {
            ViewGroup g = (ViewGroup) p;
            g.setClipChildren(false);
            g.setClipToPadding(false);
            if (g.getId() == id(v, "notification_panel")) break;
        }
        Torch.paint(v.getRootView().findViewById(id(v, "start_button")));
        Torch.circle(v.getRootView().findViewById(id(v, "end_button")), 0x38FFFFFF);
        final ViewTreeObserver.OnPreDrawListener l = new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                try {
                    if (!v.isShown() || st.h < 0) return true;
                    float full = full(v, tall(v));
                    st.target = target(v, st, full);
                    float d = st.target - st.h;
                    if (Math.abs(d) > 0.5f) {
                        st.h = Math.abs(d) < 2f ? st.target : st.h + d * 0.22f;
                        v.invalidate();
                    }
                } catch (Throwable t) { fail(t); }
                return true;
            }
        };
        v.getViewTreeObserver().addOnPreDrawListener(l);
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View x) {}
            @Override public void onViewDetachedFromWindow(View x) {
                x.getViewTreeObserver().removeOnPreDrawListener(l);
                x.removeOnAttachStateChangeListener(this);
                st.ready = false;
            }
        });
    }
}
