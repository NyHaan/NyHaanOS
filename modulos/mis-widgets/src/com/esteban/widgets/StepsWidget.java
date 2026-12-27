package com.esteban.widgets;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** Small 2x2 steps widget in the style of Mi Health's, with the accent colour. */
public class StepsWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context ctx, AppWidgetManager m, int[] ids) {
        Updater.updateSmall(ctx, ids);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager m, int id, Bundle o) {
        Updater.updateSmall(ctx, new int[]{id});
    }

    @Override
    public void onDisabled(Context ctx) {
        Updater.updateAll(ctx);
    }
}
