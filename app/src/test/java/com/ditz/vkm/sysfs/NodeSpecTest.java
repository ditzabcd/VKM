package com.ditz.vkm.sysfs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public final class NodeSpecTest {

    private static NodeSpec intNode() {
        return NodeSpec.integer("cpu0.max", "Max", "/sys/devices/system/cpu/cpu0/cpufreq/scaling_max_freq",
                300000, 2000000, Arrays.asList("300000", "1000000", "2000000"), "kHz", true);
    }

    @Test
    public void acceptsValidInteger() {
        assertNull(intNode().validate("1000000"));
    }

    @Test
    public void rejectsNonNumericValue() {
        assertNotNull(intNode().validate("fast"));
    }

    @Test
    public void rejectsOutOfRangeValue() {
        assertNotNull(intNode().validate("2500000"));
    }

    @Test
    public void rejectsValueNotOfferedByDriver() {
        assertNotNull(intNode().validate("1500000"));
    }

    @Test
    public void rejectsShellMetacharacters() {
        assertNotNull(intNode().validate("1; reboot"));
        assertNotNull(intNode().validate("$(id)"));
        assertNotNull(intNode().validate("1000000\n"));
    }

    @Test
    public void rejectsReadOnlyNode() {
        NodeSpec readOnly = NodeSpec.integer("x", "X", "/sys/x", 0, 10, "x", false);
        assertNotNull(readOnly.validate("5"));
        assertFalse(readOnly.allows("5"));
    }

    @Test
    public void choiceRequiresDriverValue() {
        NodeSpec governor = NodeSpec.choice("g", "Governor", "/sys/g",
                Arrays.asList("schedutil", "performance"), true);
        assertNull(governor.validate("schedutil"));
        assertNotNull(governor.validate("powersave"));
    }

    @Test
    public void rejectsUnsafePaths() {
        assertTrue(NodeSpec.isSafePath("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor"));
        assertTrue(NodeSpec.isSafePath("/proc/sys/vm/swappiness"));
        assertFalse(NodeSpec.isSafePath("/data/local/tmp/x"));
        assertFalse(NodeSpec.isSafePath("/sys/../data/x"));
        assertFalse(NodeSpec.isSafePath("sys/nope"));
        assertFalse(NodeSpec.isSafePath("/sys/x; id"));
        assertFalse(NodeSpec.isSafePath(null));
    }

    @Test
    public void emptyValueRejected() {
        assertEquals("value is empty", intNode().validate("  "));
    }
}
