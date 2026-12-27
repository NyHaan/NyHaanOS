package com.esteban.widgets;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

public class UsageWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context ctx, AppWidgetManager m, int[] ids) {
        Updater.update(ctx, ids, false);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager m, int id, Bundle o) {
        Updater.update(ctx, new int[]{id}, false);
    }

    @Override
    public void onDisabled(Context ctx) {
        Updater.updateAll(ctx);
    }
}
