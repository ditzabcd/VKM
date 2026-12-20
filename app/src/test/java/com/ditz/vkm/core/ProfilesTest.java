package com.ditz.vkm.core;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ProfilesTest {
    private File dir;
    private final Map<String, String> store = new HashMap<>();

    @Before
    public void setUp() throws Exception {
        dir = Files.createTempDirectory("vkm-profiles").toFile();
        Profiles.initForTest(dir);
        store.put("/sys/test/a", "1");
        store.put("/sys/test/b", "2");
        SafeConfig.setBackend(new SafeConfig.Backend() {
            @Override
            public String read(String path) {
                return store.get(path);
            }

            @Override
            public boolean write(String path, String value) {
                store.put(path, value);
                return true;
            }
        });
    }

    @After
    public void tearDown() {
        Profiles.resetForTest();
        SafeConfig.setBackend(null);
        deleteTree(dir);
    }

    @Test
    public void saveListAndDeleteProfiles() {
        ProfileCodec.Profile p = new ProfileCodec.Profile("Daily");
        p.values.put("/sys/test/a", "1");
        Profiles.get().save(p);
        assertEquals(1, Profiles.get().all().size());
        assertEquals("Daily", Profiles.get().all().get(0).name);

        ProfileCodec.Profile replacement = new ProfileCodec.Profile("Daily");
        replacement.values.put("/sys/test/a", "9");
        Profiles.get().save(replacement);
        assertEquals(1, Profiles.get().all().size());
        assertEquals("9", Profiles.get().all().get(0).values.get("/sys/test/a"));

        Profiles.get().delete("Daily");
        assertTrue(Profiles.get().all().isEmpty());
    }

    @Test
    public void applyProfileCapturesOriginalAndResetRestoresDefault() {
        ProfileCodec.Profile p = new ProfileCodec.Profile("Perf");
        p.values.put("/sys/test/a", "10");
        String summary = Profiles.get().applyProfile(p);
        assertTrue(summary.endsWith("1 applied, 0 failed"));
        assertEquals("10", store.get("/sys/test/a"));
        assertEquals("1", Profiles.get().originals().get("/sys/test/a"));

        String reset = Profiles.get().resetDefaults();
        assertTrue(reset.endsWith("1 applied, 0 failed"));
        assertEquals("1", store.get("/sys/test/a"));
    }

    @Test
    public void applyProfileRejectsReadOnlyPaths() {
        ProfileCodec.Profile p = new ProfileCodec.Profile("Bad");
        p.values.put("/proc/version", "x");
        String summary = Profiles.get().applyProfile(p);
        assertTrue(summary.endsWith("0 applied, 1 failed"));
        assertFalse(Profiles.get().originals().containsKey("/proc/version"));
    }

    @Test
    public void restoreBackupAppliesValuesAndOriginals() throws Exception {
        File backup = new File(Profiles.get().backupDir(), "vkm-backup-test.json");
        String json = "{\"time\":1,\"values\":{\"/sys/test/a\":\"7\"},\"originals\":{\"/sys/test/a\":\"0\"}}";
        Files.write(backup.toPath(), json.getBytes(StandardCharsets.UTF_8));
        assertEquals(1, Profiles.get().backups().size());
        String summary = Profiles.get().restoreBackup(backup.getName());
        assertTrue(summary.endsWith("1 applied, 0 failed"));
        assertEquals("7", store.get("/sys/test/a"));
        assertEquals("0", Profiles.get().originals().get("/sys/test/a"));
    }

    private static void deleteTree(File f) {
        if (f == null) {
            return;
        }
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) {
                deleteTree(c);
            }
        }
        f.delete();
    }
}
