package com.ditz.vkm.core;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Profiles, originals snapshots, backups and reset-to-defaults. */
public final class Profiles {
    private static Profiles instance;
    private final File profilesFile;
    private final File originalsFile;
    private final File backupDir;

    private Profiles(Context ctx) {
        this(ctx.getApplicationContext().getFilesDir());
    }

    Profiles(File dir) {
        profilesFile = new File(dir, "profiles.json");
        originalsFile = new File(dir, "originals.json");
        backupDir = new File(dir, "backups");
        if (!backupDir.exists()) {
            backupDir.mkdirs();
        }
    }

    public static synchronized void init(Context ctx) {
        instance = new Profiles(ctx);
    }

    /** Test hook: use an isolated temporary directory. */
    static synchronized void initForTest(File dir) {
        instance = new Profiles(dir);
    }

    static synchronized void resetForTest() {
        instance = null;
    }

    public static Profiles get() {
        return instance;
    }

    /** Called by SafeConfig after the first successful write to a path. */
    public static void rememberOriginal(String path, String oldValue) {
        Profiles p = instance;
        if (p == null || oldValue == null) {
            return;
        }
        synchronized (p) {
            Map<String, String> map = p.originals();
            if (!map.containsKey(path)) {
                map.put(path, oldValue);
                writeText(p.originalsFile, ProfileCodec.encodeMap(map));
            }
        }
    }

    public synchronized List<ProfileCodec.Profile> all() {
        return ProfileCodec.decodeProfiles(readFile(profilesFile));
    }

    public synchronized void save(ProfileCodec.Profile profile) {
        List<ProfileCodec.Profile> list = all();
        list.removeIf(p -> p.name.equals(profile.name));
        list.add(profile);
        writeText(profilesFile, ProfileCodec.encodeProfiles(list));
    }

    public synchronized void delete(String name) {
        List<ProfileCodec.Profile> list = all();
        list.removeIf(p -> p.name.equals(name));
        writeText(profilesFile, ProfileCodec.encodeProfiles(list));
    }

    public synchronized LinkedHashMap<String, String> originals() {
        return ProfileCodec.decodeMap(readFile(originalsFile));
    }

    public synchronized String resetDefaults() {
        return applyMap("Reset defaults", originals());
    }

    public synchronized String applyProfile(ProfileCodec.Profile profile) {
        return applyMap("Profile " + profile.name, profile.values);
    }

    private String applyMap(String label, Map<String, String> values) {
        int ok = 0;
        int fail = 0;
        for (Map.Entry<String, String> e : values.entrySet()) {
            if (!Sysfs.writablePath(e.getKey())) {
                fail++;
                continue;
            }
            SafeConfig.Outcome o = SafeConfig.apply(label, e.getKey(), e.getValue(), ValueCheck::validateSafeValue);
            if (o.ok) {
                ok++;
            } else {
                fail++;
            }
        }
        return label + ": " + ok + " applied, " + fail + " failed";
    }

    public synchronized String backupNow() {
        LinkedHashMap<String, String> snapshot = new LinkedHashMap<>();
        for (String path : originals().keySet()) {
            String v = Sysfs.read(path);
            if (v != null) {
                snapshot.put(path, v);
            }
        }
        JSONObject root = new JSONObject();
        try {
            root.put("time", System.currentTimeMillis());
            JSONObject encoded = new JSONObject(ProfileCodec.encodeProfiles(all()));
            root.put("profiles", encoded.optJSONArray("profiles"));
            root.put("values", new JSONObject(snapshot));
            root.put("originals", new JSONObject(originals()));
        } catch (Exception ignored) {
        }
        String name = "vkm-backup-" + System.currentTimeMillis() + ".json";
        File f = new File(backupDir, name);
        writeText(f, root.toString());
        return f.getAbsolutePath();
    }

    public synchronized List<String> backups() {
        List<String> names = new ArrayList<>();
        String[] arr = backupDir.list();
        if (arr != null) {
            for (String n : arr) {
                if (n.endsWith(".json")) {
                    names.add(n);
                }
            }
        }
        java.util.Collections.sort(names);
        return names;
    }

    public synchronized String restoreBackup(String name) {
        File f = new File(backupDir, name);
        String text = readFile(f);
        if (text == null) {
            return "Backup not readable";
        }
        try {
            JSONObject root = new JSONObject(text);
            JSONObject values = root.optJSONObject("values");
            JSONObject originals = root.optJSONObject("originals");
            if (originals != null) {
                LinkedHashMap<String, String> map = new LinkedHashMap<>();
                java.util.Iterator<String> it = originals.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    map.put(k, originals.optString(k));
                }
                writeText(originalsFile, ProfileCodec.encodeMap(map));
            }
            if (values == null) {
                return "Backup has no values";
            }
            LinkedHashMap<String, String> map = new LinkedHashMap<>();
            java.util.Iterator<String> it = values.keys();
            while (it.hasNext()) {
                String k = it.next();
                map.put(k, values.optString(k));
            }
            return applyMap("Restore " + name, map);
        } catch (Exception e) {
            return "Backup parse failed";
        }
    }

    public File backupDir() {
        return backupDir;
    }

    private static void writeText(File f, String text) {
        try (FileOutputStream out = new FileOutputStream(f, false)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private static String readFile(File f) {
        if (f == null || !f.exists()) {
            return null;
        }
        try {
            byte[] data = java.nio.file.Files.readAllBytes(f.toPath());
            return new String(data, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }
}
