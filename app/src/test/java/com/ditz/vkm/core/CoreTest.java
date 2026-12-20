package com.ditz.vkm.core;

import org.junit.After;
import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CoreTest {
    @After
    public void tearDown() {
        SafeConfig.setBackend(null);
    }

    @Test
    public void valueCheckRejectsShellInjectionAndOutOfRange() {
        assertTrue(ValueCheck.safeValue("performance"));
        assertTrue(ValueCheck.safeValue("1770000"));
        assertFalse(ValueCheck.safeValue("x; rm -rf /"));
        assertFalse(ValueCheck.safeValue("$(id)"));
        assertFalse(ValueCheck.safeValue(" leading"));
        assertFalse(ValueCheck.safeValue(" trailing\n"));
        assertNull(ValueCheck.validateIntRange("50", 0, 100));
        assertNotNull(ValueCheck.validateIntRange("101", 0, 100));
        assertNotNull(ValueCheck.validateIntRange("abc", 0, 100));
        assertNull(ValueCheck.validateOneOf("b", Arrays.asList("a", "b")));
        assertNotNull(ValueCheck.validateOneOf("c", Arrays.asList("a", "b")));
    }

    @Test
    public void sysfsPathValidationBlocksTraversalAndNonWritablePrefixes() {
        assertTrue(Sysfs.validPath("/sys/class/thermal/thermal_zone0/temp"));
        assertFalse(Sysfs.validPath("/sys/../etc/passwd"));
        assertFalse(Sysfs.validPath("/data/local/tmp/x"));
        assertTrue(Sysfs.writablePath("/sys/devices/system/cpu/cpufreq/policy0/scaling_governor"));
        assertTrue(Sysfs.writablePath("/proc/sys/vm/swappiness"));
        assertTrue(Sysfs.writablePath("/proc/gpufreqv2/fix_target_opp_index"));
        assertTrue(Sysfs.writablePath("/proc/touchpanel/double_tap_enable"));
        assertFalse(Sysfs.writablePath("/proc/version"));
    }

    @Test
    public void safeConfigAppliesAndVerifies() {
        final Map<String, String> store = new HashMap<>();
        store.put("/sys/test/value", "old");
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
        SafeConfig.Outcome out = SafeConfig.apply("test", "/sys/test/value", "new", null);
        assertTrue(out.ok);
        assertEquals("old", out.oldValue);
        assertEquals("new", store.get("/sys/test/value"));
        assertFalse(SafeConfig.apply("test", "/sys/test/value", "bad;value", null).ok);
        assertFalse(SafeConfig.apply("test", "/sys/missing", "1", null).ok);
        assertFalse(SafeConfig.apply("test", "/proc/version", "1", null).ok);
    }

    @Test
    public void safeConfigRollsBackWhenReadBackMismatches() {
        final Map<String, String> store = new HashMap<>();
        store.put("/sys/test/reject", "10");
        SafeConfig.setBackend(new SafeConfig.Backend() {
            @Override
            public String read(String path) {
                return store.get(path);
            }

            @Override
            public boolean write(String path, String value) {
                if ("99".equals(value)) {
                    // Simulate a driver that accepts the write but rejects the value.
                    return true;
                }
                store.put(path, value);
                return true;
            }
        });
        SafeConfig.Outcome out = SafeConfig.apply("test", "/sys/test/reject", "99", null);
        assertFalse(out.ok);
        assertTrue(out.message.contains("rolled back"));
        assertEquals("10", store.get("/sys/test/reject"));
    }

    @Test
    public void profileCodecRoundTripsProfilesAndMaps() {
        ProfileCodec.Profile p = new ProfileCodec.Profile("Balanced");
        p.values.put("/sys/a", "1");
        p.values.put("/sys/b", "performance");
        String json = ProfileCodec.encodeProfiles(Arrays.asList(p));
        java.util.List<ProfileCodec.Profile> decoded = ProfileCodec.decodeProfiles(json);
        assertEquals(1, decoded.size());
        assertEquals("Balanced", decoded.get(0).name);
        assertEquals("performance", decoded.get(0).values.get("/sys/b"));

        Map<String, String> map = new HashMap<>();
        map.put("/proc/sys/vm/swappiness", "100");
        String mapJson = ProfileCodec.encodeMap(map);
        assertEquals("100", ProfileCodec.decodeMap(mapJson).get("/proc/sys/vm/swappiness"));
        assertTrue(ProfileCodec.decodeProfiles("not-json").isEmpty());
    }
}
