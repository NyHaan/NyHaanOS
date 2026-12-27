package com.esteban.relojiphone;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.provider.Settings;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Notificaciones del bloqueo como en iPhone: abajo, y en cascada (la primera entera y las demas
 * asomando detras). Siguen al dedo (prog 0 = recogidas, 1 = abiertas) y al soltar acaban con un muelle.
 */
final class Cascade {
    private static final String STACK = "com.android.systemui.statusbar.notification.stack.";
    private static final float BOTTOM = 2135f; // justo encima de los botones
    private static final float PEEK = 86f, SHRINK = 0.055f, GAP = 30f;

    private static Class<?> rowClass, stackClass;
    private static Field fY, fZ, fAlpha, fSx, fSy, fHeight, fClipTop, fHidden, fGone, fAmbient, fFraction, fContent, fState, fGap, fMax;
    private static Method mIntrinsic, mOnKeyguard, mContentAlpha, mContentView, mPadding, mUpdate;
    private static boolean open, receiver;
    private static int bad;
    private static Object panel;
    private static ViewGroup stack;

    private static float downX, downY;
    private static boolean track, drag, caught, downTucked;

    // movimiento
    private static final float OMEGA = 12.8f, ZETA = 0.86f; // muelle: rapidez y rebote
    private static float prog, vel, range = 300f, dragFrom;
    private static boolean moving;
    private static long last;
    private static VelocityTracker speed;

    static void hook(ClassLoader cl) {
        try {
            rowClass = cl.loadClass("com.android.systemui.statusbar.notification.row.ExpandableNotificationRow");
            stackClass = cl.loadClass(STACK + "NotificationStackScrollLayout");
            Class<?> vs = cl.loadClass(STACK + "ViewState"), es = cl.loadClass(STACK + "ExpandableViewState");
            Class<?> amb = cl.loadClass(STACK + "AmbientState");
            Class<?> ev = cl.loadClass("com.android.systemui.statusbar.notification.row.ExpandableView");
            fY = f(vs, "mYTranslation"); fZ = f(vs, "mZTranslation"); fAlpha = f(vs, "mAlpha");
            fSx = f(vs, "mScaleX"); fSy = f(vs, "mScaleY"); fHidden = f(vs, "hidden"); fGone = f(vs, "gone");
            fHeight = f(es, "height"); fClipTop = f(es, "clipTopAmount");
            fAmbient = f(stackClass, "mAmbientState"); fContent = f(stackClass, "mIntrinsicContentHeight");
            fFraction = f(amb, "mFractionToShade");
            fState = f(ev, "mViewState");
            try { fGap = f(stackClass, "mPaddingBetweenElements"); } catch (Throwable t) { fGap = null; }
            try { fMax = f(stackClass, "mMaxDisplayedNotifications"); } catch (Throwable t) { fMax = null; }
            mUpdate = stackClass.getDeclaredMethod("requestChildrenUpdate"); mUpdate.setAccessible(true);
            mIntrinsic = ev.getMethod("getIntrinsicHeight");
            mOnKeyguard = amb.getDeclaredMethod("isOnKeyguard"); mOnKeyguard.setAccessible(true);

            Class<?> act = cl.loadClass("com.android.systemui.statusbar.notification.row.ActivatableNotificationView");
            mContentAlpha = act.getDeclaredMethod("setContentAlpha", float.class); mContentAlpha.setAccessible(true);
            mContentView = act.getDeclaredMethod("getContentView"); mContentView.setAccessible(true);
            XposedHelpers.findAndHookMethod(act, "resetAllContentAlphas", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (bad > 5) return;
                    try {
                        Line l = (Line) XposedHelpers.getAdditionalInstanceField(p.thisObject, "casc");
                        if (l != null && l.shown > 0f) mContentAlpha.invoke(p.thisObject, body(l.shown));
                    } catch (Throwable t) { fail(t); }
                }
            });

