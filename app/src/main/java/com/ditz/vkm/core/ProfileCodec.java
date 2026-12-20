package com.ditz.vkm.core;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** JSON codec for profiles, backups and exported configuration maps. */
public final class ProfileCodec {
    public static final class Profile {
        public String name;
        public final LinkedHashMap<String, String> values = new LinkedHashMap<>();

        public Profile(String name) {
            this.name = name;
        }
    }

    private ProfileCodec() {
    }

    public static String encodeProfiles(List<Profile> profiles) {
        JSONObject root = new JSONObject();
        JSONArray arr = new JSONArray();
        try {
            for (Profile p : profiles) {
                JSONObject o = new JSONObject();
                o.put("name", p.name);
                o.put("values", new JSONObject(p.values));
                arr.put(o);
            }
            root.put("profiles", arr);
        } catch (Exception ignored) {
        }
        return root.toString();
    }

    public static List<Profile> decodeProfiles(String json) {
        List<Profile> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) {
            return out;
        }
        try {
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.optJSONArray("profiles");
            if (arr == null) {
                return out;
            }
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Profile p = new Profile(o.optString("name", "Profile"));
                JSONObject vals = o.optJSONObject("values");
                if (vals != null) {
                    Iterator<String> it = vals.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        p.values.put(k, vals.optString(k));
                    }
                }
                out.add(p);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static String encodeMap(Map<String, String> map) {
        return new JSONObject(map).toString();
    }

    public static LinkedHashMap<String, String> decodeMap(String json) {
        LinkedHashMap<String, String> out = new LinkedHashMap<>();
        if (json == null) {
            return out;
        }
        try {
            JSONObject o = new JSONObject(json);
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                out.put(k, o.optString(k));
            }
        } catch (Exception ignored) {
        }
        return out;
    }
}
