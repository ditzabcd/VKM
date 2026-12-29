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
import static org.junit.Assert.assertThrows;

public class ProfilesTest {
    private File dir;
    private final Map<String, String> store = new HashMap<>();

    @Before
    public void setUp() throws Exception {
        dir = Files.createTempDirectory("vkm-profiles").toFile();
        Profiles.initForTest(dir);
        store.put(TestIo.SWAP, "1");
        store.put(TestIo.DIRTY, "2");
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

            public boolean canWrite(String path) { return store.containsKey(path); }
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
        p.values.put(TestIo.SWAP, "1");
        Profiles.get().save(p);
        assertEquals(1, Profiles.get().all().size());
        assertEquals("Daily", Profiles.get().all().get(0).name);

        ProfileCodec.Profile replacement = new ProfileCodec.Profile("Daily");
        replacement.values.put(TestIo.SWAP, "9");
        Profiles.get().save(replacement);
        assertEquals(1, Profiles.get().all().size());
        assertEquals("9", Profiles.get().all().get(0).values.get(TestIo.SWAP));

        Profiles.get().delete("Daily");
        assertTrue(Profiles.get().all().isEmpty());
    }

    @Test
    public void applyProfileCapturesOriginalAndResetRestoresDefault() {
        ProfileCodec.Profile p = new ProfileCodec.Profile("Perf");
        p.values.put(TestIo.SWAP, "10");
        assertTrue(Profiles.get().applyProfile(p).ok);
        assertEquals("10", store.get(TestIo.SWAP));
        assertEquals("1", Profiles.get().originals().get(TestIo.SWAP));

        assertTrue(Profiles.get().resetDefaults().ok);
        assertEquals("1", store.get(TestIo.SWAP));
    }

    @Test
    public void applyProfileRejectsReadOnlyPaths() {
        ProfileCodec.Profile p = new ProfileCodec.Profile("Bad");
        p.values.put("/proc/version", "x");
        assertFalse(Profiles.get().applyProfile(p).ok);
        assertFalse(Profiles.get().originals().containsKey("/proc/version"));
    }

    @Test
    public void restoreBackupAppliesValuesButPreservesLocalOriginalsAndProfiles() throws Exception {
        ProfileCodec.Profile p = new ProfileCodec.Profile("Local");
        p.values.put(TestIo.SWAP, "3");
        Profiles.get().save(p);
        assertTrue(Profiles.get().applyProfile(p).ok);
        File backup = new File(Profiles.get().backupDir(), "vkm-backup-test.json");
        String json = "{\"profiles\":[],\"time\":1,\"values\":{\"/proc/sys/vm/swappiness\":\"7\"},"
                + "\"originals\":{\"/proc/sys/vm/swappiness\":\"0\"}}";
        Files.write(backup.toPath(), json.getBytes(StandardCharsets.UTF_8));
        assertEquals(1, Profiles.get().backups().size());
        assertTrue(Profiles.get().restoreBackup(backup.getName()).ok);
        assertEquals("7", store.get(TestIo.SWAP));
        assertEquals("1", Profiles.get().originals().get(TestIo.SWAP));
        assertEquals("Local", Profiles.get().all().get(0).name);
    }

    @Test
    public void malformedSavedProfilesAreNotOverwritten() throws Exception {
        File profiles = new File(dir, "profiles.json");
        String broken = "{\"profiles\":[";
        Files.write(profiles.toPath(), broken.getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class,
                () -> Profiles.get().save(new ProfileCodec.Profile("New")));
        assertEquals(broken, new String(Files.readAllBytes(profiles.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void malformedBackupNeverChangesCurrentValues() throws Exception {
        File backup = new File(Profiles.get().backupDir(), "vkm-backup-invalid.json");
        String json = "{\"profiles\":[],\"values\":{\"/proc/sys/vm/swappiness\":\"7\"},\"originals\":[]}";
        Files.write(backup.toPath(), json.getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> Profiles.get().restoreBackup(backup.getName()));
        assertEquals("1", store.get(TestIo.SWAP));
        assertTrue(Profiles.get().originals().isEmpty());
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
