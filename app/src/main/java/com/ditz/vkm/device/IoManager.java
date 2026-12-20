package com.ditz.vkm.device;

import com.ditz.vkm.sysfs.NodeAccess;
import com.ditz.vkm.sysfs.NodeSpec;
import com.ditz.vkm.util.Fmt;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Block device queue discovery. Read-only information plus two safe tunables. */
public final class IoManager {

    public static final class Device {
        public final String name;
        public final long sectors;
        public String scheduler = "";
        public String readAheadKb = "";
        public NodeSpec schedulerSpec;
        public NodeSpec readAheadSpec;

        Device(String name, long sectors) {
            this.name = name;
            this.sectors = sectors;
        }

        public String sizeText() {
            return Fmt.bytes(sectors * 512L);
        }
    }

    private static final List<String> SKIP = Arrays.asList("loop", "ram", "zram");

    private IoManager() {
    }

    public static List<Device> devices(NodeAccess access) {
        List<Device> devices = new ArrayList<>();
        File root = new File("/sys/block");
        File[] entries = root.listFiles();
        if (entries == null) {
            return devices;
        }
        for (File entry : entries) {
            String name = entry.getName();
            boolean skip = false;
            for (String prefix : SKIP) {
                if (name.startsWith(prefix)) {
                    skip = true;
                    break;
                }
            }
            if (skip) {
                continue;
            }
            String queue = "/sys/block/" + name + "/queue";
            String rawScheduler = access.read(queue + "/scheduler");
            String rawReadAhead = access.read(queue + "/read_ahead_kb");
            if (rawScheduler == null && rawReadAhead == null) {
                continue;
            }
            Device device = new Device(name,
                    parseLong(access.read("/sys/block/" + name + "/size"), 0));
            if (rawScheduler != null) {
                String[] tokens = rawScheduler.trim().split("\\s+");
                List<String> schedulers = new ArrayList<>();
                for (String token : tokens) {
                    String cleaned = token.replace("[", "").replace("]", "");
                    if (cleaned.isEmpty()) {
                        continue;
                    }
                    schedulers.add(cleaned);
                    if (token.startsWith("[")) {
                        device.scheduler = cleaned;
                    }
                }
                if (!schedulers.isEmpty()) {
                    device.schedulerSpec = NodeSpec.choice("io." + name + ".scheduler",
                            "Scheduler", queue + "/scheduler", schedulers, true);
                }
            }
            if (rawReadAhead != null) {
                device.readAheadKb = rawReadAhead.trim();
                device.readAheadSpec = NodeSpec.integer("io." + name + ".read_ahead",
                        "Read ahead", queue + "/read_ahead_kb", 0, 8192, "KB", true);
            }
            devices.add(device);
        }
        return devices;
    }

    /** Returns the bracketed active scheduler out of "[mq-deadline] none". */
    public static String currentScheduler(String raw) {
        if (raw == null) {
            return "";
        }
        for (String token : raw.trim().split("\\s+")) {
            if (token.startsWith("[")) {
                return token.replace("[", "").replace("]", "");
            }
        }
        return raw.trim();
    }

    private static long parseLong(String value, long fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
