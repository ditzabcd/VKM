package com.ditz.vkm.util;

import java.util.Locale;

/** Small formatting helpers; no state, no allocation tricks needed. */
public final class Fmt {

    private Fmt() {
    }

    public static String bytes(long value) {
        if (value <= 0) {
            return "0 B";
        }
        double v = value;
        String[] units = {"B", "KB", "MB", "GB", "TB"};
        int unit = 0;
        while (v >= 1024.0 && unit < units.length - 1) {
            v /= 1024.0;
            unit++;
        }
        if (unit == 0) {
            return value + " B";
        }
        return String.format(Locale.US, "%.2f %s", v, units[unit]);
    }

    public static String memKb(long kb) {
        return bytes(kb * 1024L);
    }

    /** Formats a frequency given in Hz as GHz/MHz. */
    public static String hz(long hz) {
        if (hz <= 0) {
            return "—";
        }
        if (hz >= 1_000_000_000L) {
            return String.format(Locale.US, "%.2f GHz", hz / 1_000_000_000.0);
        }
        return String.format(Locale.US, "%d MHz", Math.round(hz / 1_000_000.0));
    }

    /** Formats a frequency given in kHz. */
    public static String khz(long khz) {
        return hz(khz * 1000L);
    }

    public static String temp(double celsius) {
        if (Double.isNaN(celsius)) {
            return "—";
        }
        return String.format(Locale.US, "%.1f °C", celsius);
    }

    public static String millicelsius(long milliCelsius) {
        return temp(milliCelsius / 1000.0);
    }

    public static String percent(double value) {
        if (value < 0 || Double.isNaN(value)) {
            return "—";
        }
        return String.format(Locale.US, "%.0f%%", value);
    }

    public static String uptime(long seconds) {
        if (seconds <= 0) {
            return "—";
        }
        long days = seconds / 86400;
        long hours = (seconds % 86400) / 3600;
        long minutes = (seconds % 3600) / 60;
        if (days > 0) {
            return days + "d " + hours + "h " + minutes + "m";
        }
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        return minutes + "m";
    }

    public static String signed(long value, String unit) {
        return (value > 0 ? "+" : "") + value + " " + unit;
    }

    public static String orUnknown(String value) {
        return value == null || value.trim().isEmpty() ? "—" : value.trim();
    }

    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", " ");
    }
}
