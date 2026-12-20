package com.ditz.vkm.hw;

import com.ditz.vkm.core.Sysfs;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Thermal zone discovery and safe temperature parsing. */
public final class ThermalHw {
    public static final class Zone {
        public final String id;
        public final String type;
        public final String tempPath;
        public float tempC;

        Zone(String id, String type, String tempPath, float tempC) {
            this.id = id;
            this.type = type;
            this.tempPath = tempPath;
            this.tempC = tempC;
        }
    }

    private static final Pattern NON_TEMP = Pattern.compile(
            "(?i)(bcl|ibat|vbat|ocp|ibat|vbat|current|voltage|limit|level)");

    public final List<Zone> zones = new ArrayList<>();
    public final String sconfigPath = "/sys/class/thermal/thermal_message/sconfig";
    public boolean hasSconfig;
    public String batteryTempPath = "";

    private ThermalHw() {
    }

    public static ThermalHw discover(BatteryHw battery) {
        ThermalHw t = new ThermalHw();
        List<String> names = Sysfs.list("/sys/class/thermal");
        List<String> dirs = new ArrayList<>();
        List<String> paths = new ArrayList<>();
        for (String n : names) {
            if (!n.matches("thermal_zone\\d+")) {
                continue;
            }
            String d = "/sys/class/thermal/" + n;
            dirs.add(d);
            paths.add(d + "/type");
            paths.add(d + "/temp");
        }
        Map<String, String> data = Sysfs.readMany(paths);
        for (String d : dirs) {
            String type = data.get(d + "/type");
            if (type == null || type.trim().isEmpty() || NON_TEMP.matcher(type).find()) {
                continue;
            }
            float c = parseZoneTemp(data.get(d + "/temp"));
            if (c < -40 || c > 150) {
                continue;
            }
            String id = d.substring(d.lastIndexOf('/') + 1);
            t.zones.add(new Zone(id, type.trim(), d + "/temp", c));
        }
        t.hasSconfig = Sysfs.exists(t.sconfigPath);
        if (battery != null && battery.tempPath != null) {
            t.batteryTempPath = battery.tempPath;
        }
        return t;
    }

    public static float parseZoneTemp(String raw) {
        long v = ProcParsers.parseLong(raw, Long.MIN_VALUE);
        if (v == Long.MIN_VALUE || v == 0) {
            return -1;
        }
        return v > 1000 ? v / 1000f : v;
    }

    public void update(Map<String, String> data) {
        for (Zone z : zones) {
            float c = parseZoneTemp(data.get(z.tempPath));
            if (c >= -40 && c <= 150) {
                z.tempC = c;
            }
        }
    }

    public float maxTemp(Map<String, String> data, String... keys) {
        float max = -1;
        for (Zone z : zones) {
            String lower = z.type.toLowerCase(Locale.US);
            boolean match = keys == null || keys.length == 0;
            if (!match) {
                for (String k : keys) {
                    if (lower.contains(k)) {
                        match = true;
                        break;
                    }
                }
            }
            if (!match) {
                continue;
            }
            float c = parseZoneTemp(data.get(z.tempPath));
            if (c > max) {
                max = c;
            }
        }
        return max;
    }

    public float cpuTempC(Map<String, String> data) {
        float v = maxTemp(data, "cpu", "tscpu", "soc", "cluster");
        if (v > 0) {
            return v;
        }
        return maxTemp(data, "ap", "skin", "board", "thermal");
    }

    public float gpuTempC(Map<String, String> data) {
        return maxTemp(data, "gpu", "mali");
    }

    public float hottestC(Map<String, String> data) {
        return maxTemp(data);
    }

    public static String fmt(float c) {
        if (c <= 0) {
            return "—";
        }
        return String.format(Locale.US, "%.1f °C", c);
    }
}
