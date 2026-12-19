package com.ditz.vkm.profiles;

import android.content.Context;

import com.ditz.vkm.device.DeviceRepository;
import com.ditz.vkm.sysfs.NodeSpec;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** File backed profile storage inside the app private directory. */
public final class ProfileRepository {

    private static final Object LOCK = new Object();
    private static ProfileRepository instance;

    private final File dir;

    private ProfileRepository(Context context) {
        this.dir = new File(context.getApplicationContext().getFilesDir(), "profiles");
        if (!dir.exists() && !dir.mkdirs()) {
            // Reads will simply report an empty list.
        }
    }

    public static synchronized ProfileRepository get(Context context) {
        if (instance == null) {
            instance = new ProfileRepository(context);
        }
        return instance;
    }

    public List<Profile> list() {
        List<Profile> profiles = new ArrayList<>();
        File[] files = dir.listFiles();
        if (files == null) {
            return profiles;
        }
        for (File file : files) {
            if (!file.getName().endsWith(".json")) {
                continue;
            }
            try {
                String json = readFile(file);
                profiles.add(Profile.fromJson(new JSONObject(json)));
            } catch (Exception ignored) {
                // Skip unreadable or invalid profile files instead of crashing.
            }
        }
        profiles.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        return profiles;
    }

    public boolean save(Profile profile) {
        if (Profile.validateName(profile.name) != null) {
            return false;
        }
        synchronized (LOCK) {
            File file = new File(dir, fileName(profile.name));
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(profile.toJson().toString(2).getBytes(StandardCharsets.UTF_8));
                out.flush();
                return true;
            } catch (IOException | JSONException e) {
                return false;
            }
        }
    }

    public boolean delete(Profile profile) {
        synchronized (LOCK) {
            File file = new File(dir, fileName(profile.name));
            return file.delete();
        }
    }

    public String exportString(Profile profile) {
        try {
            return profile.toJson().toString(2);
        } catch (JSONException e) {
            return profile.toJson().toString();
        }
    }

    public Profile importString(String json) throws Exception {
        Profile profile = Profile.fromJson(new JSONObject(json));
        profile.updatedAt = System.currentTimeMillis();
        return profile;
    }

    /** Creates the built-in profiles on first launch for this device only. */
    public List<Profile> ensureDefaults(DeviceRepository repository) {
        List<Profile> existing = list();
        if (!existing.isEmpty()) {
            return existing;
        }
        List<Profile> created = new ArrayList<>();
        for (Profile profile : ProfileFactory.builtins(repository)) {
            if (save(profile)) {
                created.add(profile);
            }
        }
        return created.isEmpty() ? Collections.emptyList() : created;
    }

    public Profile capture(String name, List<NodeSpec> specs,
                           com.ditz.vkm.sysfs.NodeAccess access) {
        Profile profile = new Profile(name);
        profile.source = "device";
        for (NodeSpec spec : specs) {
            String value = access.read(spec.path);
            if (value != null && spec.allows(value)) {
                profile.values.put(spec.path, value);
            }
        }
        return profile;
    }

    private static String readFile(File file) throws IOException {
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[(int) file.length()];
            int read = in.read(buffer);
            if (read <= 0) {
                return "";
            }
            return new String(buffer, 0, read, StandardCharsets.UTF_8);
        }
    }

    private static String fileName(String name) {
        StringBuilder sb = new StringBuilder();
        for (char c : name.toLowerCase(java.util.Locale.ROOT).toCharArray()) {
            sb.append(Character.isLetterOrDigit(c) ? c : '_');
        }
        return sb + ".json";
    }
}
