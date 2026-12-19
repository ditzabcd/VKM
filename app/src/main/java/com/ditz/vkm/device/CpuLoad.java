package com.ditz.vkm.device;

import com.ditz.vkm.sysfs.NodeAccess;
import com.ditz.vkm.util.ProcFiles;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Per-core CPU load computed from two /proc/stat samples. */
public final class CpuLoad {

    private long[] previousTotal = new long[0];
    private long[] previousIdle = new long[0];

    public double totalPercent = -1;
    public double[] corePercent = new double[0];

    private static final Pattern CPU_LINE =
            Pattern.compile("^cpu(\\d+)\\s+(.*)$");

    /** Samples /proc/stat; the first call only primes the baseline. */
    public void sample() {
        String stat = ProcFiles.readAll("/proc/stat");
        if (stat == null) {
            return;
        }
        int cores = 0;
        long aggregateTotal = 0;
        long aggregateIdle = 0;
        long[] totals = new long[32];
        long[] idles = new long[32];
        for (String line : stat.split("\n")) {
            Matcher matcher = CPU_LINE.matcher(line);
            if (!matcher.matches()) {
                continue;
            }
            int index;
            try {
                index = Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException e) {
                continue;
            }
            if (index >= totals.length) {
                continue;
            }
            String[] fields = matcher.group(2).trim().split("\\s+");
            long total = 0;
            for (int i = 0; i < fields.length && i < 8; i++) {
                total += parse(fields[i]);
            }
            long idle = parse(fields.length > 3 ? fields[3] : "0")
                    + parse(fields.length > 4 ? fields[4] : "0");
            totals[index] = total;
            idles[index] = idle;
            aggregateTotal += total;
            aggregateIdle += idle;
            cores = Math.max(cores, index + 1);
        }
        if (cores == 0) {
            return;
        }
        if (previousTotal.length == cores) {
            totalPercent = deltaPercent(aggregateTotal - sum(previousTotal, cores),
                    aggregateIdle - sum(previousIdle, cores));
            double[] perCore = new double[cores];
            for (int i = 0; i < cores; i++) {
                perCore[i] = deltaPercent(totals[i] - previousTotal[i], idles[i] - previousIdle[i]);
            }
            corePercent = perCore;
        }
        previousTotal = java.util.Arrays.copyOf(totals, cores);
        previousIdle = java.util.Arrays.copyOf(idles, cores);
    }

    private static double deltaPercent(long totalDelta, long idleDelta) {
        if (totalDelta <= 0) {
            return -1;
        }
        double busy = totalDelta - Math.max(0, idleDelta);
        return Math.max(0, Math.min(100, busy * 100.0 / totalDelta));
    }

    private static long sum(long[] values, int count) {
        long sum = 0;
        for (int i = 0; i < count; i++) {
            sum += values[i];
        }
        return sum;
    }

    private static long parse(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static String readUptime(NodeAccess access) {
        String raw = access.read("/proc/uptime");
        if (raw == null) {
            raw = ProcFiles.firstLine("/proc/uptime");
        }
        if (raw == null) {
            return "—";
        }
        int space = raw.indexOf(' ');
        String seconds = space > 0 ? raw.substring(0, space) : raw;
        try {
            return com.ditz.vkm.util.Fmt.uptime((long) Double.parseDouble(seconds));
        } catch (NumberFormatException e) {
            return "—";
        }
    }
}
