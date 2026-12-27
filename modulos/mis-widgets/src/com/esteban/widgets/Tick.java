package com.esteban.widgets;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Periodic refresh, and re-scheduling after boot / app update. */
public class Tick extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        final PendingResult r = goAsync();
        final Context app = ctx.getApplicationContext();
        new Thread(() -> {
            try {
                Updater.updateAll(app);
            } catch (Throwable ignored) {
            } finally {
                r.finish();
            }
        }).start();
    }
}
