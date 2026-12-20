package com.ditz.vkm.hw;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class HardwareParsersTest {
    @Test
    public void parsesMeminfoAndDerivesUsedMemory() {
        String raw = "MemTotal:        8000000 kB\n"
                + "MemFree:         1000000 kB\n"
                + "MemAvailable:    3000000 kB\n"
                + "Buffers:          100000 kB\n"
                + "Cached:          2000000 kB\n"
                + "SReclaimable:     300000 kB\n"
                + "SwapTotal:       4000000 kB\n"
                + "SwapFree:        3500000 kB\n";
        Map<String, Long> m = ProcParsers.meminfoKb(raw);
        assertEquals(Long.valueOf(8000000L), m.get("MemTotal"));
        MemHw hw = new MemHw();
        MemHw.applyMeminfo(hw, raw);
        assertEquals(8000000L, hw.totalKb);
        assertEquals(3000000L, hw.availKb);
        assertEquals(5000000L, MemHw.usedKb(hw));
        assertEquals(3500000L, hw.swapFreeKb);
        assertEquals(62, MemHw.percent(MemHw.usedKb(hw), hw.totalKb));
    }

    @Test
    public void parsesCpuListAndStatUtilization() {
        int[] cpus = ProcParsers.cpuList("0-3,6,7");
        assertEquals(6, cpus.length);
        assertEquals(0, cpus[0]);
        assertEquals(7, cpus[5]);
        ProcParsers.CpuTimes a = ProcParsers.parseStat("cpu  100 0 50 850 0 0 0 0 0 0\n");
        ProcParsers.CpuTimes b = ProcParsers.parseStat("cpu  120 0 60 920 0 0 0 0 0 0\n");
        assertNotNull(a);
        assertNotNull(b);
        assertEquals(30, ProcParsers.cpuUtil(a, b));
    }

    @Test
    public void parsesMtkGpuStatusAndGedFormats() {
        String raw = "[GPU   OPP] Index: 0, Freq: 177000, ...\n"
                + "[GPU   OPP] Index: 1, Freq: 244000, ...\n";
        long[] freqs = ProcParsers.gpuStatusFreqsKhz(raw);
        assertEquals(2, freqs.length);
        assertEquals(177000L, freqs[0]);
        assertEquals(244000L, freqs[1]);
        assertEquals(177000L, ProcParsers.gpuStatusFreqKhz(raw));
        long[][] opps = ProcParsers.gpuStatusOpps(raw);
        assertEquals(2, opps.length);
        assertEquals(1L, opps[1][0]);
        assertEquals(244000L, opps[1][1]);
        assertEquals(42, ProcParsers.firstPercent("42"));
        assertEquals(42, ProcParsers.firstPercent("42%"));
        assertEquals(177000L, ProcParsers.lastLong("3 177000"));
        assertEquals(177000L, GpuHw.heuristicKhz(177));
        assertEquals(177000L, GpuHw.heuristicKhz(177000));
        assertEquals(177000L, GpuHw.heuristicKhz(177000000L));
    }

    @Test
    public void parsesTemperaturesAndBatteryUnits() {
        assertEquals(42.5f, ThermalHw.parseZoneTemp("42500"), 0.01f);
        assertEquals(-1f, ThermalHw.parseZoneTemp("0"), 0.01f);
        assertEquals(36.5f, BatteryHw.tempC("365"), 0.01f);
        assertEquals("4.20 V", BatteryHw.fmtMicroVolt("4200000"));
        assertEquals("1500 mA", BatteryHw.fmtMicroAmp("-1500000"));
        assertTrue(ProcParsers.numbers("177000 244000 177000").length == 2);
    }
}
