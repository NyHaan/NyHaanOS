package com.esteban.nyhaanos;

import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowManager;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

import com.esteban.nyhaanos.Live.Act;

/**
 * Isla alrededor de la camara: musica, llamadas, carga y todo lo que cuenta Live (temporizador, grabaciones, mapas...).
 * Como en el iPhone: tocar abre la app, mantener la expande, deslizar arriba cierra, deslizar de lado la esconde. Si pasan dos cosas, la segunda va en una burbuja a la derecha.
 * Apagar: settings put secure nyhaan_isla 0
 */
final class Island extends View {
    private static final int MUSIC = Live.MUSIC, CHARGE = Live.CHARGE, CALL = Live.CALL;
    private static final int RED = 0xFFFF453A, GREEN = 0xFF30D158, WHITE = 0xFFFFFFFF, ORANGE = 0xFFFF9F0A, BLUE = 0xFF0A84FF, PURPLE = 0xFF7D7AFF;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static Island me;
    private static boolean barHidden;
    private static Object banners; // quien muestra los avisos flotantes

    static void hook(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod("com.android.systemui.SystemUIApplication", cl, "onCreate", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    final Context x = (Context) p.thisObject;
                    Live.cx = x;
                    H.postDelayed(new Runnable() { @Override public void run() { boot(x, 0); } }, 4000);
                }
            });
            XposedHelpers.findAndHookMethod("com.android.systemui.statusbar.CommandQueue", cl, "setWindowState",
                    int.class, int.class, int.class, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if ((Integer) p.args[0] != 0 || (Integer) p.args[1] != 1) return; // barra de estado
                    final boolean hidden = (Integer) p.args[2] != 0;
                    H.post(new Runnable() { @Override public void run() { barHidden = hidden; if (me != null) me.refresh(); } });
                }
            });
            // La carga ya sale en la isla: sin el aviso verde de Xiaomi encima
            XposedHelpers.findAndHookMethod("com.android.systemui.toast.MIUIStrongToastControl", cl, "showCustomStrongToast",
                    "com.android.systemui.toast.bean.StrongToastModel", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        if (!works() || p.args[0] == null) return;
                        String q = (String) XposedHelpers.getObjectField(p.args[0], "charge");
                        if (q != null && !q.isEmpty()) p.setResult(null);
                    } catch (Throwable t) { Hook.log(t); }
                }
            });
            // No molestar y silencio ya salen en la isla: sin la franja negra de Xiaomi que tapa toda la barra
            XposedHelpers.findAndHookMethod("com.android.systemui.toast.MIUIStrongToastControl", cl, "showCustomStrongToast", android.os.Bundle.class, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        if (me == null || me.dead || !me.on() || p.args[0] == null) return;
                        String q = String.valueOf(((android.os.Bundle) p.args[0]).getString("param"));
                        if (q.contains("miui_statusbar_dnd_mode") || q.contains("miui_statusbar_silent_mode")) { p.setResult(null); android.util.Log.i("NyHaanIsla", "franja quitada"); }
                    } catch (Throwable t) { Hook.log(t); }
                }
            });
        } catch (Throwable t) { XposedBridge.log("NyHaanOS: isla no disponible"); Hook.log(t); }
        // Un aviso flotante cae justo donde esta la isla abierta: se recoge antes de que aparezca, para que no se monten
        try {
            XposedHelpers.findAndHookMethod("com.android.systemui.statusbar.policy.HeadsUpManager", cl, "setEntryPinned", "com.android.systemui.statusbar.phone.HeadsUpManagerPhone$HeadsUpEntryPhone", boolean.class, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) { banners = p.thisObject; if ((Boolean) p.args[1] && me != null) me.fold(); }
            });
            // Con un aviso flotante delante, su ventana se queda tambien con los toques de la barra: se le quita el trozo de la isla
            XposedHelpers.findAndHookMethod("com.android.systemui.statusbar.phone.StatusBarTouchableRegionManager", cl, "calculateTouchableRegion", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        if (p.getResult() == null || me == null || me.v.to != 1 || me.opened != null) return;
                        android.graphics.Region g = new android.graphics.Region((android.graphics.Region) p.getResult());
                        Rect r = new Rect(); me.box.roundOut(r); r.top = 0; r.bottom = 100;
                        g.op(r, android.graphics.Region.Op.DIFFERENCE);
                        p.setResult(g);
                    } catch (Throwable t) { Hook.log(t); }
                }
            });
            XposedBridge.hookAllMethods(XposedHelpers.findClass("com.android.systemui.statusbar.AlertingNotificationManager", cl), "showNotification", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) { // video descartado: sin el aviso de "guardada"
                    try { if (Live.tossed((android.service.notification.StatusBarNotification) XposedHelpers.getObjectField(p.args[0], "mSbn"))) p.setResult(null); } catch (Throwable t) { Hook.log(t); }
                }
            });
        } catch (Throwable t) { Hook.log(t); }
        try { Live.hook(cl); } catch (Throwable t) { Hook.log(t); }
    }

    static boolean works() { Island i = me; if (i != null) i.look(); return i != null && !i.dead && !i.locked && !i.land && !barHidden && i.on(); }

    private static void boot(final Context x, final int n) {
        try { if (me == null) me = new Island(x); }
        catch (Throwable t) {
            me = null;
            Hook.log(t);
            if (n < 5) H.postDelayed(new Runnable() { @Override public void run() { boot(x, n + 1); } }, 8000);
        }
    }

    private final WindowManager wm;
    private final KeyguardManager km;
    private final android.os.PowerManager power;
    private final MediaSessionManager msm;
    private final Paint black = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG), art = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint tx = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Path path = new Path();
    private final Matrix mx = new Matrix();

    private MediaController ctl;
    private String title = "", artist = "", muted, key = "", front, opened;
    private final HashSet<String> hidden = new HashSet<>();
    private Bitmap cover;
    private boolean playing, locked, land, ringing, off, dead;
    private long pausedAt, chargeUntil, callStart, openAt;
    private int level;
    private Act cur, drawn, side;   // lo que toca ahora, lo que se pinta y la burbuja
    private final Act music = new Act(MUSIC, "musica"), charge = new Act(CHARGE, "carga"), phone = new Act(CALL, "telefono");

    // muelles: v = visible, e = abierta, w = ancho recogida, f = contenido
    private final Spring v = new Spring(0, 15f, .80f), e = new Spring(0, 14f, .82f), w = new Spring(250, 15f, .85f), f = new Spring(1, 16f, 1f), b = new Spring(0, 15f, .80f);
    private final RectF dot = new RectF();
    private boolean ticking;
    private long last;

    private static final class Spring {
        float x, vel, to, om, ze;
        Spring(float x, float om, float ze) { this.x = to = x; this.om = om; this.ze = ze; }
        boolean step(float dt) {
            for (int i = 0; i < 4; i++) { vel += (-om * om * (x - to) - 2 * ze * om * vel) * dt / 4; x += vel * dt / 4; }
            float eps = Math.max(1f, Math.abs(to)) * 0.002f;
            if (Math.abs(x - to) < eps && Math.abs(vel) < eps * 20) { x = to; vel = 0; return false; }
            return true;
        }
    }

    private Island(Context x) throws Exception {
        super(x);
        wm = x.getSystemService(WindowManager.class);
        km = x.getSystemService(KeyguardManager.class);
        msm = x.getSystemService(MediaSessionManager.class);
        power = x.getSystemService(android.os.PowerManager.class);
        black.setColor(0xFF000000);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(2f);
        locked = km.isKeyguardLocked();
        land = x.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;

        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, 1180, 2041 /* STATUS_BAR_ADDITIONAL: debajo del panel */,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        p.gravity = 0x30; // TOP
        p.layoutInDisplayCutoutMode = 3;
        p.setFitInsetsTypes(0);
        p.setTitle("NyHaanIsla");
        try { XposedHelpers.setIntField(p, "privateFlags", XposedHelpers.getIntField(p, "privateFlags") | 0x20000000 /* TRUSTED_OVERLAY */); } catch (Throwable t) { Hook.log(t); }
        touchOnlyPill();
        setVisibility(GONE);
        wm.addView(this, p);

        IntentFilter i = new IntentFilter();
        for (String a : new String[]{Intent.ACTION_SCREEN_OFF, Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT, Intent.ACTION_POWER_CONNECTED, Intent.ACTION_BATTERY_CHANGED}) i.addAction(a);
        x.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context c, Intent n) { try { got(n); } catch (Throwable t) { Hook.log(t); } } }, i);
        msm.addOnActiveSessionsChangedListener(new MediaSessionManager.OnActiveSessionsChangedListener() {
            @Override public void onActiveSessionsChanged(List<MediaController> l) { sessions(l); }
        }, null, H);
        sessions(msm.getActiveSessions(null));
        try { x.getSystemService(TelephonyManager.class).registerTelephonyCallback(x.getMainExecutor(), new Calls()); } catch (Throwable t) { Hook.log(t); }
        Live.start(x, again);
        XposedBridge.log("NyHaanOS: isla lista");
    }

    private final class Calls extends TelephonyCallback implements TelephonyCallback.CallStateListener {
        @Override public void onCallStateChanged(int s) {
            ringing = s == TelephonyManager.CALL_STATE_RINGING;
            if (s == TelephonyManager.CALL_STATE_OFFHOOK) { if (callStart == 0) callStart = SystemClock.elapsedRealtime(); } else callStart = 0;
            refresh();
        }
    }

    private void got(Intent n) {
        String a = String.valueOf(n.getAction());
        if (a.equals(Intent.ACTION_BATTERY_CHANGED)) { level = n.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / Math.max(1, n.getIntExtra(BatteryManager.EXTRA_SCALE, 100)); if (cur == charge) invalidate(); low(n.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0); return; }
        if (a.equals(Intent.ACTION_SCREEN_OFF)) { off = true; e.to = 0; }
        if (a.equals(Intent.ACTION_SCREEN_ON)) off = false;
        locked = a.equals(Intent.ACTION_SCREEN_OFF) || (!a.equals(Intent.ACTION_USER_PRESENT) && km.isKeyguardLocked());
        if (a.equals(Intent.ACTION_POWER_CONNECTED) && !locked) { chargeUntil = SystemClock.uptimeMillis() + 3500; H.postDelayed(again, 3600); }
        refresh();
    }

    private boolean warned;
    private void low(boolean plugged) {
        if (plugged || level > 22) warned = false;
        else if (level > 0 && level <= 20 && !warned) { warned = true; Live.say("pila", "Batería baja", level + " %", 4000); }
    }

    private final MediaController.Callback cb = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { state(s); if (!playing && loud()) sessions(msm.getActiveSessions(null)); else refresh(); }
        @Override public void onMetadataChanged(MediaMetadata m) { meta(m); refresh(); }
        @Override public void onSessionDestroyed() { sessions(msm.getActiveSessions(null)); }
    };
    private final Runnable again = new Runnable() { @Override public void run() { refresh(); } };

    private void sessions(List<MediaController> l) {
        try {
            MediaController best = null;
            if (l != null) for (MediaController c : l) {
                PlaybackState s = c.getPlaybackState();
                if (c.getMetadata() == null || s == null) continue;
                if (s.getState() == PlaybackState.STATE_PLAYING) { best = c; break; }
                if (best == null) best = c;
            }
            if (ctl != null) ctl.unregisterCallback(cb);
            ctl = best;
            for (MediaController c : others) c.unregisterCallback(ear);
            others.clear();
            if (l != null) for (MediaController c : l) if (c != best) { c.registerCallback(ear, H); others.add(c); }
            if (ctl != null) { ctl.registerCallback(cb, H); meta(ctl.getMetadata()); state(ctl.getPlaybackState()); } else playing = false;
            refresh();
        } catch (Throwable t) { Hook.log(t); }
    }

    /** Los demas reproductores. Hay que guardarlos: si no, Android los borra de la memoria y la isla no se entera de que suenan. */
    private final java.util.ArrayList<MediaController> others = new java.util.ArrayList<>();
    /** Si otra app empieza a sonar, la isla se pasa a ella. */
    private final MediaController.Callback ear = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { if (!playing && s != null && s.getState() == PlaybackState.STATE_PLAYING) sessions(msm.getActiveSessions(null)); }
    };
    private boolean loud() {
        for (MediaController c : others) { PlaybackState s = c.getPlaybackState(); if (s != null && s.getState() == PlaybackState.STATE_PLAYING && c.getMetadata() != null) return true; }
        return false;
    }

    private void state(PlaybackState s) {
        boolean now = s != null && (s.getState() == PlaybackState.STATE_PLAYING || (playing && s.getState() == PlaybackState.STATE_BUFFERING));
        if (playing && !now) { pausedAt = SystemClock.uptimeMillis(); H.postDelayed(again, 4100); }
        if (now && !playing) muted = null; // al volver a reproducir, vuelve
        playing = now;
    }

    private void meta(MediaMetadata m) {
        if (m == null) return;
        title = text(m, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        artist = text(m, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
        String k = title + "|" + artist;
        if (!k.equals(key)) { key = k; if (muted != null && !muted.equals(k)) muted = null; }
        Bitmap b = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        if (b != null && b.getConfig() == Bitmap.Config.HARDWARE) b = b.copy(Bitmap.Config.ARGB_8888, false);
        if (b != null) {
            int q = Math.min(b.getWidth(), b.getHeight());
            b = Bitmap.createBitmap(b, (b.getWidth() - q) / 2, (b.getHeight() - q) / 2, q, q);
            if (q > CARD) b = Bitmap.createScaledBitmap(b, CARD, CARD, true);
            b.setHasMipMap(true);
        }
        cover = b; wave = tint(b);
        art.setShader(b == null ? null : new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
    }
    private int wave = WHITE;
    private static final int CARD = 800;
    /** Alto de la caratula grande cuando la musica esta abierta. */
    private float big() { return cover == null ? 40 : CARD; }
    private final Paint veil = new Paint();
    /** El color mas vivo de la portada, como las barras del iPhone. */
    private static int tint(Bitmap b) {
        if (b == null) return WHITE;
        Bitmap s = Bitmap.createScaledBitmap(b, 10, 10, true);
        float best = 0; float[] h = new float[3], w = new float[3];
        for (int i = 0; i < 100; i++) { android.graphics.Color.colorToHSV(s.getPixel(i % 10, i / 10), h); if (h[1] * h[2] > best) { best = h[1] * h[2]; w = h.clone(); } }
        if (best < .12f) return WHITE;
        w[1] = Math.min(.72f, w[1]); w[2] = Math.max(.88f, w[2]);
        return android.graphics.Color.HSVToColor(w);
    }
    private static String text(MediaMetadata m, String a, String b) {
        CharSequence s = m.getText(a);
        if (TextUtils.isEmpty(s)) s = m.getText(b);
        return s == null ? "" : s.toString();
    }

    private boolean on() { return Settings.Secure.getInt(getContext().getContentResolver(), "nyhaan_isla", 1) == 1; }

    private static int rank(Act a) {
        switch (a.kind) {
            case Live.CHARGE: case Live.INFO: return 0;
            case Live.CALL: return 1; case Live.REC: return 2; case Live.SCREEN: return 3; case Live.TIMER: return a.mode == -2 ? 7 : 4; case Live.WATCH: return a.mode == 2 ? 8 : 5;
            case Live.NAV: return 6; case Live.MUSIC: return 9; case Live.OTHER: return 10; case Live.PROG: return 11; default: return 12;
        }
    }
    private List<Act> list() {
        long now = SystemClock.uptimeMillis();
        List<Act> l = new ArrayList<>();
        if (now < chargeUntil) l.add(charge);
        if (Live.info() != null) l.add(Live.info());
        boolean call = false;
        for (Act a : Live.ALL.values()) {
            if (a.key.equals("mic") && callStart != 0) continue;
            if (a.kind == Live.WATCH && a.mode == 2 && System.currentTimeMillis() - a.sys > 30000) continue;
            if (a.still != 0 && now - a.still > 30000 && !a.key.equals(opened)) continue;
            if (hidden.contains(a.key) || a.pkg.equals(Live.top) && !a.key.equals("mic")) continue;
            if (a.kind == CALL) call = true;
            l.add(a);
        }
        if (callStart != 0 && !call && !Live.top.contains("incallui")) l.add(phone);
        boolean in = ctl != null && ctl.getPackageName().equals(Live.top);
        if (ctl != null && !in && !key.equals(muted) && (playing || music.key.equals(opened) || (pausedAt != 0 && now - pausedAt < 4000))) l.add(music);
        java.util.Collections.sort(l, new java.util.Comparator<Act>() { @Override public int compare(Act x, Act y) { return rank(x) - rank(y); } });
        return l;
    }

    private void refresh() {
        try { choose(); } catch (Throwable t) { Hook.log(t); }
    }
    /** El estado se pregunta cada vez: los avisos del sistema llegan a veces desordenados y la isla se quedaba escondida. */
    private String was = "", said = "";
    private void look() {
        locked = km.isKeyguardLocked();
        off = !power.isInteractive();
        land = getContext().getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        String s = "bloqueo=" + locked + " apagada=" + off + " horizontal=" + land + " barra=" + !barHidden + " suena=" + ringing + " rota=" + dead;
        if (!s.equals(was)) { was = s; H.post(new Runnable() { @Override public void run() { Live.retip(); } }); android.util.Log.i("NyHaanIsla", s); }
    }
    static boolean shows(String key) { return me != null && key.equals(me.opened); }
    private void choose() {
        look();
        if (opened == null && !Live.lit) Live.ALL.remove("luz"); // apagada y ya cerrada
        hidden.retainAll(Live.ALL.keySet());
        Act p = null, q = null;
        if (!dead && on() && !locked && !off && !land && !barHidden && !ringing) {
            List<Act> l = list();
            if (!l.isEmpty()) p = l.get(0);
            if (p != null && !p.brief()) {
                for (Act a : l) if (a.key.equals(front)) p = a;
                for (Act a : l) if (a != p && !a.brief()) { q = a; break; }
            }
        }
        if (p == null || !p.key.equals(opened)) opened = null;
        e.to = opened == null ? 0 : 1;
        if (p != null) {
            if (drawn == null || !drawn.key.equals(p.key)) if (drawn != null && v.x > .3f) { f.x = 0; f.vel = 0; }
            drawn = p;
            w.to = wide(p);
            if (v.x < .02f) w.x = w.to;
            setVisibility(VISIBLE);
        }
        cur = p;
        String s = "sale=" + (p == null ? "nada" : p.kind + " " + p.key) + " junto=" + (q == null ? "-" : q.kind) + " delante=" + Live.top + (p == null && playing ? " sonando=" + ctl.getPackageName() + " escondida=" + key.equals(muted) : "");
        if (!s.equals(said)) { said = s; android.util.Log.i("NyHaanIsla", s); }
        v.to = p == null ? 0 : 1;
        if (q != null) side = q;
        b.to = q == null || opened != null ? 0 : 1;
        run();
        beat();
    }
    private void fold() {
        if (opened == null && e.to == 0) return;
        e.om = 32f; e.ze = 1f; opened = null;
        refresh();
    }
    /** Hay delante un aviso que no se deja apartar: alarma o temporizador sonando, llamada entrante. */
    private boolean stuck() {
        try {
            if (banners == null || !(Boolean) XposedHelpers.getObjectField(banners, "mHasPinnedNotification")) return false;
            for (Object x : ((java.util.stream.Stream<?>) XposedHelpers.callMethod(banners, "getAllEntries")).toArray()) {
                android.app.Notification n = ((android.service.notification.StatusBarNotification) XposedHelpers.getObjectField(x, "mSbn")).getNotification();
                if (n.fullScreenIntent != null || (n.flags & android.app.Notification.FLAG_ONGOING_EVENT) != 0 || android.app.Notification.CATEGORY_ALARM.equals(n.category) || android.app.Notification.CATEGORY_CALL.equals(n.category)) return true;
            }
        } catch (Throwable t) { Hook.log(t); }
        return false;
    }
    private void open(boolean yes) {
        if (yes && stuck()) { android.util.Log.i("NyHaanIsla", "aviso fijo delante: no se abre"); return; }
        if (yes) {
            e.om = 14f; e.ze = .82f;
            try { if (banners != null && (Boolean) XposedHelpers.getObjectField(banners, "mHasPinnedNotification")) XposedHelpers.callMethod(banners, "unpinAll", true); } catch (Throwable t) { Hook.log(t); }
        }
        opened = yes && cur != null ? cur.key : null; openAt = SystemClock.uptimeMillis(); refresh(); }

    /** Ancho recogida: lo justo para que el texto quepa al lado de la camara, que va en el centro. */
    private float wide(Act a) {
        if (a == charge) return 2 * (45 + Math.max(size("Cargando", 32), size(level + " %", 32) + 66) + 30);
        if (a.kind == Live.INFO) return 2 * (45 + (sign(a) ? size(word(a), 32) : Math.max(66 + Math.min(200, size(a.title, 32)), size(a.text, 32))) + 30);
        if (a.kind == MUSIC || a.kind == Live.TORCH) return 250;
        if (a.kind == Live.NAV && !a.hint.isEmpty()) return Math.max(250, 2 * (45 + Math.max(66 + size(a.near, 32), size(right(a), 32)) + 30));
        return Math.min(460, Math.max(240, 2 * (52 + size(right(a), 32) + 22)));
    }
    private float size(String s, float z) { tx.setTextSize(z); tx.setTypeface(BOLD); return tx.measureText(s.replaceAll("[0-9]", "0")); }
    /** Avisos de un dibujo y una palabra: silencio, sonido, no molestar. */
    private static boolean sign(Act a) { return a.key.equals("luna") || a.key.equals("campana") || a.key.equals("muda"); }
    private static String word(Act a) { return a.key.equals("luna") ? a.text : a.title; }
    private static int hue(Act a) { return a.key.equals("luna") ? PURPLE : a.key.equals("campana") ? WHITE : a.key.equals("cascos") ? GREEN : RED; }
    private String right(Act a) {
        if (a == phone) return clock(callStart == 0 ? 0 : SystemClock.elapsedRealtime() - callStart);
        if (a.kind == Live.PROG) return Math.round(a.part * 100) + "%";
        if (a.mode != 0) return clock(a.time());
        if (a.kind == Live.NAV && !a.hint.isEmpty()) return a.hint;
        if (a.kind == Live.NAV && !a.near.isEmpty()) return a.near;
        if (a.kind == Live.NAV) return a.title.length() > 9 ? a.title.substring(0, 8) + "…" : a.title;
        return "";
    }

    // ---- movimiento ----
    private void run() {
        if (ticking || getVisibility() != VISIBLE) return;
        ticking = true; last = 0;
        Choreographer.getInstance().postFrameCallback(frame);
    }
    private final Choreographer.FrameCallback frame = new Choreographer.FrameCallback() {
        @Override public void doFrame(long t) {
            float dt = last == 0 ? 1 / 60f : Math.min(.04f, (t - last) / 1e9f);
            last = t;
            boolean go = v.step(dt) | e.step(dt) | w.step(dt) | f.step(dt) | b.step(dt);
            place();
            invalidate();
            if (go) { Choreographer.getInstance().postFrameCallback(this); return; }
            ticking = false; clear();
            if (b.to == 0) side = null;
            if (v.to == 0) { drawn = null; setVisibility(GONE); } else beat();
        }
    };
    /** Barras de musica y relojes: solo lo justo para no gastar bateria. */
    private final Runnable pulse = new Runnable() { @Override public void run() { if (getVisibility() == VISIBLE && !off) { chores = SystemClock.uptimeMillis(); if (cur != null && Math.abs(wide(cur) - w.to) > 1) refresh(); if (!ticking) { invalidate(); clear(); } beat(); } } };
    /** Ondas de voz y punto de grabar: a cada refresco de la pantalla, o se ven a tirones. Lo demas (iconos de la barra, ancho) sigue 4 veces por segundo. */
    private long chores;
    private final Choreographer.FrameCallback flow = new Choreographer.FrameCallback() { @Override public void doFrame(long n) {
        if (getVisibility() != VISIBLE || off) return;
        if (SystemClock.uptimeMillis() - chores > 250) { pulse.run(); return; }
        if (!ticking) invalidate();
        beat();
    } };
    private static boolean flows(Act a) { return a != null && (a.kind == Live.REC || a.kind == Live.SCREEN) && a.runs(); }
    private void beat() {
        H.removeCallbacks(pulse); Choreographer.getInstance().removeFrameCallback(flow);
        if (getVisibility() != VISIBLE || off) return;
        if (opened != null && SystemClock.uptimeMillis() - openAt > 7000) { opened = null; refreshSoon(); }
        if (cur == null) return;
        if (flows(cur) || flows(side) && b.to == 1) Choreographer.getInstance().postFrameCallback(flow);
        else if (cur == music && playing) H.postDelayed(pulse, 80);
        else if (cur == phone || cur.runs() || side != null && (side == phone || side.runs()) || opened != null) H.postDelayed(pulse, 250);
    }
    private void refreshSoon() { H.removeCallbacks(again); H.post(again); }

    private void place() {
        float a = Art.clamp(v.x), o = e.x, pw = Art.lerp(Art.lerp(84, w.x, v.x), drawn == music ? CARD : getWidth() - 48, o), ph = Art.lerp(Art.lerp(70, 82, a), tall(), o), top = Art.lerp(10, 14, o), c = getWidth() / 2f;
        box.set(c - pw / 2, top, c + pw / 2, top + ph);
        float s = Art.clamp(b.x), z = Art.lerp(40, 82, s), x = Art.lerp(c, box.right + 12 + z / 2, s), y = top + 41;
        dot.set(x - z / 2, y - z / 2, x + z / 2, y + z / 2);
    }
    private float tall() { return drawn == null || drawn == music ? big() + 312 : words(drawn) ? 376 : drawn.kind == Live.PROG ? 250 : drawn.kind == Live.TORCH ? 316 : 220; }

    // Los iconos de la barra que quedan debajo de la isla se apagan mientras tanto
    private final List<View> trays = new ArrayList<>(), dim = new ArrayList<>();
    private void clear() {
        try {
            if (trays.isEmpty()) {
                Class<?> g = Class.forName("android.view.WindowManagerGlobal");
                Object all = XposedHelpers.getObjectField(g.getMethod("getInstance").invoke(null), "mViews");
                for (Object o : new ArrayList<Object>((List<?>) all)) if (o.getClass().getName().endsWith("StatusBarWindowView")) find((View) o);
                if (trays.isEmpty()) return;
            }
            boolean show = v.to == 1;
            float l = box.left - 6, r = (b.to == 1 ? dot.right : box.right) + 6;
            int[] at = new int[2];
            for (View q : dim) q.setTransitionAlpha(1);
            dim.clear();
            if (show) for (View q : trays) { android.view.ViewGroup k = (android.view.ViewGroup) q; for (int i = 0; i < k.getChildCount(); i++) {
                View n = k.getChildAt(i); n.getLocationOnScreen(at);
                if (n.getVisibility() == VISIBLE && n.getWidth() > 0 && at[0] < r && at[0] + n.getWidth() > l) { n.setTransitionAlpha(0); dim.add(n); }
            } }
        } catch (Throwable t) { Hook.log(t); }
    }
    private void find(View q) {
        if (!(q instanceof android.view.ViewGroup)) return;
        if (q.getClass().getName().endsWith("IconContainer")) { trays.add(q); return; }
        for (int i = 0; i < ((android.view.ViewGroup) q).getChildCount(); i++) find(((android.view.ViewGroup) q).getChildAt(i));
    }
    /** Botones con texto solo si no se sabe dibujar lo que hacen. */
    private static boolean words(Act a) {
        for (int i = 0; i < a.does.size(); i++) if (a.pics.get(i) == null && kind(a.names.get(i)) == 0) return true;
        return false;
    }

    private void touchOnlyPill() throws Exception {
        final Class<?> li = Class.forName("android.view.ViewTreeObserver$OnComputeInternalInsetsListener"), in = Class.forName("android.view.ViewTreeObserver$InternalInsetsInfo");
        final Method set = in.getMethod("setTouchableInsets", int.class);
        final java.lang.reflect.Field reg = in.getField("touchableRegion");
        final Object l = Proxy.newProxyInstance(li.getClassLoader(), new Class<?>[]{li}, new java.lang.reflect.InvocationHandler() {
            @Override public Object invoke(Object o, Method m, Object[] a) throws Throwable {
                if (m.getName().equals("onComputeInternalInsets")) {
                    set.invoke(a[0], 3);
                    Rect r = new Rect();
                    if (v.to == 1) box.roundOut(r);
                    android.graphics.Region g = (android.graphics.Region) reg.get(a[0]);
                    g.set(r);
                    if (v.to == 1 && b.to == 1) { dot.roundOut(r); g.union(r); }
                    return null;
                }
                return m.getName().equals("hashCode") ? (Object) System.identityHashCode(o) : m.getName().equals("equals") ? (Object) (o == a[0]) : "isla";
            }
        });
        final Method add = ViewTreeObserver.class.getMethod("addOnComputeInternalInsetsListener", li);
        addOnAttachStateChangeListener(new OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View q) { try { add.invoke(getViewTreeObserver(), l); } catch (Throwable t) { dead = true; Hook.log(t); setVisibility(GONE); } }
            @Override public void onViewDetachedFromWindow(View q) { }
        });
    }

    // ---- dedo ----
    private float dx, dy;
    private boolean moved, held;
    private final Runnable hold = new Runnable() { @Override public void run() {
        held = true;
        if (cur == null || cur.brief() || cur == phone || opened != null) return;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        if (onDot()) { front = side.key; cur = side; }
        open(true);
    } };
    private boolean sliding;
    private boolean onDot() { return opened == null && b.to == 1 && side != null && dx > box.right + 4; }

    @Override public boolean onTouchEvent(MotionEvent m) {
        try { return touch(m); } catch (Throwable t) { Hook.log(t); return true; }
    }
    private boolean touch(MotionEvent m) {
        int a = m.getActionMasked();
        if (a == MotionEvent.ACTION_OUTSIDE) { if (opened != null) open(false); return false; }
        openAt = SystemClock.uptimeMillis();
        if (a == MotionEvent.ACTION_DOWN) sliding = opened != null && cur != null && cur.kind == Live.TORCH && m.getY() > box.top + 190;
        if (sliding) { // barra de intensidad
            int was = Live.power;
            Live.power(Math.round(100 * (m.getX() - box.left - 48) / (box.width() - 96)));
            if (was != Live.power) { performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); invalidate(); }
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { sliding = false; Live.keep(); if (!Live.lit) Live.torch(true); beat(); }
            return true;
        }
        if (a == MotionEvent.ACTION_DOWN) { dx = m.getX(); dy = m.getY(); moved = held = false; H.postDelayed(hold, 330); return true; }
        float x = m.getX() - dx, y = m.getY() - dy;
        boolean open = opened != null, bubble = onDot();
        if (a == MotionEvent.ACTION_MOVE) {
            if (moved || held || Math.max(Math.abs(x), Math.abs(y)) < 36) return true;
            moved = true;
            H.removeCallbacks(hold);
            if (Math.abs(x) > Math.abs(y)) { if (!open) hide(bubble ? side : cur); }
            else if (y < 0) { if (open) open(false); }
            else if (!open) panel();
            return true;
        }
        H.removeCallbacks(hold);
        if (a != MotionEvent.ACTION_UP || moved || held || cur == null) return true;
        if (bubble) { app(side); return true; }
        if (cur == phone) { getContext().getSystemService(TelecomManager.class).showInCallScreen(false); return true; }
        if (cur.kind == Live.TORCH) {
            if (!open) { open(true); return true; }
            if (m.getX() > box.right - 190 && m.getY() < box.top + 190) { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); Live.torch(!Live.lit); }
            return true;
        }
        if (cur.brief()) return true;
        if (!open) { app(cur); return true; }
        if (cur != music) {
            int i = button(cur, m.getX(), m.getY());
            if (i < 0) { app(cur); return true; }
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            boolean done = cur.kind == Live.SCREEN;
            send(cur.does.get(i));
            if (done) { e.om = 24f; e.ze = 1f; open(false); return true; } // parada la grabacion ya no hay nada que mirar
            beat();
            return true;
        }
        if (ctl == null) return true;
        float cx = getWidth() / 2f, tx = m.getX(), ty = m.getY() - box.top;
        MediaController.TransportControls t = ctl.getTransportControls();
        if (ty > big() + 196) {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if (tx < cx - 100) t.skipToPrevious(); else if (tx > cx + 100) t.skipToNext(); else if (playing) t.pause(); else t.play();
        } else if (ty > big() + 118) {
            long d = length();
            if (d > 0) t.seekTo((long) (d * Art.clamp((tx - box.left - 136) / (box.width() - 272))));
        } else app(cur);
        beat();
        return true;
    }
    private void hide(Act a) {
        if (a == null || a.brief() || a == phone || a.kind == CALL) return;
        if (a == music) muted = key; else hidden.add(a.key);
        refresh();
    }
    /** Donde cae el boton i: circulos a la izquierda si traen dibujo, pastillas abajo si solo traen texto. */
    private RectF spot(Act a, int i) {
        if (!words(a)) { float x = a.kind == CALL || a.kind == Live.NAV ? box.right - 152 - (a.does.size() - 1 - i) * 136 : box.left + 40 + i * 136, y = box.top + 54; return new RectF(x, y, x + 112, y + 112); }
        float n = a.does.size(), g = 20, z = (box.width() - 80 - g * (n - 1)) / n, x = box.left + 40 + i * (z + g);
        return new RectF(x, box.top + 252, x + z, box.top + 336);
    }
    private int button(Act a, float x, float y) {
        for (int i = 0; i < a.does.size(); i++) { RectF q = spot(a, i); q.inset(-10, -14); if (q.contains(x, y)) return i; }
        return -1;
    }
    private void send(PendingIntent p) {
        try { p.send(getContext(), 0, null, null, null, null, android.app.ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(1).toBundle()); } catch (Throwable t) { Hook.log(t); }
    }
    private void panel() {
        try { Object s = getContext().getSystemService("statusbar"); s.getClass().getMethod("expandNotificationsPanel").invoke(s); } catch (Throwable t) { Hook.log(t); }
    }
    private void app(Act a) {
        if (a == null || a.brief()) return;
        if (a == phone) { getContext().getSystemService(TelecomManager.class).showInCallScreen(false); return; }
        if (a.kind == Live.TORCH || a.kind == Live.SCREEN && !a.does.isEmpty() && opened == null) { front = a.key; cur = a; open(true); return; }
        open(false);
        try {
            if (a != music && a.open != null) { send(a.open); return; }
            Intent i = getContext().getPackageManager().getLaunchIntentForPackage(a == music ? ctl.getPackageName() : a.pkg);
            if (i != null) getContext().startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            else if (a == music && ctl.getSessionActivity() != null) send(ctl.getSessionActivity());
        } catch (Throwable t) { Hook.log(t); }
    }

    // ---- dibujo ----
    @Override protected void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        land = c.orientation == Configuration.ORIENTATION_LANDSCAPE;
        refresh();
    }
    private long length() { MediaMetadata m = ctl == null ? null : ctl.getMetadata(); return m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION); }
    private long position() {
        PlaybackState s = ctl == null ? null : ctl.getPlaybackState();
        if (s == null) return 0;
        return Math.max(0, s.getPosition() + (playing ? (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed()) : 0));
    }
    private static String clock(long ms) { long s = ms / 1000; return (s >= 3600 ? s / 3600 + ":" + (s / 60 % 60 < 10 ? "0" : "") : "") + s / 60 % 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60; }

    @Override protected void onDraw(Canvas c) {
        if (dead) return;
        try { paint(c); } catch (Throwable t) { dead = true; Hook.log(t); H.post(new Runnable() { @Override public void run() { setVisibility(GONE); } }); }
    }
    private static final Typeface BOLD = Typeface.create(Typeface.DEFAULT, 600, false);
    private void say(Canvas c, String s, float x, float y, float size, int color, boolean bold, float a, Paint.Align al, float max) {
        tx.setTextSize(size); tx.setTypeface(bold ? BOLD : Typeface.DEFAULT); tx.setColor(color); tx.setTextAlign(al);
        tx.setAlpha(Math.round((color >>> 24) * Art.clamp(a)));
        if (max > 0) s = TextUtils.ellipsize(s, tx, max, TextUtils.TruncateAt.END).toString();
        c.drawText(s, x, y - (tx.ascent() + tx.descent()) / 2, tx);
    }
    private void paint(Canvas c) {
        place();
        float a = Art.clamp(v.x), o = Art.clamp(e.x), r = Art.lerp(box.height() / 2, Math.min(box.height() / 2, 118), o), mid = box.top + 41, t = SystemClock.uptimeMillis() % 1000000 / 1000f;
        black.setAlpha(Math.round(255 * Art.clamp(a * 3)));
        c.drawRoundRect(box, r, r, black);
        rim.setColor(WHITE); rim.setAlpha(Math.round(26 * a));
        c.drawRoundRect(box.left + 1, box.top + 1, box.right - 1, box.bottom - 1, r - 1, r - 1, rim);
        if (b.x > .02f && side != null) {
            float q = Art.clamp(b.x * 2) * a, m = dot.width() / 2;
            black.setAlpha(Math.round(255 * q)); c.drawCircle(dot.centerX(), dot.centerY(), m, black);
            rim.setAlpha(Math.round(26 * q)); c.drawCircle(dot.centerX(), dot.centerY(), m - 1, rim);
            if (side == music) face(c, dot.centerX(), dot.centerY(), m - 13, Art.clamp((b.x - .5f) * 2) * a); else glyph(c, side, dot.centerX(), dot.centerY(), 27, Art.clamp((b.x - .5f) * 2) * a, t);
        }
        if (drawn == null) return;
        int s = c.save();
        path.rewind(); path.addRoundRect(box, r, r, Path.Direction.CW); c.clipPath(path);
        float in = Art.clamp((a - .55f) / .45f) * Art.clamp(f.x), small = in * Art.clamp(1 - o * 3), big = in * Art.clamp((o - .45f) / .55f);
        if (drawn == charge) {
            say(c, "Cargando", box.left + 30, mid, 32, WHITE, true, in, Paint.Align.LEFT, 0);
            say(c, level + " %", box.right - 96, mid, 32, GREEN, true, in, Paint.Align.RIGHT, 0);
            float bx = box.right - 82;
            pen(GREEN, in * .4f, 0); c.drawRoundRect(bx, mid - 13, bx + 48, mid + 13, 9, 9, ink); c.drawRoundRect(bx + 51, mid - 5, bx + 55, mid + 5, 2, 2, ink);
            pen(GREEN, in, 0); int cut = c.save(); c.clipRect(bx, mid - 13, bx + 48 * level / 100f, mid + 13); c.drawRoundRect(bx, mid - 13, bx + 48, mid + 13, 9, 9, ink); c.restoreToCount(cut);
        } else if (drawn.kind == Live.INFO) {
            glyph(c, drawn, box.left + 44, mid, 25, in, t);
            if (sign(drawn)) say(c, word(drawn), box.right - 30, mid, 32, hue(drawn), true, in, Paint.Align.RIGHT, 0);
            else {
                say(c, drawn.title, box.left + 82, mid, 32, WHITE, true, in, Paint.Align.LEFT, box.width() / 2 - 45 - 82);
                say(c, drawn.text, box.right - 30, mid, 32, hue(drawn), true, in, Paint.Align.RIGHT, 0);
            }
        } else if (drawn != music) {
            if (small > 0) {
                glyph(c, drawn, box.left + 41, mid, 27, small, t);
                if (drawn.kind == Live.TORCH) { pen(WHITE, small, 0); c.drawCircle(box.right - 40, mid, 8, ink); }
                else { if (drawn.kind == Live.NAV && !drawn.hint.isEmpty()) say(c, drawn.near, box.left + 78, mid, 32, WHITE, true, small, Paint.Align.LEFT, 0); say(c, right(drawn), box.right - 24, mid, 32, tone(drawn), true, small, Paint.Align.RIGHT, 0); }
            }
            if (big > 0) wideView(c, drawn, big, t);
        } else {
            float A = big(), sz = Art.lerp(56, cover == null ? 0 : box.width(), o), ax = box.left + Art.lerp(14, 0, o), ay = box.top + Art.lerp(13, 0, o), ar = Art.lerp(15, r, o);
            if (cover != null) {
                mx.setScale(sz / cover.getWidth(), sz / cover.getHeight()); mx.postTranslate(ax, ay);
                art.getShader().setLocalMatrix(mx); art.setAlpha(Math.round(255 * in));
                c.drawRoundRect(ax, ay, ax + sz, ay + sz, ar, ar, art);
                if (o > .05f) { // se funde con el negro de abajo
                    veil.setShader(new android.graphics.LinearGradient(0, ay + sz - 170, 0, ay + sz, 0x00000000, 0xFF000000, Shader.TileMode.CLAMP)); veil.setAlpha(Math.round(255 * o));
                    c.drawRect(ax, ay + sz - 170, ax + sz, ay + sz + 2, veil);
                }
            } else { ink.setStyle(Paint.Style.FILL); ink.setColor(WHITE); ink.setAlpha(Math.round(60 * in)); c.drawRoundRect(ax, ay, ax + sz, ay + sz, ar, ar, ink); }
            ink.setStyle(Paint.Style.FILL); ink.setColor(wave); ink.setAlpha(Math.round(255 * in));
            float ex = box.right - Art.lerp(64, 116, o), ey = Art.lerp(mid, box.top + A + 40, o), k = Art.lerp(1, 1.5f, o);
            for (int i = 0; i < 5; i++) {
                float h = playing ? 7 + 9 * (1 + (float) (Math.sin(t * (5.1f + i * 1.7f) + i * 2.1f) * .6 + Math.sin(t * (8.3f - i) + i) * .4)) : 6, x = ex + i * 9.5f * k;
                c.drawRoundRect(x, ey - h * k / 2 * 1.4f, x + 5.5f * k, ey + h * k / 2 * 1.4f, 2.8f * k, 2.8f * k, ink);
            }
            if (big > 0) {
                float x = box.left + 48, max = ex - 28 - x;
                say(c, title, x, box.top + A + 18, 44, 0xFFFFFFFF, true, big, Paint.Align.LEFT, max);
                say(c, artist, x, box.top + A + 72, 35, 0xB0FFFFFF, false, big, Paint.Align.LEFT, max);
                float l = box.left + 136, rr = box.right - 136, y = box.top + A + 146; long d = length(), p = position();
                ink.setColor(0xFFFFFFFF); ink.setAlpha(Math.round(64 * big)); c.drawRoundRect(l, y - 8, rr, y + 8, 8, 8, ink);
                if (d > 0) {
                    ink.setAlpha(Math.round(225 * big)); float q = l + (rr - l) * Art.clamp(p / (float) d); int cut = c.save(); c.clipRect(l, y - 8, q, y + 8); c.drawRoundRect(l, y - 8, rr, y + 8, 8, 8, ink); c.restoreToCount(cut);
                    say(c, clock(p), l - 20, y, 27, 0xB0FFFFFF, true, big, Paint.Align.RIGHT, 0); say(c, "-" + clock(Math.max(0, d - p)), rr + 20, y, 27, 0xB0FFFFFF, true, big, Paint.Align.LEFT, 0);
                }
                float cx = getWidth() / 2f, cy = box.top + A + 232;
                ink.setColor(0xFFFFFFFF); ink.setAlpha(Math.round(255 * big));
                skip(c, cx - 200, cy, -1); skip(c, cx + 200, cy, 1);
                if (playing) { c.drawRoundRect(cx - 26, cy - 32, cx - 8, cy + 32, 7, 7, ink); c.drawRoundRect(cx + 8, cy - 32, cx + 26, cy + 32, 7, 7, ink); }
                else tri(c, cx - 22, cy, 54, 34, 1);
            }
        }
        c.restoreToCount(s);
    }
    private static int tone(Act a) { return a.kind == Live.REC || a.kind == Live.SCREEN ? RED : a.kind == CALL ? GREEN : a.kind == Live.TIMER || a.kind == Live.WATCH ? ORANGE : a.kind == Live.PROG ? BLUE : WHITE; }
    private void pen(int color, float a, float width) { ink.setStyle(width > 0 ? Paint.Style.STROKE : Paint.Style.FILL); ink.setStrokeWidth(width); ink.setStrokeCap(Paint.Cap.ROUND); ink.setStrokeJoin(Paint.Join.ROUND); ink.setColor(color); ink.setAlpha(Math.round((color >>> 24) * Art.clamp(a))); }
    private void pic(Canvas c, Bitmap b, float x, float y, float r, float a) {
        if (b == null) return;
        mx.setScale(2 * r / b.getWidth(), 2 * r / b.getHeight()); mx.postTranslate(x - r, y - r);
        plain.setAlpha(Math.round(255 * Art.clamp(a))); c.drawBitmap(b, mx, plain);
    }
    private final Paint plain = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private void face(Canvas c, float x, float y, float r, float a) {
        if (cover == null) { pen(0x55FFFFFF, a, 0); c.drawCircle(x, y, r, ink); return; }
        mx.setScale(2 * r / cover.getWidth(), 2 * r / cover.getHeight()); mx.postTranslate(x - r, y - r);
        art.getShader().setLocalMatrix(mx); art.setAlpha(Math.round(255 * Art.clamp(a))); c.drawCircle(x, y, r, art);
    }
    /** El dibujito de cada cosa, centrado en x,y con radio r. */
    private void glyph(Canvas c, Act k, float x, float y, float r, float a, float t) {
        float z = r * .19f;
        switch (k.kind) {
            case Live.TIMER: {
                float q = k.total > 0 ? Art.clamp(k.time() / (float) k.total) : 1;
                pen(ORANGE, a * .3f, z); c.drawCircle(x, y, r * .86f, ink);
                pen(ORANGE, a, z); c.drawArc(x - r * .86f, y - r * .86f, x + r * .86f, y + r * .86f, -90, 360 * q, false, ink);
                double g = q * 2 * Math.PI; c.drawLine(x, y, x + (float) Math.sin(g) * r * .46f, y - (float) Math.cos(g) * r * .46f, ink);
                break;
            }
            case Live.WATCH: {
                pen(ORANGE, a, z); c.drawCircle(x, y + r * .1f, r * .76f, ink); c.drawLine(x - r * .2f, y - r * .96f, x + r * .2f, y - r * .96f, ink);
                double g = k.time() % 60000 / 60000d * 2 * Math.PI; c.drawLine(x, y + r * .1f, x + (float) Math.sin(g) * r * .46f, y + r * .1f - (float) Math.cos(g) * r * .46f, ink);
                break;
            }
            case Live.REC: {
                pen(RED, k.runs() ? a : a * .5f, r * .17f);
                for (int i = -2; i <= 2; i++) { float h = k.runs() ? r * (.13f + .37f * (1 - .13f * Math.abs(i)) * (1 + (float) (Math.sin(t * (7.6f + i * 1.3f) + i * 1.9f) * .62 + Math.sin(t * (12.3f - i * 1.7f) + i * 2.6f) * .38))) : r * .12f; c.drawLine(x + i * r * .36f, y - h, x + i * r * .36f, y + h, ink); }
                break;
            }
            case Live.SCREEN: pen(RED, a, z); c.drawCircle(x, y, r * .82f, ink); { float q = .5f + .5f * (float) Math.sin(t * 4.2f); pen(RED, a * (.45f + .55f * q), 0); c.drawCircle(x, y, r * (.36f + .12f * q), ink); } break;
            case CALL: pen(GREEN, a, 0); handset(c, x, y, r * .1f); break;
            case Live.PROG: pic(c, k.icon, x, y, r * .58f, a); pen(BLUE, a * .3f, z); c.drawCircle(x, y, r * .92f, ink); pen(BLUE, a, z); c.drawArc(x - r * .92f, y - r * .92f, x + r * .92f, y + r * .92f, -90, 360 * k.part, false, ink); break;
            case Live.TORCH: pen(WHITE, a, z); poly(c, x, y, r, -.5f, -.8f, .5f, -.8f, .5f, -.5f, .26f, -.14f, .26f, .85f, -.26f, .85f, -.26f, -.14f, -.5f, -.5f, -.5f, -.8f); c.drawLine(x, y + r * .12f, x, y + r * .3f, ink); break;
            case Live.INFO: info(c, k.key, x, y, r, a, z); break;
            default: pic(c, k.icon, x, y, r, a);
        }
    }
    private void info(Canvas c, String k, float x, float y, float r, float a, float z) {
        if (k.equals("pila")) { pen(RED, a, z); c.drawRoundRect(x - r * .9f, y - r * .5f, x + r * .7f, y + r * .5f, r * .2f, r * .2f, ink); c.drawLine(x + r * .95f, y - r * .15f, x + r * .95f, y + r * .15f, ink); pen(RED, a, 0); c.drawRect(x - r * .68f, y - r * .28f, x - r * .35f, y + r * .28f, ink); return; }
        pen(k.equals("luna") ? PURPLE : k.equals("muda") ? RED : WHITE, a, z);
        if (k.equals("luna")) { ink.setStyle(Paint.Style.FILL_AND_STROKE); path.rewind(); path.addArc(x - r * .8f, y - r * .8f, x + r * .8f, y + r * .8f, -60, -265); path.quadTo(x - r * .25f, y + r * .1f, x + r * .4f, y - r * .69f); c.drawPath(path, ink); return; }
        if (k.equals("cascos")) { c.drawArc(x - r * .75f, y - r * .8f, x + r * .75f, y + r * .7f, 180, 180, false, ink); c.drawRoundRect(x - r * .92f, y, x - r * .5f, y + r * .75f, r * .18f, r * .18f, ink); c.drawRoundRect(x + r * .5f, y, x + r * .92f, y + r * .75f, r * .18f, r * .18f, ink); return; }
        ink.setStyle(Paint.Style.FILL_AND_STROKE);
        poly(c, x, y, r, -.8f, .45f, -.55f, .1f, -.5f, -.4f, -.2f, -.75f, .2f, -.75f, .5f, -.4f, .55f, .1f, .8f, .45f, -.8f, .45f); c.drawLine(x - r * .16f, y + r * .8f, x + r * .16f, y + r * .8f, ink);
        if (k.equals("muda")) { pen(0xFF000000, a, z * 3); c.drawLine(x - r * .85f, y - r * .85f, x + r * .85f, y + r * .85f, ink); pen(RED, a, z); c.drawLine(x - r * .85f, y - r * .85f, x + r * .85f, y + r * .85f, ink); }
    }
    private void poly(Canvas c, float x, float y, float r, float... p) { path.rewind(); for (int i = 0; i < p.length; i += 2) if (i == 0) path.moveTo(x + p[0] * r, y + p[1] * r); else path.lineTo(x + p[i] * r, y + p[i + 1] * r); c.drawPath(path, ink); }

    /** Abierta: botones o dibujo a la izquierda y el reloj grande a la derecha; si no hay reloj, titulo y texto. */
    private void wideView(Canvas c, Act k, float a, float t) {
        boolean words = words(k);
        float y = box.top + (words ? 126 : 110), l = box.left + 40, r = box.right - 48;
        if (k.kind == CALL && !words) {
            if (k.icon != null) { int n = c.save(); path.rewind(); path.addCircle(l + 56, y, 56, Path.Direction.CW); c.clipPath(path); pic(c, k.icon, l + 56, y, 56, a); c.restoreToCount(n); }
            l += 140; r = box.right - 40 - 136 * k.does.size();
            say(c, right(k), l, y - 27, 32, GREEN, true, a, Paint.Align.LEFT, 0);
            say(c, k.title, l, y + 20, 44, WHITE, true, a, Paint.Align.LEFT, r - l);
        }
        else if (k.kind == Live.NAV && !words) { glyph(c, k, l + 56, y, 50, a, t); l += 140; r = box.right - 64 - 136 * k.does.size(); }
        else if (k.does.isEmpty() || words) { glyph(c, k, l + 56, y, 50, a, t); l += 140; }
        for (int i = 0; i < k.does.size(); i++) {
            RectF q = spot(k, i);
            int what = kind(k.names.get(i)); if (what == 4 && k.kind == Live.PROG && k.names.size() > 1) what = 1; /* Brave y Chrome llaman Detener a la pausa */ if (what == 3 && k.kind == Live.REC) what = 4;
            int base = k.kind == CALL && what == 3 ? RED : k.kind == CALL && what == 5 ? GREEN : what == 1 || what == 2 ? (tone(k) & 0xFFFFFF) | 0x50000000 : what == 4 ? RED : 0x3DFFFFFF;
            pen(base, a, 0);
            c.drawRoundRect(q, q.height() / 2, q.height() / 2, ink);
            if (words) say(c, k.names.get(i), q.centerX(), q.centerY(), 32, WHITE, true, a, Paint.Align.CENTER, q.width() - 36);
            else { if (k.kind == CALL || k.kind == Live.NAV) { sign(c, what, q.centerX(), q.centerY(), WHITE, a); continue; } if (!sign(c, what, q.centerX(), q.centerY(), what < 3 ? tone(k) : WHITE, a)) pic(c, k.pics.get(i), q.centerX(), q.centerY(), 56, a); l = q.right + 24; }
        }
        if (k.kind == CALL && !words) return;
        if (k.kind == Live.TORCH) { // nombre centrado y boton redondo de apagar
            say(c, k.title, l, y - 26, 42, WHITE, true, a, Paint.Align.LEFT, r - l - 140);
            say(c, Live.lit ? Live.power + " %" : "Apagada", l, y + 28, 34, 0xB0FFFFFF, false, a, Paint.Align.LEFT, 0);
            float x = box.right - 96, p = box.left + 48, q = box.right - 48, v = box.top + 236;
            pen(0x33FFFFFF, a, 0); c.drawRoundRect(p, v - 26, q, v + 26, 26, 26, ink);
            pen(Live.lit ? WHITE : 0x66FFFFFF, a, 0); int n = c.save(); c.clipRect(p, v - 26, p + (q - p) * Live.power / 100f, v + 26); c.drawRoundRect(p, v - 26, q, v + 26, 26, 26, ink); c.restoreToCount(n);
            pen(Live.lit ? WHITE : 0x33FFFFFF, a, 0); c.drawCircle(x, y, 56, ink);
            pen(Live.lit ? 0xFF000000 : WHITE, a, 8); c.drawArc(x - 23, y - 21, x + 23, y + 25, -55, 290, false, ink); c.drawLine(x, y - 27, x, y - 2, ink);
            return;
        }
        if (k.mode != 0) {
            String s = right(k);
            float z = s.length() > 5 ? 82 : 98;
            say(c, s, r, y, z, tone(k), false, a, Paint.Align.RIGHT, 0);
            tx.setTextSize(z); float n = tx.measureText(s.replaceAll("[0-9]", "0"));
            say(c, k.kind == CALL || k.kind == Live.OTHER ? k.title : k.text.isEmpty() ? k.title : k.text, r - n - 18, y + z * .22f, 34, tone(k), false, a, Paint.Align.RIGHT, r - n - 18 - l);
        } else {
            say(c, k.title, l, k.text == null || k.text.isEmpty() ? y : y - 30, 42, WHITE, true, a, Paint.Align.LEFT, r - l);
            say(c, k.text, l, y + 28, 34, 0xB0FFFFFF, false, a, Paint.Align.LEFT, r - l);
            if (k.kind == Live.PROG) { pen(0x33FFFFFF, a, 0); c.drawRoundRect(l, y + 68, r, y + 80, 6, 6, ink); pen(BLUE, a, 0); c.drawRoundRect(l, y + 68, l + (r - l) * k.part, y + 80, 6, 6, ink); }
        }
    }
    /** Que hace un boton segun su nombre: 1 pausa, 2 seguir, 3 cerrar, 4 parar, 5 contestar. */
    static int kind(String s) {
        s = s == null ? "" : s.toLowerCase();
        if (s.contains("paus")) return 1;
        if (s.contains("continu") || s.contains("reanud") || s.contains("resum") || s.contains("seguir")) return 2;
        if (s.contains("colgar") || s.contains("rechaz") || s.contains("cancel") || s.contains("cerrar") || s.contains("salir") || s.contains("exit") || s.contains("finaliz") || s.contains("hang") || s.contains("declin") || s.contains("terminar")) return 3;
        if (s.contains("deten") || s.contains("parar") || s.contains("stop") || s.contains("guardar")) return 4;
        return s.contains("contest") || s.contains("respond") || s.contains("answer") ? 5 : 0;
    }
    private boolean sign(Canvas c, int what, float x, float y, int color, float a) {
        if (cur != null && cur.kind == CALL && (what == 3 || what == 5)) { // auricular: tumbado para colgar, de pie para contestar
            int n = c.save(); if (what == 5) c.rotate(-135, x, y);
            pen(WHITE, a, 15); c.drawArc(x - 30, y - 13, x + 30, y + 45, 205, 130, false, ink); pen(WHITE, a, 17); c.drawLine(x - 27, y + 6, x - 26, y + 12, ink); c.drawLine(x + 27, y + 6, x + 26, y + 12, ink);
            c.restoreToCount(n); return true;
        }
        if (what == 0 || what == 5) return false;
        pen(color, a, what == 3 ? 9 : 0);
        if (what == 1) { c.drawRoundRect(x - 19, y - 23, x - 6, y + 23, 5, 5, ink); c.drawRoundRect(x + 6, y - 23, x + 19, y + 23, 5, 5, ink); }
        else if (what == 2) tri(c, x - 15, y, 40, 24, 1);
        else if (what == 3) { c.drawLine(x - 19, y - 19, x + 19, y + 19, ink); c.drawLine(x + 19, y - 19, x - 19, y + 19, ink); }
        else c.drawRoundRect(x - 19, y - 19, x + 19, y + 19, 7, 7, ink);
        return true;
    }
    /** Auricular inclinado, macizo; u = tamano de una de las 24 unidades del dibujo. */
    private void handset(Canvas c, float x, float y, float u) {
        path.rewind(); path.moveTo(6.62f, 10.79f);
        path.rCubicTo(1.44f, 2.83f, 3.76f, 5.14f, 6.59f, 6.59f); path.rLineTo(2.2f, -2.2f); path.rCubicTo(.27f, -.27f, .67f, -.36f, 1.02f, -.24f);
        path.rCubicTo(1.12f, .37f, 2.33f, .57f, 3.57f, .57f); path.rCubicTo(.55f, 0, 1, .45f, 1, 1); path.lineTo(21, 20); path.rCubicTo(0, .55f, -.45f, 1, -1, 1);
        path.rCubicTo(-9.39f, 0, -17, -7.61f, -17, -17); path.rCubicTo(0, -.55f, .45f, -1, 1, -1); path.rLineTo(3.5f, 0); path.rCubicTo(.55f, 0, 1, .45f, 1, 1);
        path.rCubicTo(0, 1.25f, .2f, 2.45f, .57f, 3.57f); path.rCubicTo(.11f, .35f, .03f, .74f, -.25f, 1.02f); path.close();
        int n = c.save(); c.translate(x, y); c.scale(u, u); c.translate(-12, -12); c.drawPath(path, ink); c.restoreToCount(n);
    }
    private void tri(Canvas c, float x, float y, float len, float h, int dir) { path.rewind(); path.moveTo(x, y - h); path.lineTo(x + len * dir, y); path.lineTo(x, y + h); path.close(); c.drawPath(path, ink); }
    private void skip(Canvas c, float x, float y, int d) { tri(c, x - 34 * d, y, 34, 24, d); tri(c, x, y, 34, 24, d); }
}
