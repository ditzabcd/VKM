package com.ditz.vkm.hw;

import com.ditz.vkm.core.Sysfs;

import java.util.Map;

/** Memory information and vm sysctl paths. */
public final class MemHw {
    public long totalKb;
    public long availKb;
    public long cachedKb;
    public long buffersKb;
    public long swapTotalKb;
    public long swapFreeKb;
    public boolean hasZram;
    public String zramBase = "";
    public boolean hasPressure;
    public final String meminfoPath = "/proc/meminfo";
    public final String swapsPath = "/proc/swaps";
    public final String pressurePath = "/proc/pressure/memory";
    public final String swappinessPath = "/proc/sys/vm/swappiness";
    public final String vfsCachePath = "/proc/sys/vm/vfs_cache_pressure";
    public final String dirtyRatioPath = "/proc/sys/vm/dirty_ratio";
    public final String dirtyBgPath = "/proc/sys/vm/dirty_background_ratio";

    MemHw() {
    }

    public static MemHw discover() {
        MemHw m = new MemHw();
        m.hasZram = Sysfs.exists("/sys/block/zram0");
        if (m.hasZram) {
            m.zramBase = "/sys/block/zram0";
        }
        m.hasPressure = Sysfs.exists(m.pressurePath);
        return m;
    }

    public static void applyMeminfo(MemHw m, String raw) {
        Map<String, Long> info = ProcParsers.meminfoKb(raw);
        m.totalKb = val(info, "MemTotal");
        m.availKb = val(info, "MemAvailable");
        if (m.availKb == 0) {
            long free = val(info, "MemFree");
            m.availKb = free + val(info, "Cached") + val(info, "Buffers");
        }
        m.cachedKb = val(info, "Cached") + val(info, "SReclaimable");
        m.buffersKb = val(info, "Buffers");
        m.swapTotalKb = val(info, "SwapTotal");
        m.swapFreeKb = val(info, "SwapFree");
    }

    private static long val(Map<String, Long> m, String key) {
        Long v = m.get(key);
        return v == null ? 0 : v;
    }

    public static long usedKb(MemHw m) {
        return Math.max(0, m.totalKb - Math.max(0, m.availKb));
    }

    public static String gb(long kb) {
        if (kb <= 0) {
            return "0 GB";
        }
        return String.format(java.util.Locale.US, "%.2f GB", kb / 1048576.0);
    }

    public static String mb(long kb) {
        if (kb <= 0) {
            return "0 MB";
        }
        return String.format(java.util.Locale.US, "%.0f MB", kb / 1024.0);
    }

    public static int percent(long part, long total) {
        if (total <= 0) {
            return 0;
        }
        return (int) Math.max(0, Math.min(100, part * 100 / total));
    }
}
