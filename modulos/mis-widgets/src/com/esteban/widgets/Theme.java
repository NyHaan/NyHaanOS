package com.esteban.widgets;

import android.content.Context;
import android.content.SharedPreferences;

/** Colours and user settings. */
final class Theme {
    private Theme() {}

    static final int BG = 0xFF161616;
    static final int LABEL = 0xFF8E8E93;
    static final int TRACK_ALPHA = 0x38;

    static final String[] NAMES = {"Naranja", "Verde", "Morado"};
    // Orange sampled from the user's MIUI Notes "Tareas" widget (#FFBB00), then green and purple.
    static final int[] ACCENTS = {0xFFFFBB00, 0xFF30D158, 0xFFBF5AF2};

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("w", Context.MODE_PRIVATE);
    }

    static int accentIndex(Context c) {
        int i = prefs(c).getInt("accent", 0);
        return (i < 0 || i >= ACCENTS.length) ? 0 : i;
    }

    static int accent(Context c) {
        return ACCENTS[accentIndex(c)];
    }

    // ---- Per-element colours (chosen in the app with colour circles)
    static final String[] PAL_NAMES = {"Rojo", "Naranja", "Naranja Tareas", "Amarillo", "Verde", "Azul", "Morado", "Blanco"};
    static final int[] PALETTE = {0xFFFF453A, 0xFFFF8C1A, 0xFFFFBB00, 0xFFFFE11A, 0xFF30D158, 0xFF0A84FF, 0xFFBF5AF2, 0xFFFFFFFF};

    static final String K_STEPS = "c_steps", K_TOTAL = "c_total";
    static final String[] K_APP = {"c_app0", "c_app1", "c_app2", "c_app3"};
    // Default ladder for the most used apps: red, orange, yellow, green
    static final int[] APP_DEFAULTS = {0xFFFF453A, 0xFFFF8C1A, 0xFFFFE11A, 0xFF30D158};

    static int color(Context c, String key, int def) {
        return prefs(c).getInt(key, def);
    }

    static void setColor(Context c, String key, int color) {
        prefs(c).edit().putInt(key, color).apply();
    }

    /** Steps widgets (number + rings). Keeps the colour picked before per-element colours existed. */
    static int stepsColor(Context c) {
        return color(c, K_STEPS, accent(c));
    }

    /** Big total time on the usage widget. */
    static int totalColor(Context c) {
        return color(c, K_TOTAL, 0xFFFFBB00);
    }

    /** Colour of the app in position i (0 = most used). */
    static int appColor(Context c, int i) {
        return color(c, K_APP[i], APP_DEFAULTS[i]);
    }

    static int stepGoal(Context c) {
        return prefs(c).getInt("goal", 10000);
    }

    /** Mix colour with white (f = 0..1). */
    static int lighten(int color, float f) {
        int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
        r = (int) (r + (255 - r) * f);
        g = (int) (g + (255 - g) * f);
        b = (int) (b + (255 - b) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Mix colour with black (f = 0..1). */
    static int darken(int color, float f) {
        int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
        r = (int) (r * (1 - f));
        g = (int) (g * (1 - f));
        b = (int) (b * (1 - f));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }
}
