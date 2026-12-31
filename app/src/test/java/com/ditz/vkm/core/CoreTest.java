package com.ditz.vkm.core;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CoreTest {
    @Test
    public void driverFrequencyTablesAreSortedAndUseOnlyFrequencyColumn() {
        org.junit.Assert.assertArrayEquals(new long[]{500, 1000, 2000},
                ValueCheck.frequencyTable("2000 500 1000 500 0 -1", null));
        org.junit.Assert.assertArrayEquals(new long[]{500, 1000},
                ValueCheck.frequencyTable(null, "freq time\n1000 70\n500 12\n0 8\n900 -1\n"));
        org.junit.Assert.assertArrayEquals(new long[0], ValueCheck.frequencyTable(null, null));
    }

    @Test
    public void cpuFallbackTableSupportsVerifiedWritesWithoutCpuinfoLimits() {
        TestIo io = new TestIo();
        io.values.remove(TestIo.CPU + "scaling_available_frequencies");
        io.values.remove(TestIo.CPU + "cpuinfo_min_freq");
        io.values.remove(TestIo.CPU + "cpuinfo_max_freq");
        io.values.put(TestIo.CPU + "stats/time_in_state", "500 10\n1000 20\n1500 30\n");
        SafeConfig.setBackend(io);
        assertTrue(SafeConfig.apply("CPU", TestIo.CPU + "scaling_max_freq", "1500", null).ok);
        assertFalse(SafeConfig.apply("CPU", TestIo.CPU + "scaling_min_freq", "1600", null).ok);
        assertFalse(SafeConfig.apply("CPU", TestIo.CPU + "scaling_max_freq", "0", null).ok);
    }

    @Test
    public void tcpAndSchedulerUseDriverChoicesAndRestoreSelectedValue() {
        TestIo io = new TestIo();
        String tcp = "/proc/sys/net/ipv4/tcp_congestion_control";
        String scheduler = "/sys/block/sda/queue/scheduler";
        io.values.put(tcp, "cubic");
        io.values.put("/proc/sys/net/ipv4/tcp_available_congestion_control", "reno cubic bbr");
        io.values.put(scheduler, "[mq-deadline] kyber none");
        SafeConfig.setBackend(io);
        assertTrue(SafeConfig.apply("TCP", tcp, "bbr", null).ok);
        assertFalse(SafeConfig.apply("TCP", tcp, "unknown", null).ok);
        assertEquals("mq-deadline", ValueCheck.selectedValue(io.read(scheduler)));
        assertTrue(SafeConfig.apply("Scheduler", scheduler, "none", null).ok);
    }

    @Test
    public void gpuKeepsRawUnitsAndAllowsDevfreqUnlimitedValue() {
        TestIo io = new TestIo();
        String devfreq = "/sys/class/devfreq/13000000.mali/";
        io.values.put(devfreq + "available_frequencies", "300000000 600000000");
        io.values.put(devfreq + "min_freq", "0");
        io.values.put(devfreq + "max_freq", "0");
        String vendor = "/sys/kernel/gpu/";
        io.values.put(vendor + "gpu_freq_table", "300 600 900");
        io.values.put(vendor + "gpu_min_clock", "300");
        io.values.put(vendor + "gpu_max_clock", "900");
        SafeConfig.setBackend(io);
        assertTrue(SafeConfig.apply("GPU", devfreq + "min_freq", "300000000", null).ok);
        assertTrue(SafeConfig.apply("GPU", vendor + "gpu_max_clock", "600", null).ok);
        assertFalse(SafeConfig.apply("GPU", vendor + "gpu_max_clock", "600000", null).ok);
        assertFalse(SafeConfig.apply("GPU", vendor + "gpu_max_clock", "100", null).ok);
    }

    @Test
    public void readAheadCanBeRestoredWhenDriverStartsAtZero() {
        TestIo io = new TestIo();
        String path = "/sys/block/sda/queue/read_ahead_kb";
        io.values.put(path, "0");
        SafeConfig.setBackend(io);
        assertTrue(SafeConfig.apply("Read ahead", path, "128", null).ok);
        assertTrue(SafeConfig.apply("Read ahead", path, "0", null).ok);
        assertFalse(SafeConfig.apply("Read ahead", path, "-1", null).ok);
    }

    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Before
    public void setUp() {
        Profiles.initForTest(temp.getRoot());
    }

    @After
    public void tearDown() {
        SafeConfig.setBackend(null);
        Profiles.resetForTest();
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
        TestIo io = new TestIo();
        SafeConfig.setBackend(io);
        SafeConfig.Outcome out = SafeConfig.apply("test", TestIo.SWAP, "60", null);
        assertTrue(out.ok);
        assertEquals("45", out.oldValue);
        assertEquals("60", io.read(TestIo.SWAP));
        assertFalse(SafeConfig.apply("test", TestIo.SWAP, "bad;value", null).ok);
        assertFalse(SafeConfig.apply("test", "/sys/missing", "1", null).ok);
        assertFalse(SafeConfig.apply("test", "/proc/version", "1", null).ok);
    }

    @Test
    public void safeConfigRollsBackWhenReadBackMismatches() {
        TestIo io = new TestIo() {
            @Override
            public boolean write(String path, String value) {
                if ("99".equals(value)) {
                    return true;
                }
                return super.write(path, value);
            }
        };
        SafeConfig.setBackend(io);
        SafeConfig.Outcome out = SafeConfig.apply("test", TestIo.SWAP, "99", null);
        assertFalse(out.ok);
        assertTrue(out.message.contains("rolled back"));
        assertEquals("45", io.read(TestIo.SWAP));
    }

    @Test
    public void noWritesWithoutOriginalValueStorage() {
        TestIo io = new TestIo();
        SafeConfig.setBackend(io);
        Profiles.resetForTest();
        SafeConfig.Outcome out = SafeConfig.apply("test", TestIo.SWAP, "60", null);
        assertFalse(out.ok);
        assertTrue(out.message.contains("Original-value storage unavailable"));
        assertTrue(io.writes.isEmpty());
    }

    @Test
    public void noWritesWithoutValidatedContractOrWritableInterface() {
        TestIo io = new TestIo() {
            @Override public boolean canWrite(String path) { return false; }
        };
        io.values.put("/sys/kernel/unknown", "1");
        SafeConfig.setBackend(io);
        assertTrue(SafeConfig.apply("test", "/sys/kernel/unknown", "0", null).message
                .contains("No validated write contract; read-only"));
        assertFalse(SafeConfig.apply("test", TestIo.SWAP, "60", null).ok);
        assertTrue(io.writes.isEmpty());
    }

    @Test
    public void batchRaisesMaximumBeforeMinimumAndSavesOriginals() {
        TestIo io = new TestIo();
        SafeConfig.setBackend(io);
        LinkedHashMap<String, String> values = new LinkedHashMap<>();
        values.put(TestIo.CPU + "scaling_min_freq", "1500");
        values.put(TestIo.CPU + "scaling_max_freq", "2000");
        assertTrue(SafeConfig.applyAll("test", values).ok);
        assertEquals(Arrays.asList(TestIo.CPU + "scaling_max_freq=2000",
                TestIo.CPU + "scaling_min_freq=1500"), io.writes);
        assertEquals("500", Profiles.get().originals().get(TestIo.CPU + "scaling_min_freq"));
        assertEquals("1000", Profiles.get().originals().get(TestIo.CPU + "scaling_max_freq"));
    }

    @Test
    public void batchFailureRestoresEveryAttemptedValue() {
        TestIo io = new TestIo() {
            @Override public boolean write(String path, String value) {
                if (path.equals(DIRTY) && value.equals("20")) return false;
                return super.write(path, value);
            }
        };
        SafeConfig.setBackend(io);
        LinkedHashMap<String, String> values = new LinkedHashMap<>();
        values.put(TestIo.SWAP, "60");
        values.put(TestIo.DIRTY, "20");
        SafeConfig.Outcome out = SafeConfig.applyAll("test", values);
        assertFalse(out.ok);
        assertTrue(out.message.contains("rolled back"));
        assertEquals("45", io.read(TestIo.SWAP));
        assertEquals("15", io.read(TestIo.DIRTY));
    }

    @Test
    public void failedRollbackIsExplicit() {
        TestIo io = new TestIo() {
            @Override public boolean write(String path, String value) {
                super.write(path, "99");
                return false;
            }
        };
        SafeConfig.setBackend(io);
        SafeConfig.Outcome out = SafeConfig.apply("test", TestIo.SWAP, "60", null);
        assertFalse(out.ok);
        assertTrue(out.message.contains("ROLLBACK UNVERIFIED"));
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
        org.junit.Assert.assertThrows(IllegalArgumentException.class,
                () -> ProfileCodec.decodeProfiles("not-json"));
    }
}
