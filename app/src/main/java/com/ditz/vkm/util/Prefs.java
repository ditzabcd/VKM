package com.ditz.vkm.util;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** Small preferences layer; no database for a handful of keys. */
public final class Prefs {

    private static final String FILE = "vkm";
    private static final String KEY_INTERVAL = "refresh_interval_ms";
    private static final String KEY_HISTORY = "command_history";
    private static final String HISTORY_SEPARATOR = "\u0001";
    private static final int HISTORY_LIMIT = 60;

    private Prefs() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static long intervalMs(Context context) {
        return prefs(context).getLong(KEY_INTERVAL, 2000L);
    }

    public static void setIntervalMs(Context context, long value) {
        long clamped = Math.max(1000L, Math.min(10000L, value));
        prefs(context).edit().putLong(KEY_INTERVAL, clamped).apply();
    }

    public static List<String> history(Context context) {
        String raw = prefs(context).getString(KEY_HISTORY, "");
        List<String> entries = new ArrayList<>();
        if (raw == null || raw.isEmpty()) {
            return entries;
        }
        for (String line : raw.split(HISTORY_SEPARATOR)) {
            if (!line.isEmpty()) {
                entries.add(line);
            }
        }
        return entries;
    }

    public static void addHistory(Context context, String entry) {
        if (entry == null || entry.isEmpty()) {
            return;
        }
        List<String> entries = history(context);
        entries.add(0, entry);
        while (entries.size() > HISTORY_LIMIT) {
            entries.remove(entries.size() - 1);
        }
        prefs(context).edit()
                .putString(KEY_HISTORY, String.join(HISTORY_SEPARATOR, entries))
                .apply();
    }

    public static void clearHistory(Context context) {
        prefs(context).edit().remove(KEY_HISTORY).apply();
    }
}
