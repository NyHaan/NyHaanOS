package com.esteban.nyhaanos;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.media.AudioRecordingConfiguration;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Lo que esta pasando en el telefono y puede salir en la isla: sale de los avisos del sistema, del microfono, de la linterna... */
final class Live {
    static final int CHARGE = 1, INFO = 2, CALL = 3, REC = 4, SCREEN = 5, TIMER = 6, WATCH = 7, NAV = 8, MUSIC = 9, PROG = 10, OTHER = 11, TORCH = 12;
    private static final String CRONO = "com.esteban.nyhaanos.CRONO";

    static final class Act {
        final int kind; final String key;
        String pkg = "", title = "", text = "", hint = "", near = ""; // en una ruta: minutos que faltan y metros al giro
        int mode;            // 1 sube, -1 baja, 2/-2 en pausa, 0 sin reloj
        long when, sys, total;
        float part = -1;     // 0..1 si es un avance
        long still;          // desde cuando esta en pausa una descarga
        Bitmap icon;
        PendingIntent open;
        final List<PendingIntent> does = new ArrayList<>();
        final List<Bitmap> pics = new ArrayList<>();   // null = boton con texto
        final List<String> names = new ArrayList<>();
        Act(int kind, String key) { this.kind = kind; this.key = key; }
        long time() {
            long now = Math.abs(mode) == 2 ? sys : System.currentTimeMillis();
            return Math.max(0, mode > 0 ? now - when : mode < 0 ? when - now + 999 : 0);
        }
        boolean runs() { return Math.abs(mode) == 1; }
        boolean brief() { return kind == INFO || kind == CHARGE; }
    }

    private static final Handler H = new Handler(Looper.getMainLooper());
    static final LinkedHashMap<String, Act> ALL = new LinkedHashMap<>();
    static String top = "";
    private static Runnable changed;
    static Context cx;
    private static Act info;
    private static long infoUntil;

