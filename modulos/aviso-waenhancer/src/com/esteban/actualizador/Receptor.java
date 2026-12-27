package com.esteban.actualizador;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Notificaciones del actualizador de WaEnhancer.
 * NUEVA   (la manda el script root): muestra "WaEnhancer X disponible - toca para instalar".
 * INSTALAR (al tocar la notificacion): deja la orden en files/instalar; el script root instala.
 * HECHO   (la manda el script root): muestra el resultado.
 */
public class Receptor extends BroadcastReceiver {
    static final String CANAL = "actualizaciones";
    static final int ID = 1;

    @Override
    public void onReceive(Context ctx, Intent in) {
        String a = in.getAction();
        if (a == null) return;
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm.getNotificationChannel(CANAL) == null) {
            nm.createNotificationChannel(new NotificationChannel(CANAL, "Actualizaciones de WaEnhancer", NotificationManager.IMPORTANCE_HIGH));
        }
        if (a.endsWith(".NUEVA")) {
            String v = in.getStringExtra("v");
            Intent t = new Intent(ctx, Receptor.class).setAction("com.esteban.actualizador.INSTALAR");
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 1, t, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n = new Notification.Builder(ctx, CANAL)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("WaEnhancer " + (v == null ? "" : v) + " disponible")
                    .setContentText("Toca para instalar. WhatsApp se reiniciará.")
                    .setContentIntent(pi)
                    .addAction(new Notification.Action.Builder(null, "Instalar", pi).build())
                    .setAutoCancel(true)
                    .build();
            nm.notify(ID, n);
        } else if (a.endsWith(".INSTALAR")) {
            try {
                File f = new File(ctx.getFilesDir(), "instalar");
                FileOutputStream fo = new FileOutputStream(f);
                fo.write('1');
                fo.close();
                f.setReadable(true, false);
            } catch (Throwable ignored) {
            }
            Notification n = new Notification.Builder(ctx, CANAL)
                    .setSmallIcon(android.R.drawable.stat_sys_download)
                    .setContentTitle("Instalando WaEnhancer…")
                    .setOngoing(true)
                    .setProgress(0, 0, true)
                    .build();
            nm.notify(ID, n);
        } else if (a.endsWith(".HECHO")) {
            String m = in.getStringExtra("m");
            Notification n = new Notification.Builder(ctx, CANAL)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle(m == null ? "WaEnhancer actualizado" : m)
                    .setAutoCancel(true)
                    .setTimeoutAfter(30L * 60 * 1000)
                    .build();
            nm.notify(ID, n);
        }
    }
}
