package com.ditz.vkm.device;

import com.ditz.vkm.sysfs.NodeAccess;
import com.ditz.vkm.sysfs.NodeSpec;
import com.ditz.vkm.util.ProcFiles;

import java.util.ArrayList;
import java.util.List;

/** /proc/meminfo and zram reader plus the vm tunables the kernel exposes. */
public final class MemoryManager {

    public static final class Snapshot {
        public long totalKb;
        public long availableKb;
        public long cachedKb;
        public long swapTotalKb;
        public long swapFreeKb;
        public long zramDisksizeBytes;
        public String zramAlgorithm = "";
        public long zramUsedBytes;
        public String zramState = "";
    }

    private MemoryManager() {
    }

    public static Snapshot read(NodeAccess access) {
        Snapshot snapshot = new Snapshot();
        String meminfo = ProcFiles.readAll("/proc/meminfo");
        if (meminfo != null) {
            for (String line : meminfo.split("\n")) {
                int colon = line.indexOf(':');
                if (colon <= 0) {
                    continue;
                }
                String key = line.substring(0, colon).trim();
                long kb = parseKb(line.substring(colon + 1));
                switch (key) {
                    case "MemTotal":
                        snapshot.totalKb = kb;
                        break;
                    case "MemAvailable":
                        snapshot.availableKb = kb;
                        break;
                    case "Cached":
                        snapshot.cachedKb = kb;
                        break;
                    case "SwapTotal":
                        snapshot.swapTotalKb = kb;
                        break;
                    case "SwapFree":
                        snapshot.swapFreeKb = kb;
                        break;
                    default:
                        break;
                }
            }
        }
        if (snapshot.availableKb == 0) {
            snapshot.availableKb = parseKb(ProcFiles.readAll("/proc/meminfo"));
        }
        String disksize = access.read("/sys/block/zram0/disksize");
        if (disksize != null) {
            snapshot.zramDisksizeBytes = parseLong(disksize, 0);
            String algorithm = access.read("/sys/block/zram0/comp_algorithm");
            if (algorithm != null) {
                snapshot.zramAlgorithm = algorithm.replaceAll("[\\[\\]]", "").trim();
            }
            snapshot.zramUsedBytes = parseLong(
                    access.read("/sys/block/zram0/mem_used_total"), 0);
            snapshot.zramState = access.read("/sys/block/zram0/initstate");
            if (snapshot.zramState == null) {
                snapshot.zramState = "";
            }
        }
        return snapshot;
    }

    /** Tunables, each present only when the kernel exposes the node. */
    public static List<NodeSpec> specs(NodeAccess access) {
        List<NodeSpec> specs = new ArrayList<>();
        addInt(access, specs, "vm.swappiness", "Swappiness",
                "/proc/sys/vm/swappiness", 0, 200);
        addInt(access, specs, "vm.vfs_cache_pressure", "VFS cache pressure",
                "/proc/sys/vm/vfs_cache_pressure", 0, 1000);
        addInt(access, specs, "vm.dirty_ratio", "Dirty ratio",
                "/proc/sys/vm/dirty_ratio", 0, 100);
        addInt(access, specs, "vm.dirty_background_ratio", "Dirty background ratio",
                "/proc/sys/vm/dirty_background_ratio", 0, 100);
        return specs;
    }

    private static void addInt(NodeAccess access, List<NodeSpec> specs, String id,
                               String label, String path, long min, long max) {
        if (access.exists(path)) {
            specs.add(NodeSpec.integer(id, label, path, min, max, "%", true));
        }
    }

    private static long parseKb(String value) {
        if (value == null) {
            return 0;
        }
        String trimmed = value.trim();
        int space = trimmed.indexOf(' ');
        if (space > 0) {
            trimmed = trimmed.substring(0, space);
        }
        return parseLong(trimmed, 0);
    }

    private static long parseLong(String value, long fallback) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
