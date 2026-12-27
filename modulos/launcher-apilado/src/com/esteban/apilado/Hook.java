package com.esteban.apilado;

import android.graphics.Bitmap;
import android.graphics.Rect;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Makes the Xiaomi launcher 6.01 (built for Android 15) behave on HyperOS 2 / Android 14.
 *  1. RemoteAnimationTarget arrays can contain nulls here -> drop them before wrap().
 *  2. On Android 14 apps don't draw behind the navigation bar, so task snapshots carry an empty
 *     strip at the bottom that the launcher shows as a translucent frame under each card.
 *     persist.apilado.mode: 0 = off, 1 = force center clip, 2 = crop the strip off the snapshot (default).
 */
public class Hook implements IXposedHookLoadPackage {
    private static final String TAG = "ArregloApilado: ";
    private static int logged = 0;

    private static int mode() {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method get = sp.getMethod("getInt", String.class, int.class);
            return (Integer) get.invoke(null, "persist.apilado.mode", 0);
        } catch (Throwable t) {
            return 0;
        }
    }

    /** persist.apilado.shadow: 0 = no card shadows (default; they render as a grey box on Android 14), 1 = keep. */
    private static boolean keepShadow() {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method get = sp.getMethod("getInt", String.class, int.class);
            return (Integer) get.invoke(null, "persist.apilado.shadow", 0) == 1;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * persist.apilado.sh = bit mask of shadow pieces to switch off:
     * 1 TaskView.setMiuiShadow, 2 TaskView.setBorderShadow, 4 TaskView.isSupportShadow, 8 StackStyle.isSupportShadow.
     */
    private static boolean off(int bit) {
        int v = 16;
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method get = sp.getMethod("getInt", String.class, int.class);
            v = (Integer) get.invoke(null, "persist.apilado.sh", 16);
        } catch (Throwable ignored) {}
        return (v & bit) != 0;
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.miui.home".equals(lpparam.packageName)) return;
        final ClassLoader cl = lpparam.classLoader;

        // 1) null-safe wrap()
        try {
            final Class<?> rat = XposedHelpers.findClass("android.view.RemoteAnimationTarget", cl);
            final Class<?> arr = Array.newInstance(rat, 0).getClass();
            XposedHelpers.findAndHookMethod("com.android.systemui.shared.recents.system.RemoteAnimationTargetCompat",
                    cl, "wrap", arr, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            Object in = param.args[0];
                            if (in == null) { param.args[0] = Array.newInstance(rat, 0); return; }
                            int n = Array.getLength(in), ok = 0;
                            for (int i = 0; i < n; i++) if (Array.get(in, i) != null) ok++;
                            if (ok == n) return;
                            Object out = Array.newInstance(rat, ok);
                            int j = 0;
                            for (int i = 0; i < n; i++) { Object o = Array.get(in, i); if (o != null) Array.set(out, j++, o); }
                            param.args[0] = out;
                        }
                    });
            XposedBridge.log(TAG + "hook wrap OK");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "hook wrap failed: " + t);
        }

        // 2) thumbnails without the empty navigation-bar strip
        try {
            final Class<?> tvt = XposedHelpers.findClass("com.miui.home.recents.views.TaskViewThumbnail", cl);
            final Class<?> info = XposedHelpers.findClass("com.android.systemui.shared.recents.model.TaskThumbnailInfo", cl);
            final Class<?> split = XposedHelpers.findClass("com.android.wm.shell.util.StagedSplitBounds", cl);
            final Field fInsets = info.getDeclaredField("insets");
            final Field fScale = info.getDeclaredField("scale");
            fInsets.setAccessible(true);
            fScale.setAccessible(true);

            XposedHelpers.findAndHookMethod(tvt, "setThumbnail", Bitmap.class, info, split, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Bitmap b = (Bitmap) param.args[0];
                        Object ti = param.args[1];
                        if (b == null || ti == null) return;
                        Rect in = (Rect) fInsets.get(ti);
                        float sc = fScale.getFloat(ti);
                        if (logged < 12) {
                            logged++;
                            XposedBridge.log(TAG + "thumb " + b.getWidth() + "x" + b.getHeight() + " cfg=" + b.getConfig()
                                    + " insets=" + in + " scale=" + sc + " mode=" + mode());
                        }
                        int m = mode();
                        if ((m == 3 || m == 4) && in != null) {
                            Object copy = info.newInstance();
                            Method cf = info.getDeclaredMethod("copyFrom", info);
                            cf.setAccessible(true);
                            cf.invoke(copy, ti);
                            Rect r2 = new Rect(in);
                            r2.bottom = 0;
                            if (m == 4) r2.top = 0;
                            fInsets.set(copy, r2);
                            param.args[1] = copy;
                            return;
                        }
                        if (m != 2 || in == null || in.bottom <= 0) return;
                        if (sc <= 0f) sc = 1f;
                        int cut = Math.round(in.bottom * sc);
                        int h = b.getHeight() - cut;
                        if (cut <= 0 || h <= b.getHeight() / 2) return;
                        Bitmap src = b;
                        if (src.getConfig() == Bitmap.Config.HARDWARE) src = src.copy(Bitmap.Config.ARGB_8888, false);
                        if (src == null) return;
                        Bitmap out = Bitmap.createBitmap(src, 0, 0, src.getWidth(), h);
                        param.args[0] = out;
                        Object copy = info.newInstance();
                        Method cf = info.getDeclaredMethod("copyFrom", info);
                        cf.setAccessible(true);
                        cf.invoke(copy, ti);
                        Rect r2 = new Rect(in);
                        r2.bottom = 0;
                        fInsets.set(copy, r2);
                        param.args[1] = copy;
                    } catch (Throwable t) {
                        if (logged < 20) { logged++; XposedBridge.log(TAG + "crop failed: " + t); }
                    }
                }
            });

            XposedHelpers.findAndHookMethod(tvt, "useCenterClipForThumbnail", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (mode() == 1) param.setResult(Boolean.TRUE);
                }
            });
            XposedBridge.log(TAG + "hook thumbnail OK");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "hook thumbnail failed: " + t);
        }

        // 3) stacked style card shadows -> off (grey translucent frame under the cards on Android 14)
        try {
            XposedHelpers.findAndHookMethod("com.miui.home.recents.TaskStackViewLayoutStyleStack", cl,
                    "isSupportShadow", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            if (off(8)) param.setResult(Boolean.FALSE);
                        }
                    });
            // The card itself (TaskView) also applies a MIUI shadow whose outline is the whole view
            final Class<?> tv = XposedHelpers.findClass("com.miui.home.recents.views.TaskView", cl);
            final Field fThumb = tv.getDeclaredField("mThumbnailView");
            fThumb.setAccessible(true);
            final Field fDrawRect = XposedHelpers.findClass("com.miui.home.recents.views.TaskViewThumbnail", cl)
                    .getDeclaredField("mThumbnailDrawingRect");
            fDrawRect.setAccessible(true);
            final android.view.ViewOutlineProvider fitted = new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(android.view.View view, android.graphics.Outline outline) {
                    int w = view.getWidth(), h = view.getHeight();
                    int bottom = h;
                    try {
                        android.view.View th = (android.view.View) fThumb.get(view);
                        android.graphics.RectF r = th == null ? null : (android.graphics.RectF) fDrawRect.get(th);
                        if (r != null && !r.isEmpty()) {
                            int b = Math.round(th.getTop() + r.bottom);
                            if (b > h / 2 && b < h) bottom = b;
                        }
                    } catch (Throwable ignored) {}
                    float radius = 20f * view.getResources().getDisplayMetrics().density;
                    outline.setRoundRect(0, 0, w, bottom, radius);
                }
            };
            int n1 = XposedBridge.hookAllMethods(tv, "setMiuiShadow", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (off(1)) param.setResult(null);
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        android.view.View v = (android.view.View) param.thisObject;
                        if (off(16)) v.setOutlineProvider(null);
                        else if (off(32) && v.getOutlineProvider() != null) v.setOutlineProvider(fitted);
                    } catch (Throwable ignored) {}
                }
            }).size();
            int n2 = XposedBridge.hookAllMethods(tv, "setBorderShadow", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (off(2)) param.setResult(null);
                }
            }).size();
            int n3 = XposedBridge.hookAllMethods(tv, "isSupportShadow", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (off(4)) param.setResult(Boolean.FALSE);
                }
            }).size();
            XposedBridge.log(TAG + "hook shadow OK " + n1 + "/" + n2 + "/" + n3);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "hook shadow failed: " + t);
        }
    }
}
