package de.robv.android.xposed;

/** Compile-only stub. */
public final class XposedBridge {
    public static void log(String text) {}
    public static void log(Throwable t) {}
    public static XC_MethodHook.Unhook hookMethod(java.lang.reflect.Member m, XC_MethodHook c) { return null; }
    public static java.util.Set hookAllConstructors(Class<?> c, XC_MethodHook h) { return null; }
    public static java.util.Set hookAllMethods(Class<?> c, String n, XC_MethodHook h) { return null; }
}
