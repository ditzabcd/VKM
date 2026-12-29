package com.ditz.vkm.core;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ProfileCodec {
    public static final class Profile {
        public String name;
        public final LinkedHashMap<String, String> values = new LinkedHashMap<>();

        public Profile(String name) { this.name = name; }
    }

    private ProfileCodec() { }

    public static String encodeProfiles(List<Profile> profiles) {
        try {
            if (profiles == null || profiles.size() > 100) {
                throw new IllegalArgumentException("Too many profiles");
            }
            JSONArray arr = new JSONArray();
            Set<String> names = new HashSet<>();
            for (Profile p : profiles) {
                validateName(p.name);
                validateValues(p.values);
                if (!names.add(p.name)) {
                    throw new IllegalArgumentException("Duplicate profile name");
                }
                arr.put(new JSONObject().put("name", p.name).put("values", new JSONObject(p.values)));
            }
            return new JSONObject().put("profiles", arr).toString();
        } catch (Exception e) {
            throw new IllegalArgumentException("Cannot encode profiles", e);
        }
    }

    public static List<Profile> decodeProfiles(String json) {
        List<Profile> out = new ArrayList<>();
        if (json == null) {
            return out;
        }
        try {
            JSONObject root = object(json);
            JSONArray arr = root.getJSONArray("profiles");
            if (arr.length() > 100) {
                throw new IllegalArgumentException("Too many profiles");
            }
            Set<String> names = new HashSet<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Object name = o.get("name");
                if (!(name instanceof String)) {
                    throw new IllegalArgumentException("Profile name must be text");
                }
                validateName((String) name);
                if (!names.add((String) name)) {
                    throw new IllegalArgumentException("Duplicate profile name");
                }
                Profile p = new Profile((String) name);
                p.values.putAll(decodeMap(o.getJSONObject("values").toString()));
                out.add(p);
            }
            return out;
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid profiles; saved data left unchanged", e);
        }
    }

    public static String encodeMap(Map<String, String> map) {
        validateValues(map);
        return new JSONObject(map).toString();
    }

    public static LinkedHashMap<String, String> decodeMap(String json) {
        LinkedHashMap<String, String> out = new LinkedHashMap<>();
        if (json == null) {
            return out;
        }
        try {
            JSONObject o = object(json);
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                Object value = o.get(k);
                if (!(value instanceof String)) {
                    throw new IllegalArgumentException("Configuration value must be text");
                }
                out.put(k, (String) value);
            }
            validateValues(out);
            return out;
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid configuration map", e);
        }
    }

    static JSONObject object(String json) {
        try {
            if (json == null || json.length() > 1024 * 1024) {
                throw new IllegalArgumentException("JSON missing or too large");
            }
            JSONTokener tokener = new JSONTokener(json);
            Object value = tokener.nextValue();
            if (!(value instanceof JSONObject) || tokener.nextClean() != 0) {
                throw new IllegalArgumentException("Expected one JSON object");
            }
            return (JSONObject) value;
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid JSON object", e);
        }
    }

    static void validateName(String name) {
        if (name == null || name.isEmpty() || name.length() > 48 || !name.equals(name.trim())
                || name.contains("..") || name.matches(".*[\\p{Cntrl}/\\\\].*")) {
            throw new IllegalArgumentException("Invalid profile name");
        }
    }

    static void validateValues(Map<String, String> values) {
        if (values == null || values.size() > 256) {
            throw new IllegalArgumentException("Too many configuration values");
        }
        for (Map.Entry<String, String> e : values.entrySet()) {
            if (!Sysfs.writablePath(e.getKey()) || e.getKey().length() > 256 || !ValueCheck.safeValue(e.getValue())) {
                throw new IllegalArgumentException("Unsafe configuration path or value");
            }
        }
    }
}
