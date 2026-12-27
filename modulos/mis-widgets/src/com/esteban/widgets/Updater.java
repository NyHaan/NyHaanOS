package com.esteban.widgets;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.RemoteViews;

/** Renders and pushes the widgets; schedules a light 5-minute refresh. */
final class Updater {
    private Updater() {}

    static final String ACTION_TICK = "com.esteban.widgets.TICK";
    static final int ACTIVITY = 0, USAGE = 1, SMALL = 2;

    static void updateAll(Context ctx) {
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        int[] act = m.getAppWidgetIds(new ComponentName(ctx, ActivityWidget.class));
        int[] use = m.getAppWidgetIds(new ComponentName(ctx, UsageWidget.class));
        int[] sml = m.getAppWidgetIds(new ComponentName(ctx, StepsWidget.class));
        if (act.length + sml.length > 0) {
            Data.Steps s = Data.steps(ctx);
            for (int id : act) push(ctx, m, id, ACTIVITY, s, null);
            for (int id : sml) push(ctx, m, id, SMALL, s, null);
        }
        if (use.length > 0) {
            Data.Usage u = Data.usage(ctx);
            for (int id : use) push(ctx, m, id, USAGE, null, u);
        }
        schedule(ctx, act.length + use.length + sml.length > 0);
    }

    static void update(Context ctx, int[] ids, boolean activity) {
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        Data.Steps s = activity ? Data.steps(ctx) : null;
        Data.Usage u = activity ? null : Data.usage(ctx);
        for (int id : ids) push(ctx, m, id, activity ? ACTIVITY : USAGE, s, u);
        schedule(ctx, true);
    }

    static void updateSmall(Context ctx, int[] ids) {
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        Data.Steps s = Data.steps(ctx);
        for (int id : ids) push(ctx, m, id, SMALL, s, null);
        schedule(ctx, true);
    }

    private static void push(Context ctx, AppWidgetManager m, int id, int kind, Data.Steps s, Data.Usage u) {
        try {
            float dp = ctx.getResources().getDisplayMetrics().density;
            Bundle o = m.getAppWidgetOptions(id);
            int wdp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
            int hdp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            if (wdp <= 0) wdp = kind == SMALL ? 160 : 340;
            if (hdp <= 0) hdp = 160;
            int w = Math.round(wdp * dp), h = Math.round(hdp * dp);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget);
            if (kind == USAGE) rv.setImageViewBitmap(R.id.img, Render.usage(ctx, w, h, dp, u));
            else if (kind == SMALL) rv.setImageViewBitmap(R.id.img, Render.stepsSmall(ctx, w, h, dp, s));
            else rv.setImageViewBitmap(R.id.img, Render.activity(ctx, w, h, dp, s));
            Intent open = kind == USAGE ? usageIntent(ctx, u) : launch(ctx, "com.mi.health");
            if (open != null) {
                open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                rv.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(ctx, 10 + kind, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            }
            m.updateAppWidget(id, rv);
        } catch (Throwable ignored) {
        }
    }

    private static Intent launch(Context ctx, String pkg) {
        return ctx.getPackageManager().getLaunchIntentForPackage(pkg);
    }

    private static Intent usageIntent(Context ctx, Data.Usage u) {
        if (u != null && !u.ok) return new Intent(ctx, ConfigActivity.class);
        Intent i = new Intent();
        i.setClassName("com.xiaomi.misettings", "com.xiaomi.misettings.usagestats.UsageStatsMainActivity");
        if (i.resolveActivity(ctx.getPackageManager()) != null) return i;
        return new Intent(ctx, ConfigActivity.class);
    }

    static void schedule(Context ctx, boolean on) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        Intent i = new Intent(ctx, Tick.class).setAction(ACTION_TICK);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (on) {
            // Non-wakeup: refreshes only while the phone is awake, so it costs almost no battery.
            am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 5 * 60000L,
                    5 * 60000L, pi);
        }
    }
}
