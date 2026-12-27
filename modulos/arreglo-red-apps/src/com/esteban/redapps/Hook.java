package com.esteban.redapps;

import android.content.Context;
import android.util.Log;

import java.lang.reflect.Field;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * El Cronet del APEX Tethering (libcronet.114.0.5735.84) cierra un descriptor que no es suyo y
 * tumba la app (fdsan / udp_socket_posix). En Pinterest y X lo usa el SDK de anuncios de Google,
 * que pide HttpEngineNativeProvider sin mirar isEnabled(). Se le da el motor Java que ya trae la app.
 */
public class Hook implements IXposedHookLoadPackage {
    private static final String TAG = "RedApps";
    private static final String IMPL = "org.chromium.net.impl.";

    private static Context contexto(Object prov) throws Exception {
        for (Class<?> c = prov.getClass(); c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Context.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    return (Context) f.get(prov);
                }
            }
        }
        return null;
    }

    @Override
    public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lp) {
        final String app = lp.packageName;
        if (!"com.pinterest".equals(app) && !"com.twitter.android".equals(app)) return;
        try {
            final Class<?> malo = XposedHelpers.findClass(IMPL + "HttpEngineNativeProvider", lp.classLoader);
            final Class<?> java = XposedHelpers.findClass(IMPL + "JavaCronetProvider", lp.classLoader);
            XposedHelpers.findAndHookMethod(malo, "isEnabled", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    p.setResult(Boolean.FALSE);
                }
            });
            XposedHelpers.findAndHookMethod(malo, "createBuilder", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        Object otro = java.getConstructor(Context.class).newInstance(contexto(p.thisObject));
                        p.setResult(java.getMethod("createBuilder").invoke(otro));
                        Log.i(TAG, app + ": anuncios pasados al motor Java");
                    } catch (Throwable t) {
                        Log.w(TAG, app + ": no se pudo desviar", t);
                    }
                }
            });
            Log.i(TAG, app + ": ganchos puestos");
        } catch (Throwable t) {
            Log.w(TAG, app + ": sin arreglo: " + t);
        }
        // Solo vigila: avisa si alguien llega al Cronet antiguo por otro camino.
        try {
            Class<?> b = XposedHelpers.findClass("android.net.http.HttpEngine$Builder", lp.classLoader);
            XposedHelpers.findAndHookMethod(b, "build", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    Log.w(TAG, app + ": OJO, usa HttpEngine", new Throwable());
                }
            });
        } catch (Throwable t) {
            Log.w(TAG, app + ": vigilancia no puesta: " + t);
        }
    }
}
