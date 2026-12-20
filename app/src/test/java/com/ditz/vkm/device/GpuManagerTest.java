package com.ditz.vkm.device;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public final class GpuManagerTest {

    private static final String STATUS = String.join("\n",
            "[GPUFREQ-DEBUG] Current Status of GPUFREQ",
            "[GPU-OPP]       Index: 44, Freq: 390000, Volt: 57500, Vsram: 75000",
            "[GPU-REALOPP]   FmeterFreq: 0, Con1Freq: 0, ReguVolt: 0, ReguVsram: 0",
            "[GPU-LimitC]    CeilingIndex: 0, Limiter: 0, Priority: 9",
            "[GPU-LimitF]    FloorIndex: 44, Limiter: 0, Priority: 9");

    @Test
    public void parsesMtkStatusAndOppTable() {
        GpuInfo info = GpuManager.parseMtkStatus(STATUS,
                Arrays.asList(390000L, 715000L, 1100000L), "12 0 88");
        assertTrue(info.supported);
        assertEquals("MediaTek GPU", info.name);
        assertEquals(390_000_000L, info.currentHz);
        assertEquals(390_000_000L, info.minHz);
        assertEquals(1_100_000_000L, info.maxHz);
        assertEquals(12.0, info.loadPercent, 0.001);
    }

    @Test
    public void missingUtilizationIsUnknownNotZero() {
        GpuInfo info = GpuManager.parseMtkStatus(STATUS, null, null);
        assertEquals(-1.0, info.loadPercent, 0.001);
        assertTrue(info.freqsHz.isEmpty());
    }
}
