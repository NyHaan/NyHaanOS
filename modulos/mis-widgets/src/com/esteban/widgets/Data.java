package com.esteban.widgets;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads steps (MIUI system step counter, same source as Mi Health) and screen time. */
final class Data {
    private Data() {}

    static final Uri STEPS = Uri.parse("content://com.miui.providers.steps/item");

    static long midnight() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    static final class Steps {
        int total;
        final int[] hourly = new int[24];
        long activeMs;      // time spent walking
        int activeHours;    // hours with at least 250 steps
        boolean ok;
    }

    static Steps steps(Context ctx) {
        Steps s = new Steps();
        long mid = midnight();
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(STEPS, new String[]{"_begin_time", "_end_time", "_steps"},
                    "_begin_time>=?", new String[]{String.valueOf(mid)}, null);
            if (c == null) return s;
            s.ok = true;
            Calendar cal = Calendar.getInstance();
            while (c.moveToNext()) {
                long b = c.getLong(0);
                if (b < mid) continue; // provider may ignore the selection
                long e = c.getLong(1);
                int st = c.getInt(2);
                s.total += st;
                if (e > b && e - b < 3600000L) s.activeMs += e - b;
                cal.setTimeInMillis(b);
                s.hourly[cal.get(Calendar.HOUR_OF_DAY)] += st;
            }
            for (int h : s.hourly) if (h >= 250) s.activeHours++;
        } catch (Throwable t) {
            s.ok = false;
        } finally {
            if (c != null) c.close();
        }
        return s;
    }

    static final class AppTime {
        String pkg;
        long ms;
    }

    static final class Usage {
        long total;
        List<AppTime> top = new ArrayList<>();
        boolean ok;
    }

    private static final Set<String> IGNORE = new HashSet<>();
    static {
        IGNORE.add("com.miui.home");
        IGNORE.add("com.android.systemui");
        IGNORE.add("com.esteban.widgets");
        IGNORE.add("com.miui.aod");
        IGNORE.add("com.android.permissioncontroller");
    }

    static Usage usage(Context ctx) {
        Usage u = new Usage();
        try {
            UsageStatsManager usm = ctx.getSystemService(UsageStatsManager.class);
            long now = System.currentTimeMillis();
            UsageEvents ev = usm.queryEvents(midnight(), now);
            if (ev == null) return u;
            Map<String, Long> acc = new HashMap<>();
            // Several apps can be visible at once (floating windows), like MIUI counts them.
            // An app is visible while any of its activities is resumed; going to the home screen
            // or turning the screen off ends every open session.
            Map<String, Set<String>> open = new HashMap<>();
            Map<String, Long> since = new HashMap<>();
            UsageEvents.Event e = new UsageEvents.Event();
            boolean any = false;
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                any = true;
                int type = e.getEventType();
                long t = e.getTimeStamp();
                String p = e.getPackageName();
                String cls = e.getClassName() == null ? "" : e.getClassName();
                if (type == UsageEvents.Event.ACTIVITY_RESUMED) {
                    if ("com.miui.home".equals(p)) closeAll(acc, open, since, t);
                    Set<String> s = open.get(p);
                    if (s == null) { s = new HashSet<>(); open.put(p, s); }
                    if (s.isEmpty()) since.put(p, t);
                    s.add(cls);
                } else if (type == UsageEvents.Event.ACTIVITY_PAUSED || type == 23 /* STOPPED */) {
                    Set<String> s = open.get(p);
                    if (s != null && s.remove(cls) && s.isEmpty()) {
                        Long st = since.remove(p);
                        if (st != null) add(acc, p, t - st);
                    }
                } else if (type == 16 /* SCREEN_NON_INTERACTIVE */ || type == 26 /* DEVICE_SHUTDOWN */) {
                    closeAll(acc, open, since, t);
                }
            }
            closeAll(acc, open, since, now);
            u.ok = any;
            List<AppTime> list = new ArrayList<>();
            for (Map.Entry<String, Long> en : acc.entrySet()) {
                if (IGNORE.contains(en.getKey()) || en.getValue() < 60000) continue;
                AppTime a = new AppTime();
                a.pkg = en.getKey();
                a.ms = en.getValue();
                list.add(a);
                u.total += a.ms;
            }
            Collections.sort(list, (x, y) -> Long.compare(y.ms, x.ms));
            u.top = list;
        } catch (Throwable t) {
            u.ok = false;
        }
        return u;
    }

    private static void closeAll(Map<String, Long> acc, Map<String, Set<String>> open, Map<String, Long> since, long t) {
        for (Map.Entry<String, Long> en : since.entrySet()) add(acc, en.getKey(), t - en.getValue());
        since.clear();
        open.clear();
    }

    private static void add(Map<String, Long> m, String p, long d) {
        if (d <= 0 || d > 8L * 3600000L) return; // ignore bogus gaps
        Long v = m.get(p);
        m.put(p, (v == null ? 0 : v) + d);
    }
}
