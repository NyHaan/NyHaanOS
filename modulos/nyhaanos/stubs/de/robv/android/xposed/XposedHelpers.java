package de.robv.android.xposed;

/** Compile-only stub. */
public final class XposedHelpers {
    public static Class<?> findClass(String className, ClassLoader classLoader) { return null; }
    public static XC_MethodHook.Unhook findAndHookMethod(String className, ClassLoader classLoader, String methodName, Object... parameterTypesAndCallback) { return null; }
    public static XC_MethodHook.Unhook findAndHookMethod(Class<?> clazz, String methodName, Object... parameterTypesAndCallback) { return null; }
    public static Object getObjectField(Object obj, String fieldName) { return null; }
    public static Object setAdditionalInstanceField(Object obj, String key, Object value) { return null; }
    public static Object getAdditionalInstanceField(Object obj, String key) { return null; }
    public static Object removeAdditionalInstanceField(Object obj, String key) { return null; }
    public static Object callMethod(Object o, String n, Object... a) { return null; }
    public static int getIntField(Object o, String f) { return 0; }
    public static void setIntField(Object o, String f, int v) { }
    public static void setBooleanField(Object o, String f, boolean v) { }
}
