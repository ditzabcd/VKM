package com.ditz.vkm.hw;

import com.ditz.vkm.core.Sysfs;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Block device and I/O queue discovery (read-only; no erase/format/partition ops). */
public final class StorageHw {
    public static final class Dev {
        public final String name;
        public final String base;
        public final String schedulerPath;
        public final String readAheadPath;
        public String scheduler = "";
        public String[] schedulers = new String[0];
        public int readAheadKb = -1;
        public int nrRequests;
        public boolean rotational;
        public long sizeBytes;
        public String model = "";

        Dev(String name, String base) {
            this.name = name;
            this.base = base;
            this.schedulerPath = base + "/queue/scheduler";
            this.readAheadPath = base + "/queue/read_ahead_kb";
        }
    }

    public final List<Dev> devices = new ArrayList<>();

    private StorageHw() {
    }

    public static StorageHw discover() {
        StorageHw out = new StorageHw();
        List<String> names = Sysfs.list("/sys/block");
        List<Dev> found = new ArrayList<>();
        List<String> paths = new ArrayList<>();
        for (String n : names) {
            if (!n.matches("(mmcblk\\d+|sd[a-z]+|nvme\\d+n\\d+|vda|ufs.*|dm-\\d+)")) {
                continue;
            }
            String base = "/sys/block/" + n;
            Dev d = new Dev(n, base);
            found.add(d);
            for (String k : new String[]{"size", "queue/scheduler", "queue/read_ahead_kb",
                    "queue/nr_requests", "queue/rotational", "device/model"}) {
                paths.add(base + "/" + k);
            }
        }
        if (found.isEmpty()) {
            return out;
        }
        Map<String, String> data = Sysfs.readMany(paths);
        for (Dev d : found) {
            long sectors = ProcParsers.parseLong(data.get(d.base + "/size"), 0);
            d.sizeBytes = sectors * 512L;
            d.readAheadKb = (int) ProcParsers.parseLong(data.get(d.base + "/queue/read_ahead_kb"), -1);
            d.nrRequests = (int) ProcParsers.parseLong(data.get(d.base + "/queue/nr_requests"), 0);
            d.rotational = "1".equals(String.valueOf(ProcParsers.parseLong(data.get(d.base + "/queue/rotational"), 0)));
            String raw = data.get(d.base + "/queue/scheduler");
            if (raw != null) {
                List<String> avail = new ArrayList<>();
                String current = "";
                for (String tok : raw.trim().split("\\s+")) {
                    if (tok.startsWith("[") && tok.endsWith("]")) {
                        current = tok.substring(1, tok.length() - 1);
                        avail.add(current);
                    } else if (!tok.isEmpty()) {
                        avail.add(tok);
                    }
                }
                d.scheduler = current;
                d.schedulers = avail.toArray(new String[0]);
            }
            String model = data.get(d.base + "/device/model");
            d.model = model == null ? "" : model.trim();
            out.devices.add(d);
        }
        return out;
    }

    public static String fmtSize(long bytes) {
        if (bytes <= 0) {
            return "—";
        }
        double gb = bytes / 1_000_000_000.0;
        if (gb >= 1.0) {
            return String.format(Locale.US, "%.1f GB", gb);
        }
        return String.format(Locale.US, "%.0f MB", bytes / 1_000_000.0);
    }
}
