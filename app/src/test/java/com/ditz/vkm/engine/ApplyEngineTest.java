package com.ditz.vkm.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.ditz.vkm.sysfs.NodeAccess;
import com.ditz.vkm.sysfs.NodeSpec;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ApplyEngineTest {

    private static final String PATH = "/proc/sys/vm/swappiness";

    private static final class MapAccess implements NodeAccess {
        final Map<String, String> values = new HashMap<>();
        final Set<String> rejectWrite = new HashSet<>();
        final Set<String> ignoreWrite = new HashSet<>();

        @Override
        public boolean exists(String path) {
            return values.containsKey(path);
        }

        @Override
        public String read(String path) {
            return values.get(path);
        }

        @Override
        public boolean write(String path, String value) {
            if (!values.containsKey(path)) {
                return false;
            }
            if (rejectWrite.contains(path)) {
                return false;
            }
            if (ignoreWrite.contains(path)) {
                return true;
            }
            values.put(path, value);
            return true;
        }
    }

    private static final class MapBackup implements ApplyEngine.Backup {
        final Map<String, String> values = new HashMap<>();

        @Override
        public String get(String path) {
            return values.get(path);
        }

        @Override
        public void put(String path, String value) {
            values.put(path, value);
        }
    }

    private static NodeSpec spec() {
        return NodeSpec.integer("swappiness", "Swappiness", PATH, 0, 200, "%", true);
    }

    @Test
    public void appliesAndBacksUpPreviousValue() {
        MapAccess access = new MapAccess();
        MapBackup backup = new MapBackup();
        access.values.put(PATH, "60");
        ApplyEngine.Report report = ApplyEngine.apply(access, backup,
                List.of(new ApplyEngine.Change(spec(), "100")));
        assertTrue(report.success());
        assertEquals("100", access.values.get(PATH));
        assertEquals("60", backup.get(PATH));
    }

    @Test
    public void rollsBackWhenLaterChangeFails() {
        MapAccess access = new MapAccess();
        MapBackup backup = new MapBackup();
        String second = "/proc/sys/vm/vfs_cache_pressure";
        access.values.put(PATH, "60");
        access.values.put(second, "100");
        access.rejectWrite.add(second);

        List<ApplyEngine.Change> changes = Arrays.asList(
                new ApplyEngine.Change(spec(), "100"),
                new ApplyEngine.Change(NodeSpec.integer("vfs", "VFS", second, 0, 1000, "%", true),
                        "200"));

        ApplyEngine.Report report = ApplyEngine.apply(access, backup, changes);
        assertFalse(report.success());
        assertEquals("60", access.values.get(PATH));
        assertTrue(report.items.get(0).rolledBack);
        assertEquals("100", access.values.get(second));
    }

    @Test
    public void detectsKernelIgnoringValue() {
        MapAccess access = new MapAccess();
        access.values.put(PATH, "60");
        access.ignoreWrite.add(PATH);
        ApplyEngine.Report report = ApplyEngine.apply(access, new MapBackup(),
                List.of(new ApplyEngine.Change(spec(), "100")));
        assertFalse(report.success());
        assertNotNull(report.items.get(0).error);
        assertTrue(report.items.get(0).error.contains("kernel kept"));
    }

    @Test
    public void rejectsInvalidRangeWithoutWriting() {
        MapAccess access = new MapAccess();
        access.values.put(PATH, "60");
        ApplyEngine.Report report = ApplyEngine.apply(access, new MapBackup(),
                List.of(new ApplyEngine.Change(spec(), "999")));
        assertFalse(report.success());
        assertEquals("60", access.values.get(PATH));
    }

    @Test
    public void rejectsMissingNode() {
        MapAccess access = new MapAccess();
        ApplyEngine.Report report = ApplyEngine.apply(access, new MapBackup(),
                List.of(new ApplyEngine.Change(spec(), "100")));
        assertFalse(report.success());
        assertTrue(report.items.get(0).error.contains("not present"));
    }

    @Test
    public void sameValueIsNoOpSuccess() {
        MapAccess access = new MapAccess();
        MapBackup backup = new MapBackup();
        access.values.put(PATH, "60");
        ApplyEngine.Report report = ApplyEngine.apply(access, backup,
                List.of(new ApplyEngine.Change(spec(), "60")));
        assertTrue(report.success());
        assertTrue(backup.values.isEmpty());
    }

    @Test
    public void emptyPlanIsNotSuccess() {
        ApplyEngine.Report report = ApplyEngine.apply(new MapAccess(), new MapBackup(),
                List.of());
        assertFalse(report.success());
        assertEquals("Nothing to apply.", report.summary());
    }

    @Test
    public void rejectsUnsafePath() {
        MapAccess access = new MapAccess();
        String evil = "/data/local/tmp/pwn";
        access.values.put(evil, "1");
        NodeSpec unsafe = NodeSpec.text("evil", "Evil", evil, true);
        ApplyEngine.Report report = ApplyEngine.apply(access, new MapBackup(),
                List.of(new ApplyEngine.Change(unsafe, "2")));
        assertFalse(report.success());
        assertEquals("1", access.values.get(evil));
    }
}
