package com.esteban.qrwifi;

import android.util.Log;
import android.util.Size;

import java.io.FileOutputStream;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Lector QR de Ajustes > Wi-Fi (MiuiQrCamera). En este modelo ("ingres") el tamano
 * automatico (2400x1080) llega deformado al lector y no lee ningun codigo. Se fuerza un tamano fijo,
 * igual que Xiaomi hace para otros modelos.
 *
 * Propiedades (se leen cada vez que se abre el lector, sin reiniciar nada):
 *   persist.qrfix.w / persist.qrfix.h : tamano forzado (por defecto 1440x1080, 4:3 como el sensor; w=0 = no forzar)
 *   persist.qrfix.dump = 1            : guarda un fotograma en /data/data/com.android.settings/cache/qr_frame.pgm
 */
public class Hook implements IXposedHookLoadPackage {
    private static final String TAG = "QrFix";
    private static boolean sHooked = false;
    private static volatile boolean sDumped = false;
    private static volatile int sFrames = 0;

    private static int prop(String key, int def) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            return (Integer) sp.getMethod("getInt", String.class, int.class).invoke(null, key, def);
        } catch (Throwable t) {
            return def;
        }
    }

    private static void log(String s) {
        Log.i(TAG, s);
        XposedBridge.log(TAG + ": " + s);
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) throws Throwable {
        if (!"com.android.settings".equals(lp.packageName) || sHooked) return;
        final Class<?> cam;
        try {
            cam = XposedHelpers.findClass("com.android.settings.wifi.qrcode.MiuiQrCamera", lp.classLoader);
        } catch (Throwable t) {
            log("no se encontro MiuiQrCamera: " + t);
            return;
        }
        sHooked = true;

        try {
            XposedHelpers.findAndHookMethod(cam, "getBestPreviewSize", android.hardware.Camera.Parameters.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        Object orig = p.getResult();
                        int w = prop("persist.qrfix.w", 1440);
                        int h = prop("persist.qrfix.h", 1080);
                        sDumped = false;
                        sFrames = 0;
                        if (w > 0 && h > 0) {
                            p.setResult(new Size(w, h));
                            log("preview original=" + orig + " -> forzado " + w + "x" + h);
                        } else {
                            log("preview original=" + orig + " (sin forzar)");
                        }
                    } catch (Throwable t) {
                        log("error getBestPreviewSize: " + t);
                    }
                }
            });
        } catch (Throwable t) {
            log("no se pudo enganchar getBestPreviewSize: " + t);
        }

        // La vista previa (SurfaceView a pantalla completa) estira la imagen 4:3 y todo se ve
        // aplastado. Se agranda la SurfaceView a la proporcion real (recortando los lados, como
        // la camara normal); el FrameLayout padre la centra y recorta (clipChildren).
        try {
            XposedHelpers.findAndHookMethod(cam, "setTransformationMatrix", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        if (prop("persist.qrfix.fit", 1) != 1) return;
                        final Size ps = (Size) XposedHelpers.getObjectField(p.thisObject, "mPreviewSize");
                        Object cb = XposedHelpers.getObjectField(p.thisObject, "mScannerCallback");
                        final android.view.View sv = (android.view.View) XposedHelpers.getObjectField(cb, "mSurfaceView");
                        if (ps == null || sv == null) return;
                        sv.post(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    android.view.View parent = (android.view.View) sv.getParent();
                                    int W = parent.getWidth(), H = parent.getHeight();
                                    if (W <= 0 || H <= 0) return;
                                    int pw = Math.max(ps.getWidth(), ps.getHeight());
                                    int ph = Math.min(ps.getWidth(), ps.getHeight());
                                    boolean portrait = H >= W;
                                    double a = portrait ? (double) ph / pw : (double) pw / ph; // ancho/alto del contenido
                                    int nw, nh;
                                    if ((double) W / H < a) { nh = H; nw = (int) Math.round(H * a); }
                                    else { nw = W; nh = (int) Math.round(W / a); }
                                    android.view.ViewGroup.LayoutParams lp = sv.getLayoutParams();
                                    if (lp.width != nw || lp.height != nh) {
                                        lp.width = nw;
                                        lp.height = nh;
                                        sv.setLayoutParams(lp);
                                        log("vista ajustada a " + nw + "x" + nh + " (pantalla " + W + "x" + H + ")");
                                    }
                                } catch (Throwable t) {
                                    log("error ajuste vista: " + t);
                                }
                            }
                        });
                    } catch (Throwable t) {
                        log("error setTransformationMatrix: " + t);
                    }
                }
            });
        } catch (Throwable t) {
            log("no se pudo enganchar setTransformationMatrix: " + t);
        }

        try {
            XposedHelpers.findAndHookMethod(cam, "decode", byte[].class, int.class, int.class, int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        byte[] data = (byte[]) p.args[0];
                        int w = (Integer) p.args[1];
                        int h = (Integer) p.args[2];
                        int n = ++sFrames;
                        if (n == 1 || n % 100 == 0) {
                            log("frame #" + n + " " + w + "x" + h + " bytes=" + (data == null ? -1 : data.length) + " esperado=" + (w * h * 3 / 2));
                        }
                        if (!sDumped && n == 30 && data != null && prop("persist.qrfix.dump", 0) == 1) {
                            sDumped = true;
                            FileOutputStream fo = new FileOutputStream("/data/data/com.android.settings/cache/qr_frame.pgm");
                            fo.write(("P5\n" + w + " " + h + "\n255\n").getBytes());
                            fo.write(data, 0, Math.min(data.length, w * h));
                            fo.close();
                            log("fotograma guardado");
                        }
                    } catch (Throwable t) {
                        log("error dump: " + t);
                    }
                }

                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.getResult() != null) log("QR leido en el fotograma #" + sFrames);
                }
            });
        } catch (Throwable t) {
            log("no se pudo enganchar decode: " + t);
        }
        log("ganchos listos");
    }
}
