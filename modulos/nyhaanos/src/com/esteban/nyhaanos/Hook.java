package com.esteban.nyhaanos;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.io.InputStream;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Cambia el logo y la version de Ajustes > Mi dispositivo. Solo es visual: no toca la version real del sistema. */
public class Hook implements IXposedHookLoadPackage {
    static final String VERSION = "1.0", AUTOR = "NyHaan";
    static final String MODELO_ROM = "POCO F4 GT", MODELO = "Redmi K50 Gaming";
    static final String CPU_ROM = "Snapdragon 8 Gen 1", CPU = "Snapdragon 8 Gen 1+"; // adorno: el chip es el 8 Gen 1
    private static final String CARD = "com.android.settings.device.MiuiVersionCard";
    private static final String ITEM = "com.android.settings.device.BaseDeviceCardItem";
    private static Bitmap logo;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if ("com.android.systemui".equals(lp.packageName) && lp.packageName.equals(lp.processName)) {
            // Otras apps cargadas dentro de SystemUI llegan con el mismo nombre: solo interesa la de verdad
            try { Class.forName("com.android.systemui.SystemUIApplication", false, lp.classLoader); } catch (Throwable t) { return; }
            Charge.hook(lp.classLoader);
            Island.hook(lp.classLoader);
            return;
        }
        if ("com.android.deskclock".equals(lp.packageName)) { try { Live.clock(lp.classLoader); } catch (Throwable t) { log(t); } return; }
        if (!"com.android.settings".equals(lp.packageName)) return;
        ClassLoader cl = lp.classLoader;
        hook(cl, CARD, "setLogoBlur", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) { try { logo(p.thisObject); } catch (Throwable t) { XposedBridge.log(t); } }
        });
        XC_MethodHook text = new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) { try { version(p.thisObject); } catch (Throwable t) { XposedBridge.log(t); } }
        };
        hook(cl, CARD, "refreshVersionName", text);
        hook(cl, CARD, "refreshBetaView", text, String.class);
        // "Todas las especificaciones" > Version del SO
        hook(cl, ITEM, "setValue", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                try {
                    String s = String.valueOf(p.args[0]);
                    if (!s.contains("xiaomi.eu") || s.startsWith("NyHaanOS")) return;
                    p.args[0] = "NyHaanOS " + VERSION + "\n" + s;
                    ((TextView) XposedHelpers.getObjectField(p.thisObject, "mValueView")).setMaxLines(4);
                } catch (Throwable t) { XposedBridge.log(t); }
            }
        }, CharSequence.class);
        // Nombre real del telefono en las fichas (solo lo que se ve; el modelo del sistema no cambia)
        XposedHelpers.findAndHookMethod(TextView.class, "setText", CharSequence.class, TextView.BufferType.class, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (p.args[0] == null) return;
                String s = p.args[0].toString(), n = s;
                if (s.equals(MODELO_ROM)) n = MODELO;
                else if (s.contains(CPU_ROM) && !s.contains(CPU)) n = s.replace(CPU_ROM, CPU);
                if (n == s) return;
                try {
                    View v = (View) p.thisObject;
                    String id = v.getId() == View.NO_ID ? "" : v.getResources().getResourceEntryName(v.getId());
                    if (id.startsWith("card_")) p.args[0] = n;
                } catch (Throwable t) { XposedBridge.log(t); }
            }
        });
    }

    private static void hook(ClassLoader cl, String c, String m, XC_MethodHook h, Class<?>... a) {
        try {
            Object[] x = new Object[a.length + 1];
            System.arraycopy(a, 0, x, 0, a.length);
            x[a.length] = h;
            XposedHelpers.findAndHookMethod(c, cl, m, x);
        } catch (Throwable t) { XposedBridge.log("NyHaanOS: no encontrado " + m); XposedBridge.log(t); }
    }

    private static int logged;
    static void log(Throwable t) {
        if (logged++ > 12) return; // sin inundar el registro
        XposedBridge.log("NyHaanOS: error");
        XposedBridge.log(t);
    }

    private static void logo(Object card) throws Exception {
        View v = (View) XposedHelpers.getObjectField(card, "mIconImageView");
        if (v == null) return;
        if (logo == null) {
            try (InputStream in = Hook.class.getClassLoader().getResourceAsStream("assets/logo.png")) { logo = BitmapFactory.decodeStream(in); }
        }
        if (logo == null) return;
        Resources r = v.getResources();
        int w = Math.round(r.getDisplayMetrics().widthPixels * 0.80f);
        ViewGroup.LayoutParams l = v.getLayoutParams();
        l.width = w;
        l.height = Math.round(w * (float) logo.getHeight() / logo.getWidth());
        v.setLayoutParams(l);
        v.setBackground(new BitmapDrawable(r, logo));
        v.setContentDescription("NyHaanOS");
    }

    private static void version(Object card) {
        TextView t = (TextView) XposedHelpers.getObjectField(card, "mVersionNameText");
        if (t == null) return;
        String s = String.valueOf(t.getText()).trim();
        if (s.startsWith("NyHaanOS")) return;
        t.setMaxLines(4);
        t.setText("NyHaanOS " + VERSION + "\nROM modificada por " + AUTOR + "\nHyperOS " + s.replace("\n", " "));
    }
}