            XC_MethodHook place = new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (bad > 5) return;
                    try { place(p.thisObject, (View) p.args[0]); } catch (Throwable t) { fail(t); }
                }
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (bad > 5) return;
                    try { finish((View) p.args[0], p.args.length > 1); } catch (Throwable t) { fail(t); }
                }
            };
            XposedBridge.hookMethod(es.getDeclaredMethod("applyToView", View.class), place);
            XposedBridge.hookMethod(es.getDeclaredMethod("animateTo", View.class, cl.loadClass(STACK + "AnimationProperties")), place);

            XposedHelpers.findAndHookMethod("com.android.systemui.shade.NotificationPanelViewController", cl,
                    "getKeyguardNotificationStaticPadding", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (bad > 5) return;
                    try {
                        int stock = (Integer) p.getResult();
                        if (stock <= 0) return;
                        panel = p.thisObject;
                        ViewGroup n = (ViewGroup) XposedHelpers.getObjectField(panel, "mNotificationStackScroller");
                        if (n == null || n.getWidth() > n.getHeight() || !on(n)) return;
                        stack = n;
                        listen(n.getContext());
                        float all = fContent.getFloat(n);
                        if (all < 1) return;
                        all = Math.min(all, shown(n));
                        if (rows(n).size() < 2 && !drag && !moving) { open = false; prog = 0f; }
                        float shut = Math.max(stock, BOTTOM - content(n)), full = Math.max(stock, BOTTOM - all);
                        range = shut - full;
                        p.setResult(Math.round(lerp(shut, full, prog)));
                    } catch (Throwable t) { fail(t); }
                }
            });
            XposedHelpers.findAndHookMethod("com.android.systemui.shade.NotificationShadeWindowView", cl,
                    "dispatchTouchEvent", MotionEvent.class, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (((MotionEvent) p.args[0]).getActionMasked() == MotionEvent.ACTION_DOWN) pin = pin((View) p.thisObject);
                    if (pin) return; // con el PIN delante, los toques son suyos
                    if (Torch.touch((MotionEvent) p.args[0])) { p.setResult(true); return; }
                    if (bad > 5) return;
                    try { if (touch((MotionEvent) p.args[0])) p.setResult(true); } catch (Throwable t) { fail(t); }
                }
            });
        } catch (Throwable t) { bad = 99; XposedBridge.log("RelojIphone: cascada no disponible"); XposedBridge.log(t); }
    }

    private static Field f(Class<?> c, String n) throws Exception { Field x = c.getDeclaredField(n); x.setAccessible(true); return x; }

    private static void fail(Throwable t) {
        if (bad++ < 6) { XposedBridge.log("RelojIphone: error en la cascada"); XposedBridge.log(t); }
    }

    private static boolean pin;
    private static boolean pin(View root) {
        try { View b = root.findViewById(root.getResources().getIdentifier("keyguard_bouncer_container", "id", "com.android.systemui")); return b != null && b.isShown(); } catch (Throwable t) { fail(t); return false; }
    }

    private static boolean on(View n) {
        return Settings.Secure.getInt(n.getContext().getContentResolver(), "reloj_iphone_notis", 1) == 1;
    }

    private static boolean keyguard(ViewGroup n) throws Exception { return (Boolean) mOnKeyguard.invoke(fAmbient.get(n)); }

    private static ArrayList<View> rows(ViewGroup n) throws Exception {
        ArrayList<View> r = new ArrayList<>();
        for (int i = 0; i < n.getChildCount(); i++) {
            View k = n.getChildAt(i);
            if (rowClass.isInstance(k) && k.getVisibility() != View.GONE && !fGone.getBoolean(fState.get(k))) r.add(k);
        }
        return r;
    }

    /** Cuantas notificaciones ensena el sistema con la lista abierta (las demas no caben). */
    private static int fits(ViewGroup n, ArrayList<View> r) throws Exception {
        int max = fMax == null ? -1 : fMax.getInt(n), seen = 0, ok = 0;
        if (max < 0) return r.size();
        for (int i = 0; i < n.getChildCount() && seen < max; i++) {
            View k = n.getChildAt(i);
            if (k.getVisibility() == View.GONE || !fState.getDeclaringClass().isInstance(k) || (Integer) mIntrinsic.invoke(k) == 0) continue;
            seen++;
            if (r.contains(k)) ok++;
        }
        return ok;
    }

    /** Alto de lo que de verdad se ve abierto: el del sistema suma ademas la barra de las que no caben. */
    private static float shown(ViewGroup n) throws Exception {
        ArrayList<View> r = rows(n);
        int ok = fits(n, r);
        if (ok < 1) return Float.MAX_VALUE;
        View first = r.get(0), end = r.get(ok - 1);
        float gap = fGap == null ? 19f : ((Number) fGap.get(n)).floatValue(), c = 0;
        boolean below = false;
        for (int i = 0; i < n.getChildCount(); i++) {
            View k = n.getChildAt(i);
            if (k == first) below = true;
            if (k.getVisibility() == View.GONE || !fState.getDeclaringClass().isInstance(k)) continue;
            c += (Integer) mIntrinsic.invoke(k);
            if (k == end) return c;
            c += below ? gap : GAP;
        }
        return Float.MAX_VALUE;
    }

    /** Alto de la lista recogida: hasta la primera mas lo que asoma. */
    private static float content(ViewGroup n) throws Exception {
        float all = fContent.getFloat(n);
        ArrayList<View> r = rows(n);
        if (r.size() < 2) return all;
        float c = 0;
        for (int i = 0; i < n.getChildCount(); i++) {
            View k = n.getChildAt(i);
            if (k.getVisibility() == View.GONE || fState.getDeclaringClass().isInstance(k) == false) continue;
            c += (Integer) mIntrinsic.invoke(k);
            if (k == r.get(0)) break;
            c += GAP;
        }
        return Math.min(all, c + PEEK * Math.min(2, r.size() - 1));
    }

    private static float clamp(float x) { return Math.max(0f, Math.min(1f, x)); }
    /** Opacidad del contenido normal y de la linea resumida segun lo recogida que este la tarjeta. */
    private static float body(float mix) { return clamp((0.76f - mix) / 0.40f); }
    private static float brief(float mix) { return clamp((mix - 0.55f) / 0.35f); }

    private static void place(Object st, View v) throws Exception {
        if (!rowClass.isInstance(v) || !stackClass.isInstance(v.getParent())) return;
        Line line = (Line) XposedHelpers.getAdditionalInstanceField(v, "casc");
        if (line != null) { line.mix = 0f; line.scale = 1f; }
        if (prog >= 1f) return;
        ViewGroup n = (ViewGroup) v.getParent();
        if (n.getWidth() > n.getHeight() || !keyguard(n) || !on(n)) return;
        ArrayList<View> r = rows(n);
        int i = r.indexOf(v);
        if (i < 1) return;
        Object s0 = fState.get(r.get(0));
        float shade = clamp(fFraction.getFloat(fAmbient.get(n)) * 5f); // al bajar el panel se abre
        float mix = clamp(1f - prog) * (1f - shade);
        if (mix <= 0f) return;

        // Se recorre desde la primera: sitio en la lista abierta, sitio en la pila y mezcla de ambos.
        float gap = fGap == null ? 19f : ((Number) fGap.get(n)).floatValue();
        float y0 = fY.getFloat(s0), edge = y0 + fHeight.getInt(s0), list = y0, prevEnd = edge;
        float y = 0, sc = 1, clip = 0, h = 0;
        boolean from = false;
        int k = -1;
        for (int c = 0; c < n.getChildCount(); c++) {
            View q = n.getChildAt(c);
            if (q == r.get(0)) from = true;
            if (!from || q.getVisibility() == View.GONE || !fState.getDeclaringClass().isInstance(q)) continue;
            int at = r.indexOf(q);
            h = (Integer) mIntrinsic.invoke(q);
            if (at > 0) {
                k = Math.min(at, 2);
                float s = 1f - SHRINK * k, p = q.getPivotY();
                sc = lerp(1f, s, mix);
                y = lerp(list, edge + PEEK * k - p - s * (h - p), mix);
                clip = (prevEnd - 16f - y - p) / sc + p;
                prevEnd = y + p + sc * (h - p);
                if (q == v) break;
            }
            list += h + gap;
        }
        fY.setFloat(st, y);
        fSx.setFloat(st, sc);
        fSy.setFloat(st, sc);
        fHeight.setInt(st, Math.round(h));
        fClipTop.setInt(st, Math.max(0, Math.round(clip)));
        fZ.setFloat(st, fZ.getFloat(s0) - i);
        boolean extra = i >= fits(n, r); // no cabe abierta: que no asome para luego desaparecer
        float seen = i > 2 ? clamp((1f - mix) * 3f) : 1f;
        if (extra) seen = lerp(i > 2 ? 0f : clamp(mix * 2f - 0.6f), seen, shade);
        fHidden.setBoolean(st, i > 2 && seen <= 0f);
        fAlpha.setFloat(st, fAlpha.getFloat(s0) * seen);
        if (line == null) {
            line = new Line(v);
            XposedHelpers.setAdditionalInstanceField(v, "casc", line);
            v.getOverlay().add(line);
        }
        line.mix = mix;
        line.scale = sc;
        line.setBounds(0, 0, v.getWidth(), Math.round(h));
        line.center = h - PEEK / (1f - SHRINK * Math.min(i, 2)) / 2f - 1f;
    }

    /** Tras colocar la tarjeta: tamano exacto y contenido oculto si asoma por detras. */
    private static void finish(View v, boolean animated) throws Exception {
        if (!rowClass.isInstance(v)) return;
        Line l = (Line) XposedHelpers.getAdditionalInstanceField(v, "casc");
        if (l == null) return;
        if ((!animated && l.fresh) || drag || moving) { l.cur = l.scale; l.shown = l.mix; }
        l.fresh = false;
        settle(v, l);
    }

    /** Fija el tamano (el sistema lo repone a 1 a su aire) y limpia cuando la tarjeta vuelve a ser normal. */
    private static void settle(View v, Line l) throws Exception {
        boolean live = drag || moving;
        float d = l.scale - l.cur, m = l.mix - l.shown;
        l.cur = live || Math.abs(d) < 0.001f ? l.scale : l.cur + d * 0.13f;
        l.shown = live || Math.abs(m) < 0.01f ? l.mix : l.shown + m * 0.13f;
        if (v.getScaleX() != l.cur) v.setScaleX(l.cur);
        if (v.getScaleY() != l.cur) v.setScaleY(l.cur);
        if (l.shown != l.drawn) { l.drawn = l.shown; mContentAlpha.invoke(v, body(l.shown)); l.invalidateSelf(); }
        if (l.cur != l.scale || l.shown != l.mix) v.postInvalidateOnAnimation();
        else if (l.mix <= 0f && l.scale == 1f && !live) {
            v.getOverlay().remove(l);
            XposedHelpers.removeAdditionalInstanceField(v, "casc");
        }
    }

    private static void frame() throws Exception {
        ViewGroup n = stack;
        if (n == null) return;
        boolean kg = keyguard(n);
        for (int i = 0; i < n.getChildCount(); i++) {
            View v = n.getChildAt(i);
            Line l = (Line) XposedHelpers.getAdditionalInstanceField(v, "casc");
            if (l == null) continue;
            if (!kg && l.mix > 0f) { l.mix = l.shown = 0f; l.scale = l.cur = 1f; }
            settle(v, l);
        }
    }

    /** Linea "icono  nombre  mensaje  hora" de las tarjetas de atras; copia lo que la propia tarjeta ensena. */
    static final class Line extends Drawable {
        final View row;
        final TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        float mix, shown, drawn = -1f, scale = 1f, cur = 1f, center;
        boolean fresh = true;
        TextView title, text, time;
        ImageView icon;

        Line(View row) { this.row = row; }

        private void find(View v, int depth) {
            if (v.getVisibility() != View.VISIBLE || depth > 12) return;
            if (v instanceof TextView) {
                TextView t = (TextView) v;
                if (t.getText() == null || t.getText().toString().trim().isEmpty()) return;
                if (t.getClass().getName().contains("DateTime")) { if (time == null) time = t; }
                else if (t.getId() == android.R.id.title || title == null) title = t;
                else if (text == null) text = t;
            } else if (v instanceof ImageView) {
                if (icon == null && v.getWidth() >= 50 && ((ImageView) v).getDrawable() != null) icon = (ImageView) v;
            } else if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) find(g.getChildAt(i), depth + 1);
            }
        }

        @Override public void draw(Canvas c) {
            float show = brief(shown);
            if (show <= 0f || bad > 5) return;
            try {
                title = text = time = null; icon = null;
                Object root = mContentView.invoke(row);
                if (root instanceof View) find((View) root, 0);
                int a = Math.round(255 * show);
                float w = getBounds().width(), x = 46f, right = w - 46f;
                if (icon != null) {
                    float size = 50f, k = size / Math.max(icon.getWidth(), icon.getHeight());
                    int s = c.saveLayerAlpha(x, center - size / 2, x + size, center + size / 2, a);
                    c.translate(x, center - size / 2);
                    c.scale(k, k);
                    icon.draw(c);
                    c.restoreToCount(s);
                    x += size + 22f;
                }
                p.setTextSize(37f);
                float base = center - (p.ascent() + p.descent()) / 2f;
                if (time != null) {
                    p.setTypeface(android.graphics.Typeface.DEFAULT);
                    p.setColor(0xFFFFFFFF); p.setAlpha(a * 55 / 100);
                    String q = time.getText().toString();
                    right -= p.measureText(q);
                    c.drawText(q, right, base, p);
                    right -= 20f;
                }
                if (title != null) {
                    p.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, 600, false));
                    p.setColor(0xFFFFFFFF); p.setAlpha(a * 92 / 100);
                    String q = TextUtils.ellipsize(title.getText().toString(), p, (right - x) * (text == null ? 1f : .55f), TextUtils.TruncateAt.END).toString();
                    c.drawText(q, x, base, p);
                    x += p.measureText(q) + 14f;
                }
                if (text != null && right - x > 60f) {
                    p.setTypeface(android.graphics.Typeface.DEFAULT);
                    p.setColor(0xFFFFFFFF); p.setAlpha(a * 68 / 100);
                    c.drawText(TextUtils.ellipsize(text.getText().toString().replace('\n', ' '), p, right - x, TextUtils.TruncateAt.END).toString(), x, base, p);
                }
            } catch (Throwable t) { fail(t); }
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static boolean touch(MotionEvent e) throws Exception {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            track = drag = caught = downTucked = false;
            ViewGroup n = stack;
            if (n == null || !n.isShown() || n.getAlpha() < 0.5f || !keyguard(n) || !on(n)) return false;
            ArrayList<View> r = rows(n);
            if (r.size() < 2) return false;
            int[] l = new int[2];
            n.getLocationInWindow(l);
            float top = l[1] + r.get(0).getTranslationY(), first = top + fHeight.getInt(fState.get(r.get(0)));
            downX = e.getX(); downY = e.getY();
            boolean over = downY > top - 10 && downY < BOTTOM + 30;
            if (moving) { // agarrarla en pleno movimiento
                if (over) { track = caught = true; moving = false; }
            } else if (!open) {
                track = over;
                downTucked = track && downY > first;
            } else track = over && scroll(n) <= 0;
            if (track) {
                if (speed != null) speed.recycle();
                speed = VelocityTracker.obtain();
                speed.addMovement(e);
            }
            return false;
        }
        if (drag) {
            if (speed != null) speed.addMovement(e);
            if (a == MotionEvent.ACTION_MOVE) follow(e.getY());
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                drag = false;
                float v = 0f;
                if (speed != null) { speed.computeCurrentVelocity(1000); v = -speed.getYVelocity(); }
                float p = prog + v * 0.12f / span();
                vel = v / span();
                go(a == MotionEvent.ACTION_UP ? p > (open ? 0.8f : 0.2f) : open);
            }
            return true;
        }
        if (!track) return false;
        if (speed != null) speed.addMovement(e);
        float dx = e.getX() - downX, dy = e.getY() - downY;
        if (a == MotionEvent.ACTION_MOVE) {
            if (Math.abs(dx) > 30 && Math.abs(dx) > Math.abs(dy)) { track = false; if (caught) go(open); return false; }
            if (caught ? Math.abs(dy) > 6 : open ? dy > 20 : dy < -20) {
                track = false;
                cancel(e);
                drag = true;
                downY = e.getY();
                dragFrom = prog;
                return true;
            }
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            track = false;
            if (caught) { vel = 0f; go(open); }
            else if (a == MotionEvent.ACTION_UP && downTucked && Math.abs(dx) < 25 && Math.abs(dy) < 25) {
                cancel(e);
                vel = 0f;
                go(true);
                return true;
            }
        }
        return false;
    }

    /** Cancela lo que hubiera debajo del dedo: el gesto pasa a ser de la cascada. */
    private static void cancel(MotionEvent e) {
        MotionEvent c = MotionEvent.obtain(e);
        c.setAction(MotionEvent.ACTION_CANCEL);
        stack.getRootView().dispatchTouchEvent(c);
        c.recycle();
    }

    /** Recorrido del dedo para abrir del todo: el mismo que hace la primera tarjeta, con un minimo comodo. */
    private static float span() { return Math.max(260f, range); }

    private static void follow(float y) throws Exception {
        float p = dragFrom + (downY - y) / span();
        if (p > 1f) p = 1f + soft((p - 1f) * span()) / span();
        else if (p < 0f) p = -soft(-p * span()) / span();
        prog = p;
        apply();
    }

    /** Resistencia elastica al pasarse de los extremos. */
    private static float soft(float px) { return 40f * (1f - 1f / (px * 0.4f / 40f + 1f)); }

    /** Suelta la cascada hacia abierta o recogida conservando la velocidad del dedo. */
    private static void go(boolean want) {
        if (want != open && stack != null) stack.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        open = want;
        vel = Math.max(-9f, Math.min(9f, vel));
        last = 0L;
        moving = true;
        Choreographer.getInstance().removeFrameCallback(SPRING); // nunca dos a la vez
        Choreographer.getInstance().postFrameCallback(SPRING);
    }

    private static final Choreographer.FrameCallback SPRING = new Choreographer.FrameCallback() {
        @Override public void doFrame(long now) {
            if (!moving || drag) return;
            try {
                float dt = last == 0L ? 1f / 120f : Math.min(0.04f, (now - last) / 1e9f), to = open ? 1f : 0f;
                last = now;
                for (int i = 0; i < 8; i++) {
                    vel += (-OMEGA * OMEGA * (prog - to) - 2f * ZETA * OMEGA * vel) * dt / 8f;
                    prog += vel * dt / 8f;
                }
                if (Math.abs(prog - to) < 0.0015f && Math.abs(vel) < 0.03f) { prog = to; vel = 0f; moving = false; }
                apply();
                if (moving) Choreographer.getInstance().postFrameCallback(this);
            } catch (Throwable t) { moving = false; prog = open ? 1f : 0f; fail(t); }
        }
    };

    private static int scroll(ViewGroup n) {
        try { return (Integer) XposedHelpers.getObjectField(n, "mOwnScrollY"); } catch (Throwable t) { return 0; }
    }

    /** Recoloca la lista ya, sin la animacion fija del sistema. */
    private static void apply() throws Exception {
        if (stack == null || panel == null) return;
        if (mPadding == null) {
            for (Class<?> k = panel.getClass(); k != null && mPadding == null; k = k.getSuperclass()) {
                try { mPadding = k.getDeclaredMethod("requestScrollerTopPaddingUpdate", boolean.class); mPadding.setAccessible(true); }
                catch (NoSuchMethodException up) { }
            }
        }
        mPadding.invoke(panel, false);
        mUpdate.invoke(stack);
    }

    private static void shut() throws Exception {
        moving = drag = track = open = false;
        prog = vel = 0f;
        apply();
    }

    private static void listen(Context x) {
        if (receiver) return;
        receiver = true;
        stack.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                if (bad <= 5) try { frame(); } catch (Throwable t) { fail(t); }
                return true;
            }
        });
        x.getApplicationContext().registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { try { shut(); } catch (Throwable t) { fail(t); } }
        }, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }
}
