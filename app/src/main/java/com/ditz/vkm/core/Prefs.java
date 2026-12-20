package com.ditz.vkm.core;

import android.content.Context;
import android.content.SharedPreferences;

/** Lightweight preference store. */
public final class Prefs {
    private static final String NAME = "vkm";

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static String theme(Context c) {
        return sp(c).getString("theme", "dark");
    }

    public static void setTheme(Context c, String value) {
        sp(c).edit().putString("theme", value).apply();
    }

    public static int refreshMs(Context c) {
        int v = sp(c).getInt("refresh_ms", 1500);
        return Math.max(500, Math.min(10000, v));
    }

    public static void setRefreshMs(Context c, int ms) {
        sp(c).edit().putInt("refresh_ms", Math.max(500, Math.min(10000, ms))).apply();
    }

    public static String activeProfile(Context c) {
        return sp(c).getString("active_profile", "None");
    }

    public static void setActiveProfile(Context c, String name) {
        sp(c).edit().putString("active_profile", name == null ? "None" : name).apply();
    }
}
