package com.ditz.vkm.device;

import com.ditz.vkm.sysfs.NodeAccess;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Reads thermal zones exposed by the platform; no sensor is ever written. */
public final class ThermalManager {

    public static final class Zone {
        public final String type;
        public final String path;
        public double celsius = Double.NaN;

        Zone(String type, String path) {
            this.type = type;
            this.path = path;
        }
    }

    private ThermalManager() {
    }

    public static List<Zone> zones(NodeAccess access) {
        List<Zone> zones = new ArrayList<>();
        File root = new File("/sys/class/thermal");
        File[] entries = root.listFiles();
        if (entries == null) {
            return zones;
        }
        for (File entry : entries) {
            if (!entry.getName().startsWith("thermal_zone")) {
                continue;
            }
            String type = access.read(entry.getAbsolutePath() + "/type");
            if (type == null || type.trim().isEmpty()) {
                continue;
            }
            Zone zone = new Zone(type.trim(), entry.getAbsolutePath());
            String raw = access.read(zone.path + "/temp");
            if (raw != null) {
                zone.celsius = toCelsius(raw);
            }
            zones.add(zone);
        }
        zones.sort(Comparator.comparing(z -> z.type));
        return zones;
    }

    /** CPU temperature: first zone whose type looks like a SoC/CPU cluster. */
    public static double cpuTemperature(List<Zone> zones) {
        for (Zone zone : zones) {
            String type = zone.type.toLowerCase(Locale.US);
            if (type.contains("gpu") || type.contains("battery") || type.contains("charger")) {
                continue;
            }
            if (type.contains("cpu") || type.contains("soc") || type.contains("ap-")
                    || type.contains("cluster") || type.contains("tsens")) {
                if (!Double.isNaN(zone.celsius)) {
                    return zone.celsius;
                }
            }
        }
        return Double.NaN;
    }

    public static double toCelsius(String raw) {
        if (raw == null) {
            return Double.NaN;
        }
        try {
            double value = Double.parseDouble(raw.trim());
            if (Math.abs(value) > 1000) {
                value /= 1000.0;
            }
            if (value < -40 || value > 200) {
                return Double.NaN;
            }
            return value;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