    static void hook(ClassLoader cl) {
        XC_MethodHook post = new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if (!(p.args[0] instanceof StatusBarNotification)) return;
                final StatusBarNotification s = (StatusBarNotification) p.args[0];
                H.post(new Runnable() { @Override public void run() { try { put(s); } catch (Throwable t) { Hook.log(t); } } });
            }
        }, gone = new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if (!(p.args[0] instanceof StatusBarNotification)) return;
                final String k = ((StatusBarNotification) p.args[0]).getKey();
                H.post(new Runnable() { @Override public void run() { drop(k); } });
            }
        };
        String base = "com.android.systemui.statusbar.";
        XC_MethodHook on = new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) { ear = p.thisObject; H.postDelayed(seed, 6000); }
        };
        // Los avisos nuevos llegan a la clase de Xiaomi, no a la de Android
        for (String n : new String[]{"notification.MiuiNotificationListener", "NotificationListener"}) try {
            Class<?> k = XposedHelpers.findClass(base + n, cl);
            XposedBridge.hookAllMethods(k, "onNotificationPosted", post);
            XposedBridge.hookAllMethods(k, "onNotificationRemoved", gone);
            XposedBridge.hookAllMethods(k, "onListenerConnected", on);
        } catch (Throwable t) { Hook.log(t); }
        Class<?> f = XposedHelpers.findClass(base + "phone.FocusedNotifPromptController", cl);
        XposedBridge.hookAllMethods(f, "setView", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) { tip = p.thisObject; }
        });
        XposedBridge.hookAllMethods(f, "topActivityMayChanged", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                final String t = String.valueOf(p.args[0]);
                H.post(new Runnable() { @Override public void run() { if (!t.equals(top)) { top = t; fire(); } } });
            }
        });
        // El reloj pequeno de Xiaomi junto a la hora repetiria lo mismo que la isla
        final Thread[] in = new Thread[1];
        XposedBridge.hookAllMethods(f, "update", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) { tip = p.thisObject; in[0] = Island.works() ? Thread.currentThread() : null; }
            @Override protected void afterHookedMethod(MethodHookParam p) { in[0] = null; }
        });
        // Mientras decide que pintar ve la lista vacia; el resto del tiempo la lista es la de siempre
        XposedBridge.hookAllMethods(f, "getBeanMap", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) { if (in[0] == Thread.currentThread()) p.setResult(new java.util.HashMap<Object, Object>()); }
        });
    }

    private static Object ear, tip;
    /** Lo que ya estaba en marcha antes de que la isla existiera. */
    private static final Runnable seed = new Runnable() { @Override public void run() {
        try { for (StatusBarNotification s : (StatusBarNotification[]) XposedHelpers.callMethod(ear, "getActiveNotifications")) put(s); } catch (Throwable t) { Hook.log(t); }
    } };
    /** Que Xiaomi vuelva a mirar si le toca pintar su reloj pequeno. */
    static void retip() { try { if (tip != null) XposedHelpers.callMethod(tip, "update", false); } catch (Throwable t) { Hook.log(t); } }

    /** Dentro de la app Reloj: el cronometro no saca aviso, asi que se lo cuenta a la isla. */
    static void clock(ClassLoader cl) {
        XC_MethodHook h = new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                final Object o = p.thisObject;
                H.removeCallbacksAndMessages(null);
                H.postDelayed(new Runnable() { @Override public void run() {
                    try {
                        Context c = (Context) XposedHelpers.callMethod(o, "getActivity");
                        if (c == null) return;
                        boolean run = (Boolean) XposedHelpers.callMethod(o, "isRunning");
                        c.sendBroadcast(new Intent(CRONO).setPackage("com.android.systemui").putExtra("run", run)
                                .putExtra("base", (Long) XposedHelpers.callMethod(o, "getBaseTime")).putExtra("sum", (Long) XposedHelpers.callMethod(o, "getElapsedTime")));
                    } catch (Throwable t) { Hook.log(t); }
                } }, 250);
            }
        };
        Class<?> k = XposedHelpers.findClass("com.android.deskclock.stopwatch.StopwatchFragment", cl);
        for (String m : new String[]{"setRunningState", "resetTimer", "pauseTimer", "onResume"}) XposedBridge.hookAllMethods(k, m, h);
    }

    static void start(Context x, Runnable r) {
        cx = x; changed = r;
        try { listen(); } catch (Throwable t) { Hook.log(t); }
        try { torch(); } catch (Throwable t) { Hook.log(t); }
        try { mic(); } catch (Throwable t) { Hook.log(t); }
        try { tossing(); } catch (Throwable t) { Hook.log(t); }
        try { tests(); } catch (Throwable t) { Hook.log(t); }
    }
    private static void fire() { if (changed != null) changed.run(); }
    private static void drop(final String k) {
        final Act a = ALL.get(k);
        if (a == null) return;
        if (a.kind != PROG) { ALL.remove(k); fire(); return; }
        // al reanudar, el navegador quita su aviso y lo pone otra vez: se espera un momento para que la isla no se cierre y se abra
        H.postDelayed(new Runnable() { @Override public void run() { if (ALL.get(k) == a) { ALL.remove(k); fire(); } } }, 700);
    }

    // ---- avisos ----
    private static void put(StatusBarNotification s) {
        if (tossed(s) && (s.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) == 0) {
            long from = toss; toss = 0;
            try { XposedHelpers.callMethod(ear, "cancelNotification", s.getKey()); } catch (Throwable t) { Hook.log(t); }
            shred(from, 0);
            return;
        }
        Act a = read(s);
        Act old = ALL.get(s.getKey());
        if (a == null && old != null && old.kind == PROG) a = still(s, old);
        if (a == null) { drop(s.getKey()); return; }
        ALL.put(a.key, a);
        if (a.icon == null) a.icon = old != null && old.icon != null ? old.icon : app(a.pkg);
        fire();
    }
    /** Descarga en pausa o a punto de seguir: el aviso ya no trae avance, pero se conserva para poder reanudarla desde la isla. */
    private static Act still(StatusBarNotification s, Act old) {
        Notification n = s.getNotification();
        boolean wait = (n.flags & Notification.FLAG_ONGOING_EVENT) != 0 && n.extras.getBoolean("android.progressIndeterminate"), stop = false;
        if (n.actions != null) for (Notification.Action q : n.actions) stop |= Island.kind(String.valueOf(q.title)) == 2;
        if (!wait && !stop) return null;
        Act a = new Act(PROG, old.key);
        a.pkg = old.pkg; a.icon = old.icon; a.part = old.part; a.title = str(n.extras, "android.title"); a.text = str(n.extras, "android.text"); a.open = n.contentIntent;
        if (n.actions != null) for (Notification.Action q : n.actions) if (a.does.size() < 3) add(a, q, false);
        if (stop) { a.still = old.still != 0 ? old.still : SystemClock.uptimeMillis(); H.postDelayed(end, 30100); }
        return a;
    }
    private static String str(Bundle e, String k) { CharSequence c = e.getCharSequence(k); return c == null ? "" : c.toString(); }

    private static Act read(StatusBarNotification s) {
        Notification n = s.getNotification();
        Bundle e = n.extras;
        if (e == null || cx == null) return null;
        boolean fixed = (n.flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE)) != 0;
        if (!fixed || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0 || e.containsKey("android.mediaSession")) return null;
        String pkg = s.getPackageName(), cat = String.valueOf(n.category), scene = "", name = "";
        int mode = 0; long when = 0, sys = 0, total = 0;
        String js = e.getString("miui.focus.param");
        if (js != null) try {
            JSONObject o = new JSONObject(js);
            scene = o.optString("scene"); name = o.optString("ticker");
            mode = o.optInt("timerType"); when = o.optLong("timerWhen"); sys = o.optLong("timerSystemCurrent"); total = o.optLong("timerTotal");
        } catch (Throwable t) { Hook.log(t); }
        if (mode == 0 && e.getBoolean("android.showChronometer")) { mode = e.getBoolean("android.chronometerCountDown") ? -1 : 1; when = n.when; }
        int max = e.getInt("android.progressMax"), at = e.getInt("android.progress");

        int kind;
        if (cat.equals(Notification.CATEGORY_CALL)) { if (mode == 0 || n.fullScreenIntent != null && !e.getBoolean("android.showChronometer")) return null; kind = CALL; }
        else if (scene.equals("timer") || mode < 0) kind = TIMER;
        else if (scene.equals("recorder") || pkg.contains("soundrecorder")) { if (mode == 0) return null; kind = REC; }
        else if (pkg.contains("screenrecorder")) { kind = SCREEN; if (mode == 0) { Act o = ALL.get(s.getKey()); mode = 1; when = o != null ? o.when : s.getPostTime(); } }
        else if (cat.equals(Notification.CATEGORY_NAVIGATION)) kind = NAV;
        else if (max > 0 && at >= 0 && !e.getBoolean("android.progressIndeterminate")) { if (at >= max) return null; kind = PROG; }
        else if (mode != 0) kind = OTHER;
        else return null;

        Act a = new Act(kind, s.getKey());
        a.pkg = pkg; a.mode = mode; a.when = when; a.sys = sys; a.total = total;
        a.title = str(e, "android.title"); a.text = str(e, "android.text");
        if (kind == TIMER && scene.equals("timer")) { a.title = mode == -2 ? "En pausa" : "Temporizador"; a.text = ""; }
        if (kind == REC) { a.title = mode == 2 ? "En pausa" : "Grabando audio"; a.text = ""; }
        if (kind == SCREEN) { // el aviso de Xiaomi no trae boton: se le da la orden a su grabador, que guarda el video como siempre
            a.title = "Grabando pantalla"; a.text = "";
            if (pkg.equals("com.miui.screenrecorder")) { a.names.add("Detener"); a.pics.add(null); a.does.add(PendingIntent.getService(cx, 7, halt(), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
                a.names.add("Cancelar"); a.pics.add(null); a.does.add(PendingIntent.getBroadcast(cx, 8, new Intent(TOSS).setPackage("com.android.systemui"), PendingIntent.FLAG_IMMUTABLE)); }
        }
        if (kind == PROG) a.part = at / (float) max;
        if (kind == NAV) { // Maps: titulo = distancia al giro (vacio si no hay giro cerca), texto = calle, subtexto = "9 min · 2.3 km · Llegada: 4:01"
            String sub = str(e, "android.subText"), far = a.title.replaceAll("[\\u00A0\\u202F\\u2009]", " ").trim();
            boolean none = far.isEmpty() || far.matches("0 ?(m|km|ft|mi)"); // parado manda "0 m"
            a.hint = sub.split(" · ")[0]; a.near = none || far.length() > 9 ? "" : far;
            a.title = none ? a.text : a.text.isEmpty() ? far : far + " · " + a.text;
            a.text = sub;
            if (a.title.isEmpty()) return null;
        }
        a.open = n.contentIntent;
        try { if ((kind == NAV || kind == OTHER || kind == CALL) && n.getLargeIcon() != null) a.icon = bmp(n.getLargeIcon().loadDrawable(cx), 128, 0); } catch (Throwable t) { Hook.log(t); }

        Bundle b = e.getBundle("miui.focus.actions");
        if (b != null) {
            b.setClassLoader(Notification.class.getClassLoader());
            for (int i = 1; i <= 2; i++) add(a, (Notification.Action) b.getParcelable("miui.focus.action_" + i), true);
        }
        if (a.does.isEmpty() && n.actions != null) for (Notification.Action q : n.actions) if (a.does.size() < 3) add(a, q, false);
        if (kind == CALL) { // como en el iPhone: solo colgar y contestar, si se reconocen
            boolean ok = false;
            for (String s1 : a.names) ok |= Island.kind(s1) == 3;
            if (ok) for (int i = a.names.size() - 1; i >= 0; i--) { int w = Island.kind(a.names.get(i)); if (w != 3 && w != 5) { a.names.remove(i); a.pics.remove(i); a.does.remove(i); } }
        }
        return a;
    }
    private static void add(Act a, Notification.Action q, boolean pic) {
        if (q == null || q.actionIntent == null || q.getRemoteInputs() != null) return;
        Bitmap b = null;
        try { Icon i = q.getIcon(); if (pic && i != null) b = bmp(i.loadDrawable(cx), 112, 0); } catch (Throwable t) { Hook.log(t); }
        if (b == null && (q.title == null || q.title.length() == 0)) return;
        android.util.Log.i("NyHaanIsla", "boton " + a.kind + " " + q.title);
        a.does.add(q.actionIntent); a.pics.add(b); a.names.add(q.title == null ? "" : q.title.toString());
    }
    private static Bitmap bmp(Drawable d, int z, int in) {
        if (d == null) return null;
        Bitmap b = Bitmap.createBitmap(z, z, Bitmap.Config.ARGB_8888);
        d.setBounds(in, in, z - in, z - in); d.draw(new Canvas(b));
        return b;
    }
    static Bitmap app(String pkg) { try { return bmp(cx.getPackageManager().getApplicationIcon(pkg), 128, 0); } catch (Throwable t) { return null; } }
    private static String label(String pkg) { try { return cx.getPackageManager().getApplicationLabel(cx.getPackageManager().getApplicationInfo(pkg, 0)).toString(); } catch (Throwable t) { return ""; } }

    // ---- descartar la grabacion de pantalla: se para como siempre y luego se borra ese video y ningun otro ----
    private static final String TOSS = "com.esteban.nyhaanos.DESCARTAR";
    private static long toss; // cuando empezo la grabacion que hay que tirar; 0 = ninguna
    private static Intent halt() { return new Intent("miui.intent.screenrecorder.RECORDER_SERVICE").setPackage("com.miui.screenrecorder").putExtra("stop_screenrecorder", true); }
    private static final Runnable keepIt = new Runnable() { @Override public void run() { toss = 0; } };
    static boolean tossed(StatusBarNotification s) { return toss != 0 && s != null && s.getPackageName().equals("com.miui.screenrecorder") && (s.getNotification().flags & Notification.FLAG_ONGOING_EVENT) == 0; }
    private static void tossing() {
        cx.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context c, Intent n) {
            try {
                for (Act a : ALL.values()) if (a.kind == SCREEN && a.pkg.equals("com.miui.screenrecorder")) toss = a.when;
                if (toss == 0) return;
                H.removeCallbacks(keepIt); H.postDelayed(keepIt, 20000);
                cx.startService(halt());
            } catch (Throwable t) { toss = 0; Hook.log(t); }
        } }, new IntentFilter(TOSS), Context.RECEIVER_NOT_EXPORTED);
    }
    /** El nombre lleva la hora de inicio (Screenrecorder-2026-12-24-15-35-17-286.mp4): solo vale el que empezo con esta grabacion. */
    private static void shred(final long from, final int n) {
        LUZ.execute(new Runnable() { @Override public void run() {
            android.net.Uri all = android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, it = null; String name = "";
            try (android.database.Cursor c = cx.getContentResolver().query(all, new String[]{"_id", "_display_name"}, "_display_name LIKE 'Screenrecorder-%'", null, "_id DESC")) {
                java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd-HH-mm-ss-SSS", java.util.Locale.US);
                for (int i = 0; c != null && i < 5 && c.moveToNext(); i++) {
                    java.util.Date d = f.parse(c.getString(1).replace("Screenrecorder-", ""), new java.text.ParsePosition(0));
                    if (d == null || d.getTime() < from - 4000 || d.getTime() > from + 2000) continue;
                    if (it != null) { android.util.Log.i("NyHaanIsla", "descartar: hay dos que encajan, no borro nada"); return; }
                    it = android.content.ContentUris.withAppendedId(all, c.getLong(0)); name = c.getString(1);
                }
                if (it != null) { android.util.Log.i("NyHaanIsla", "descartado " + name + " = " + cx.getContentResolver().delete(it, null, null)); return; }
            } catch (Throwable t) { Hook.log(t); return; }
            if (n < 6) H.postDelayed(new Runnable() { @Override public void run() { shred(from, n + 1); } }, 500);
            else android.util.Log.i("NyHaanIsla", "descartar: no encontre el video");
        } });
    }

    // ---- avisos cortos ----
    static void say(String key, String title, String text, long ms) {
        info = new Act(INFO, key); info.title = title; info.text = text;
        infoUntil = SystemClock.uptimeMillis() + ms;
        H.removeCallbacks(end); H.postDelayed(end, ms + 30);
        fire();
    }
    private static final Runnable end = new Runnable() { @Override public void run() { fire(); } };
    static Act info() { return SystemClock.uptimeMillis() < infoUntil ? info : null; }

    private static int ringer = -1, dnd = -1;
    private static void listen() {
        final AudioManager am = cx.getSystemService(AudioManager.class);
        final NotificationManager nm = cx.getSystemService(NotificationManager.class);
        ringer = am.getRingerMode(); dnd = nm.getCurrentInterruptionFilter();
        IntentFilter i = new IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION);
        i.addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED);
        i.addAction("android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED");
        cx.registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent n) {
                try {
                    String a = String.valueOf(n.getAction());
                    if (a.startsWith("android.bluetooth")) {
                        if (n.getIntExtra("android.bluetooth.profile.extra.STATE", 0) == 2) head((BluetoothDevice) n.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE), 0);
                        return;
                    }
                    int r = am.getRingerMode(), d = nm.getCurrentInterruptionFilter();
                    if (d != dnd) { dnd = d; say("luna", "No molestar", d == NotificationManager.INTERRUPTION_FILTER_ALL ? "Desactivado" : "Activado", 2600); }
                    else if (r != ringer) say(r == AudioManager.RINGER_MODE_NORMAL ? "campana" : "muda", r == AudioManager.RINGER_MODE_NORMAL ? "Sonido" : r == AudioManager.RINGER_MODE_VIBRATE ? "Vibrar" : "Silencio", "", 2600);
                    ringer = r;
                } catch (Throwable t) { Hook.log(t); }
            }
        }, i);
        cx.registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent n) {
                boolean run = n.getBooleanExtra("run", false);
                long base = n.getLongExtra("base", 0), sum = n.getLongExtra("sum", 0), now = System.currentTimeMillis();
                if (!run && sum <= 0 || run && (base <= 0 || base > now)) { drop("crono"); return; }
                Act a = new Act(WATCH, "crono");
                a.pkg = "com.android.deskclock"; a.title = run ? "Cronómetro" : "En pausa"; a.mode = run ? 1 : 2; a.when = run ? base : now - sum; a.sys = now;
                ALL.put(a.key, a); fire();
            }
        }, new IntentFilter(CRONO), Context.RECEIVER_EXPORTED);
    }
    private static void head(final BluetoothDevice d, final int n) {
        if (d == null) return;
        String name = null; int b = -1;
        try { name = d.getAlias(); if (name == null) name = d.getName(); b = (Integer) XposedHelpers.callMethod(d, "getBatteryLevel"); } catch (Throwable t) { Hook.log(t); }
        if (n == 0 || b >= 0) say("cascos", name == null ? "Audífonos" : name, b >= 0 ? b + " %" : "", n == 0 ? 4500 : 3000);
        if (n < 2 && b < 0) H.postDelayed(new Runnable() { @Override public void run() { head(d, n + 1); } }, 1800);
    }

    // ---- pruebas: solo desde el cable (permiso DUMP) -> am broadcast -a com.esteban.nyhaanos.PRUEBA --es que llamada ----
    private static void tests() {
        cx.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context c, Intent n) { try { test(String.valueOf(n.getStringExtra("que"))); } catch (Throwable t) { Hook.log(t); } } },
                new IntentFilter("com.esteban.nyhaanos.PRUEBA"), "android.permission.DUMP", null, Context.RECEIVER_EXPORTED);
    }
    private static void test(String q) {
        NotificationManager nm = cx.getSystemService(NotificationManager.class);
        if (q.equals("fin")) { nm.cancel("prueba", 77); nm.deleteNotificationChannel("nyprueba"); drop("pant"); drop("mic"); return; }
        if (q.equals("cascos")) { say("cascos", "AirPods Pro", "85 %", 4500); return; }
        if (q.equals("pila")) { say("pila", "Batería baja", "20 %", 4000); return; }
        long now = System.currentTimeMillis();
        if (q.equals("pantalla")) { Act a = new Act(SCREEN, "pant"); a.title = "Grabando pantalla"; a.mode = 1; a.when = now - 65000; ALL.put(a.key, a); fire(); return; }
        if (q.equals("nota")) { Act a = new Act(REC, "mic"); a.pkg = "com.whatsapp"; a.title = "Grabando audio"; a.text = label(a.pkg); a.mode = 1; a.when = now - 7000; ALL.put(a.key, a); fire(); return; }
        nm.createNotificationChannel(new android.app.NotificationChannel("nyprueba", "Prueba", NotificationManager.IMPORTANCE_LOW));
        PendingIntent pi = PendingIntent.getBroadcast(cx, 0, new Intent("com.esteban.nyhaanos.NADA").setPackage("com.android.systemui"), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(cx, "nyprueba").setSmallIcon(android.R.drawable.ic_menu_info_details).setOngoing(true).setContentIntent(pi);
        if (q.equals("llamada")) b.setCategory(Notification.CATEGORY_CALL).setContentTitle("Mamá").setContentText("Llamada en curso").setUsesChronometer(true).setWhen(now - 83000).setShowWhen(true)
                .addAction(new Notification.Action.Builder((Icon) null, "Altavoz", pi).build()).addAction(new Notification.Action.Builder((Icon) null, "Colgar", pi).build());
        else if (q.equals("mapa")) b.setCategory(Notification.CATEGORY_NAVIGATION).setContentTitle("200 m").setSubText("9 min · 2.3 km · Llegada: 4:01 p. m.").setContentText("Gira a la derecha en Av. Bolívar").setLargeIcon(Icon.createWithBitmap(bmp(cx.getDrawable(android.R.drawable.ic_menu_directions), 128, 0)));
        else b.setContentTitle("foto.zip").setContentText("Descargando").setProgress(100, 45, false);
        nm.notify("prueba", 77, b.build());
    }

    // ---- linterna ----
    private static String cam;
    private static void torch() {
        cx.getSystemService(CameraManager.class).registerTorchCallback(new CameraManager.TorchCallback() {
            @Override public void onTorchModeChanged(String id, boolean on) {
                if (on) {
                    cam = id; lit = true;
                    power = Math.max(10, Math.min(100, android.provider.Settings.Secure.getInt(cx.getContentResolver(), "nyhaan_luz", 100)));
                    shine();
                    Act a = new Act(TORCH, "luz"); a.title = "Linterna"; ALL.put(a.key, a); fire();
                } else if (cam == null || id.equals(cam)) { lit = false; shine(); if (Island.shows("luz")) fire(); else drop("luz"); }
            }
            @Override public void onTorchModeUnavailable(String id) { if (id.equals(cam) && lit) { lit = false; shine(); drop("luz"); } } // la camara pidio el flash
        }, H);
    }
    static void torch(boolean on) { try { cx.getSystemService(CameraManager.class).setTorchMode(cam, on); } catch (Throwable t) { Hook.log(t); } }
    // Intensidad: la camara solo ofrece un nivel, pero el controlador del flash acepta de 0 a 500 mA. El 100 % son 200 mA, lo mismo que pone Xiaomi: asi no se calienta de mas.
    // Xiaomi no toca switch_2 al apagar: hay que ponerlo a 0 aqui o la luz se queda encendida.
    static volatile boolean lit;
    static volatile int power = 100;
    private static final java.util.concurrent.ExecutorService LUZ = java.util.concurrent.Executors.newSingleThreadExecutor();
    static void power(int p) {
        p = Math.max(10, Math.min(100, Math.round(p / 10f) * 10));
        if (p == power) return;
        power = p; if (lit) shine();
    }
    static void keep() { try { android.provider.Settings.Secure.putInt(cx.getContentResolver(), "nyhaan_luz", power); } catch (Throwable t) { Hook.log(t); } }
    private static void shine() {
        LUZ.execute(new Runnable() { @Override public void run() {
            try {
                boolean on; int p;
                do {
                    on = lit; p = power;
                    put("switch_2", 0);
                    if (on) { put("torch_0", p * 2); put("torch_1", p * 2); put("switch_2", 1); }
                } while (on != lit || on && p != power); // cambio mientras tanto
                android.util.Log.i("NyHaanIsla", on ? "luz " + p + " %" : "luz apagada");
            } catch (Throwable t) { Hook.log(t); }
        } });
    }
    private static void put(String led, int n) throws Exception {
        try (java.io.FileOutputStream o = new java.io.FileOutputStream("/sys/class/leds/led:" + led + "/brightness")) { o.write(String.valueOf(n).getBytes()); }
    }

    // ---- microfono: notas de voz de WhatsApp, Telegram... ----
    private static long micFrom;
    private static String micPkg = "";
    private static void mic() {
        cx.getSystemService(AudioManager.class).registerAudioRecordingCallback(new AudioManager.AudioRecordingCallback() {
            @Override public void onRecordingConfigChanged(List<AudioRecordingConfiguration> l) { try { heard(l); } catch (Throwable t) { Hook.log(t); } }
        }, H);
    }
    private static final HashSet<String> DEAF = new HashSet<>(java.util.Arrays.asList("android", "com.android.systemui", "com.google.android.googlequicksearchbox", "com.google.android.tts",
            "com.miui.voiceassist", "com.xiaomi.aicr", "com.android.soundrecorder", "com.miui.screenrecorder", "com.google.android.as", "com.android.camera"));
    private static void heard(List<AudioRecordingConfiguration> l) {
        String who = null;
        for (AudioRecordingConfiguration c : l) {
            int s = c.getClientAudioSource();
            String p = "";
            try { p = String.valueOf(XposedHelpers.callMethod(c, "getClientPackageName")); } catch (Throwable t) { Hook.log(t); }
            if (DEAF.contains(p) || c.isClientSilenced()) continue;
            if (s == MediaRecorder.AudioSource.MIC || s == MediaRecorder.AudioSource.DEFAULT || s == MediaRecorder.AudioSource.UNPROCESSED || s == MediaRecorder.AudioSource.VOICE_PERFORMANCE) { who = p; break; }
        }
        H.removeCallbacks(begin);
        if (who == null) { micFrom = 0; drop("mic"); return; }
        if (micFrom == 0 || !who.equals(micPkg)) { micFrom = System.currentTimeMillis(); micPkg = who; }
        if (!ALL.containsKey("mic")) H.postDelayed(begin, 450);
    }
    private static final Runnable begin = new Runnable() { @Override public void run() {
        if (micFrom == 0) return;
        Act a = new Act(REC, "mic");
        a.pkg = micPkg; a.mode = 1; a.when = micFrom; a.title = "Grabando audio"; a.text = label(micPkg); a.icon = app(micPkg);
        ALL.put(a.key, a); fire();
    } };
}
