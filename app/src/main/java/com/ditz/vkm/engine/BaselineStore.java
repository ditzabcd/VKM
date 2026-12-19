package com.ditz.vkm.engine;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;

/** Persists the value a node had before VKM last changed it. */
public final class BaselineStore implements ApplyEngine.Backup {

    private static final String PREFS = "vkm_baseline";
    private static BaselineStore instance;

    private final SharedPreferences prefs;

    private BaselineStore(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized BaselineStore get(Context context) {
        if (instance == null) {
            instance = new BaselineStore(context);
        }
        return instance;
    }

    @Override
    public String get(String path) {
        return prefs.getString(path, null);
    }

    @Override
    public void put(String path, String value) {
        prefs.edit().putString(path, value).apply();
    }

    public Map<String, String> all() {
        Map<String, String> copy = new HashMap<>();
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            if (entry.getValue() instanceof String) {
                copy.put(entry.getKey(), (String) entry.getValue());
            }
        }
        return copy;
    }

    public void clear() {
        prefs.edit().clear().apply();
    }
}
