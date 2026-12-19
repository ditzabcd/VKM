package com.ditz.vkm.profiles;

import com.ditz.vkm.sysfs.NodeSpec;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** A named set of validated kernel node values. Pure Java, JSON serialisable. */
public final class Profile {

    public static final int VERSION = 1;
    public static final int MAX_VALUES = 128;

    public String name;
    public String source = "user";
    public final LinkedHashMap<String, String> values = new LinkedHashMap<>();
    public long updatedAt = System.currentTimeMillis();

    public Profile(String name) {
        this.name = name;
    }

    public JSONObject toJson() {
        JSONObject root = new JSONObject();
        try {
            root.put("version", VERSION);
            root.put("name", name);
            root.put("source", source);
            root.put("updatedAt", updatedAt);
            JSONObject map = new JSONObject();
            for (Map.Entry<String, String> entry : values.entrySet()) {
                map.put(entry.getKey(), entry.getValue());
            }
            root.put("values", map);
        } catch (JSONException ignored) {
            // Keys and values are sanitised before they reach this point.
        }
        return root;
    }

    public static Profile fromJson(JSONObject root) throws JSONException {
        String name = root.optString("name", "").trim();
        String error = validateName(name);
        if (error != null) {
            throw new JSONException(error);
        }
        Profile profile = new Profile(name);
        profile.source = root.optString("source", "user");
        profile.updatedAt = root.optLong("updatedAt", System.currentTimeMillis());
        JSONObject map = root.optJSONObject("values");
        if (map == null) {
            throw new JSONException("profile has no values object");
        }
        if (map.length() > MAX_VALUES) {
            throw new JSONException("profile has too many values");
        }
        Iterator<String> keys = map.keys();
        while (keys.hasNext()) {
            String path = keys.next();
            String value = map.optString(path, "");
            if (!NodeSpec.isSafePath(path)) {
                throw new JSONException("rejected node path: " + path);
            }
            if (!NodeSpec.isSafeValue(value)) {
                throw new JSONException("rejected value for " + path);
            }
            profile.values.put(path, value);
        }
        return profile;
    }

    /** @return null when the name is acceptable. */
    public static String validateName(String candidate) {
        if (candidate == null) {
            return "name is required";
        }
        String name = candidate.trim();
        if (name.length() < 1 || name.length() > 48) {
            return "name must be 1-48 characters";
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c < 0x20 || c == '/' || c == '\\') {
                return "name contains invalid characters";
            }
        }
        return null;
    }

    public String summary() {
        return name + " · " + values.size() + " values";
    }
}
