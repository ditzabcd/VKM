package com.ditz.vkm.device;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public final class CpuClusterParseTest {

    @Test
    public void parsesRangeList() {
        List<Integer> cpus = CpuCluster.parseCpuList("0-3");
        assertEquals(4, cpus.size());
        assertEquals(Integer.valueOf(0), cpus.get(0));
        assertEquals(Integer.valueOf(3), cpus.get(3));
    }

    @Test
    public void parsesMixedList() {
        List<Integer> cpus = CpuCluster.parseCpuList("0 1 2 6 7");
        assertEquals(5, cpus.size());
        assertTrue(cpus.contains(6));
    }

    @Test
    public void ignoresGarbage() {
        assertTrue(CpuCluster.parseCpuList("abc").isEmpty());
        assertTrue(CpuCluster.parseCpuList(null).isEmpty());
    }

    @Test
    public void parsesFrequencies() {
        List<Long> freqs = CpuCluster.parseFreqs("2000000 1800000 1000000");
        assertEquals(3, freqs.size());
        assertEquals(Long.valueOf(2000000L), freqs.get(0));
        assertFalse(freqs.contains(0L));
    }

    @Test
    public void parsesGovernorList() {
        String[] governors = CpuCluster.split("schedutil performance powersave");
        assertEquals(3, governors.length);
        assertEquals(0, CpuCluster.split("").length);
    }
}
