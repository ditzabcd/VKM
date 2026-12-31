package com.ditz.vkm.core;

import java.util.Arrays;
import java.util.Map;

public final class ControlPolicy {
    private ControlPolicy() {
    }

    public static String validate(String path, String value, SafeConfig.Backend io,
                                  Map<String, String> target) {
        if (!Sysfs.writablePath(path) || !ValueCheck.safeValue(value)) {
            return "Unsafe path or value";
        }
        String dir = path.substring(0, path.lastIndexOf('/'));
        String node = path.substring(path.lastIndexOf('/') + 1);
        boolean cpu = dir.matches("/sys/devices/system/cpu/cpufreq/policy[0-9]+");
        boolean gpu = dir.matches("(?i)/sys/class/devfreq/[A-Za-z0-9_.:@+-]*(?:gpu|mali)[A-Za-z0-9_.:@+-]*");
        boolean legacyGpu = dir.equals("/sys/kernel/gpu");
        if (cpu || gpu || legacyGpu) {
            if (node.equals(cpu ? "scaling_governor" : legacyGpu ? "gpu_governor" : "governor")) {
                return choice(value, io.read(dir + (cpu ? "/scaling_available_governors"
                        : legacyGpu ? "/gpu_available_governor" : "/available_governors")));
            }
            String min = cpu ? "scaling_min_freq" : legacyGpu ? "gpu_min_clock" : "min_freq";
            String max = cpu ? "scaling_max_freq" : legacyGpu ? "gpu_max_clock" : "max_freq";
            if (node.equals(min) || node.equals(max)) {
                long[] offered = ValueCheck.frequencyTable(
                        io.read(dir + (cpu ? "/scaling_available_frequencies"
                                : legacyGpu ? "/gpu_freq_table" : "/available_frequencies")),
                        legacyGpu ? null : io.read(dir + "/stats/time_in_state"));
                Long a = ValueCheck.parseLong(value);
                if (a == null || (gpu ? a < 0 : a <= 0)
                        || (a > 0 && Arrays.binarySearch(offered, a) < 0)) {
                    return "Frequency not offered by driver";
                }
                String other = dir + "/" + (node.equals(min) ? max : min);
                Long b = ValueCheck.parseLong(target.containsKey(other) ? target.get(other) : io.read(other));
                if (b == null || (gpu ? b < 0 : b <= 0)
                        || (a > 0 && b > 0 && (node.equals(min) ? a > b : a < b))) {
                    return "Minimum must not exceed maximum";
                }
                if (cpu) {
                    Long low = ValueCheck.parseLong(io.read(dir + "/cpuinfo_min_freq"));
                    Long high = ValueCheck.parseLong(io.read(dir + "/cpuinfo_max_freq"));
                    if ((low != null && low > 0 && a < low)
                            || (high != null && high > 0 && a > high)) {
                        return "Frequency outside driver limits";
                    }
                }
                return null;
            }
        }
        if (path.equals("/proc/sys/vm/swappiness")) {
            return ValueCheck.validateIntRange(value, 0, 200);
        }
        if (path.equals("/proc/sys/vm/vfs_cache_pressure")) {
            return ValueCheck.validateIntRange(value, 1, 1000);
        }
        if (path.equals("/proc/sys/vm/dirty_ratio") || path.equals("/proc/sys/vm/dirty_background_ratio")) {
            return ValueCheck.validateIntRange(value, 0, 100);
        }
        if (path.equals("/proc/sys/net/ipv4/tcp_congestion_control")) {
            return choice(value, io.read("/proc/sys/net/ipv4/tcp_available_congestion_control"));
        }
        if (dir.matches("/sys/block/[A-Za-z0-9_-]+/queue")) {
            if (node.equals("scheduler")) {
                return choice(value, io.read(path));
            }
            if (node.equals("read_ahead_kb")) {
                return ValueCheck.validateIntRange(value, 0, 65536);
            }
        }
        if (dir.matches("/sys/class/backlight/[A-Za-z0-9_.:@+-]+") && node.equals("brightness")) {
            Long max = ValueCheck.parseLong(io.read(dir + "/max_brightness"));
            return max == null || max <= 0 ? "Driver brightness limit unavailable"
                    : ValueCheck.validateIntRange(value, 1, max);
        }
        if (dir.matches("/sys/class/power_supply/[A-Za-z0-9_.:@+-]+")) {
            if (node.equals("charge_control_end_threshold")) {
                return ValueCheck.validateIntRange(value, 1, 100);
            }
            if (node.equals("charging_enabled")) {
                return ValueCheck.validateIntRange(value, 0, 1);
            }
        }
        return "No validated write contract; read-only";
    }

    private static String choice(String value, String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "Driver choices unavailable";
        }
        return ValueCheck.validateOneOf(value,
                Arrays.asList(raw.replace("[", "").replace("]", "").trim().split("\\s+")));
    }
}
