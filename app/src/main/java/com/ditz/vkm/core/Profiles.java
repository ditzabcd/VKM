package com.ditz.vkm.core;

import android.content.Context;
import android.system.Os;
import android.system.OsConstants;

import org.json.JSONObject;

import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Profiles, originals snapshots, backups and reset-to-defaults. */
public final class Profiles {
    private static volatile Profiles instance;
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

    static void rememberOriginals(Map<String, String> values) {
        Profiles p = instance;
        if (p == null) {
            throw new IllegalStateException("Original-value storage unavailable");
        }
        synchronized (p) {
            Map<String, String> map = p.originals();
            ProfileCodec.validateValues(values);
            for (Map.Entry<String, String> e : values.entrySet()) {
                if (!map.containsKey(e.getKey())) {
                    map.put(e.getKey(), e.getValue());
                }
            }
            writeText(p.originalsFile, ProfileCodec.encodeMap(map));
        }
    }

    public synchronized List<ProfileCodec.Profile> all() {
        return ProfileCodec.decodeProfiles(readFile(profilesFile));
    }

    public synchronized void save(ProfileCodec.Profile profile) {
        ProfileCodec.encodeProfiles(java.util.Collections.singletonList(profile));
        List<ProfileCodec.Profile> list = all();
        list.removeIf(p -> p.name.equals(profile.name));
        list.add(profile);
        writeText(profilesFile, ProfileCodec.encodeProfiles(list));
    }

    public synchronized void delete(String name) {
        ProfileCodec.validateName(name);
        List<ProfileCodec.Profile> list = all();
        list.removeIf(p -> p.name.equals(name));
        writeText(profilesFile, ProfileCodec.encodeProfiles(list));
    }

    public synchronized LinkedHashMap<String, String> originals() {
        return ProfileCodec.decodeMap(readFile(originalsFile));
    }

    public SafeConfig.Outcome resetDefaults() {
        return SafeConfig.applyAll("Reset defaults", originals());
    }

    public SafeConfig.Outcome applyProfile(ProfileCodec.Profile profile) {
        ProfileCodec.validateName(profile.name);
        return SafeConfig.applyAll("Profile " + profile.name, profile.values);
    }

    public String backupNow() {
        synchronized (SafeConfig.class) {
            LinkedHashMap<String, String> original = originals();
            LinkedHashMap<String, String> snapshot = new LinkedHashMap<>();
            for (String path : original.keySet()) {
                String v = SafeConfig.currentValue(path);
                if (v == null || SafeConfig.rejection(path, v) != null) {
                    throw new IllegalStateException("Cannot capture restorable value: " + path);
                }
                snapshot.put(path, v);
            }
            try {
                JSONObject root = new JSONObject(ProfileCodec.encodeProfiles(all()));
                root.put("time", System.currentTimeMillis());
                root.put("values", new JSONObject(snapshot));
                root.put("originals", new JSONObject(original));
                File f = new File(backupDir, "vkm-backup-" + System.currentTimeMillis() + ".json");
                writeText(f, root.toString());
                return f.getAbsolutePath();
            } catch (Exception e) {
                throw new IllegalStateException("Backup failed", e);
            }
        }
    }

    public synchronized List<String> backups() {
        List<String> names = new ArrayList<>();
        String[] arr = backupDir.list();
        if (arr != null) {
            for (String n : arr) {
                if (n.matches("vkm-backup-[A-Za-z0-9-]+\\.json") && new File(backupDir, n).isFile()) {
                    names.add(n);
                }
            }
        }
        java.util.Collections.sort(names);
        return names;
    }

    public SafeConfig.Outcome restoreBackup(String name) {
        if (name == null || !name.matches("vkm-backup-[A-Za-z0-9-]+\\.json")) {
            throw new IllegalArgumentException("Invalid backup filename");
        }
        File f = new File(backupDir, name);
        String text = readFile(f);
        if (text == null) {
            throw new IllegalStateException("Backup not readable");
        }
        try {
            JSONObject root = ProfileCodec.object(text);
            LinkedHashMap<String, String> values = ProfileCodec.decodeMap(root.getJSONObject("values").toString());
            ProfileCodec.decodeMap(root.getJSONObject("originals").toString());
            ProfileCodec.decodeProfiles(root.toString());
            // Archived profiles are reference data; restore never replaces local profiles or originals.
            return SafeConfig.applyAll("Restore " + name, values);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid backup; no values restored", e);
        }
    }

    public File backupDir() {
        return backupDir;
    }

    static void writeText(File f, String text) {
        File pending = null;
        try {
            pending = File.createTempFile(f.getName(), ".pending", f.getParentFile());
            try (FileOutputStream out = new FileOutputStream(pending)) {
                out.write(text.getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            Files.move(pending.toPath(), f.toPath(), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
            // Android's NIO provider may reject opening a directory as a channel.
            if ("Dalvik".equals(System.getProperty("java.vm.name"))) {
                // O_DIRECTORY is not in android.system.OsConstants; a plain read-only dir fd fsyncs fine.
                FileDescriptor dir = Os.open(f.getParent(), OsConstants.O_RDONLY, 0);
                try {
                    Os.fsync(dir);
                } finally {
                    Os.close(dir);
                }
            } else {
                try (FileChannel dir = FileChannel.open(f.getParentFile().toPath(), StandardOpenOption.READ)) {
                    dir.force(true);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Cannot save " + f.getName(), e);
        } finally {
            if (pending != null) {
                pending.delete();
            }
        }
    }

    private static String readFile(File f) {
        if (f == null || !f.exists()) {
            return null;
        }
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] data = new byte[1024 * 1024 + 1];
            int used = 0;
            int n;
            while (used < data.length && (n = in.read(data, used, data.length - used)) != -1) {
                used += n;
            }
            if (used == data.length) {
                throw new IllegalArgumentException("Saved data exceeds 1 MiB");
            }
            return new String(data, 0, used, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read " + f.getName() + "; saved data left unchanged", e);
        }
    }
}
