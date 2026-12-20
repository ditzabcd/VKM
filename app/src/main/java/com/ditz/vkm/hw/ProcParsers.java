package com.ditz.vkm.hw;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure parsers for /proc and sysfs text. No Android dependencies. */
public final class ProcParsers {
    public static final class CpuTimes {
        public final long total;
        public final long idle;

        public CpuTimes(long total, long idle) {
            this.total = total;
            this.idle = idle;
        }
    }

    private static final Pattern GPU_OPP = Pattern.compile(
            "\\[GPU\\s+OPP\\][^\\n]*?(?:Index:\\s*(\\d+)[^\\n]*?)?Freq:\\s*(\\d+)");

    private ProcParsers() {
    }

    public static Map<String, Long> meminfoKb(String raw) {
        LinkedHashMap<String, Long> out = new LinkedHashMap<>();
        if (raw == null) {
            return out;
        }
        for (String line : raw.split("\\R")) {
            int idx = line.indexOf(':');
            if (idx <= 0) {
                continue;
            }
            String key = line.substring(0, idx).trim();
            String rest = line.substring(idx + 1).trim();
            int sp = rest.indexOf(' ');
            String num = sp > 0 ? rest.substring(0, sp) : rest;
            Long v = parseLong(num, Long.MIN_VALUE);
            if (v != Long.MIN_VALUE) {
                out.put(key, v);
            }
        }
        return out;
    }

    public static List<String[]> swaps(String raw) {
        List<String[]> rows = new ArrayList<>();
        if (raw == null) {
            return rows;
        }
        String[] lines = raw.split("\\R");
        for (int i = 1; i < lines.length; i++) {
            String l = lines[i].trim();
            if (l.isEmpty()) {
                continue;
            }
            rows.add(l.split("\\s+"));
        }
        return rows;
    }

    /** Parses kernel cpu lists like "0-3,6,7". */
    public static int[] cpuList(String raw) {
        if (raw == null) {
            return new int[0];
        }
        List<Integer> list = new ArrayList<>();
        for (String part : raw.trim().split(",")) {
            String p = part.trim();
            if (p.isEmpty()) {
                continue;
            }
            int dash = p.indexOf('-');
            if (dash > 0) {
                Long a = parseLong(p.substring(0, dash).trim(), Long.MIN_VALUE);
                Long b = parseLong(p.substring(dash + 1).trim(), Long.MIN_VALUE);
                if (a == null || b == null || b < a || b - a > 256) {
                    continue;
                }
                for (long i = a; i <= b; i++) {
                    list.add((int) i);
                }
            } else {
                Long v = parseLong(p, Long.MIN_VALUE);
                if (v != null && v >= 0 && v < 1024) {
                    list.add(v.intValue());
                }
            }
        }
        Collections.sort(list);
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = list.get(i);
        }
        return out;
    }

    /** Sorted distinct positive integers found in the text. */
    public static long[] numbers(String raw) {
        if (raw == null) {
            return new long[0];
        }
        List<Long> vals = new ArrayList<>();
        Matcher m = Pattern.compile("\\d+").matcher(raw);
        while (m.find()) {
            Long v = parseLong(m.group(), Long.MIN_VALUE);
            if (v != null && v > 0 && v != Long.MIN_VALUE) {
                vals.add(v);
            }
        }
        Collections.sort(vals);
        List<Long> uniq = new ArrayList<>();
        for (Long v : vals) {
            if (uniq.isEmpty() || !uniq.get(uniq.size() - 1).equals(v)) {
                uniq.add(v);
            }
        }
        long[] out = new long[uniq.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = uniq.get(i);
        }
        return out;
    }

    /** First numeric column per line (used by *_time_in_state tables). */
    public static long[] firstColumnNumbers(String raw) {
        if (raw == null) {
            return new long[0];
        }
        List<Long> vals = new ArrayList<>();
        for (String line : raw.split("\\R")) {
            String t = line.trim();
            if (t.isEmpty()) {
                continue;
            }
            String first = t.split("\\s+")[0];
            Long v = parseLong(first, Long.MIN_VALUE);
            if (v != null && v > 0) {
                vals.add(v);
            }
        }
        Collections.sort(vals);
        List<Long> uniq = new ArrayList<>();
        for (Long v : vals) {
            if (uniq.isEmpty() || !uniq.get(uniq.size() - 1).equals(v)) {
                uniq.add(v);
            }
        }
        long[] out = new long[uniq.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = uniq.get(i);
        }
        return out;
    }

    public static CpuTimes parseStat(String raw) {
        if (raw == null) {
            return null;
        }
        for (String line : raw.split("\\R")) {
            if (!line.startsWith("cpu ")) {
                continue;
            }
            String[] parts = line.trim().split("\\s+");
            if (parts.length < 5) {
                return null;
            }
            long total = 0;
            long idle = 0;
            for (int i = 1; i < parts.length; i++) {
                Long v = parseLong(parts[i], Long.MIN_VALUE);
                if (v == null || v == Long.MIN_VALUE) {
                    continue;
                }
                total += v;
                if (i == 4 || i == 5) {
                    idle += v;
                }
            }
            if (total <= 0) {
                return null;
            }
            return new CpuTimes(total, idle);
        }
        return null;
    }

    public static int cpuUtil(CpuTimes prev, CpuTimes cur) {
        if (prev == null || cur == null) {
            return -1;
        }
        long dt = cur.total - prev.total;
        long di = cur.idle - prev.idle;
        if (dt <= 0) {
            return -1;
        }
        long busy = dt - Math.max(0, di);
        long pct = Math.max(0, Math.min(100, busy * 100 / dt));
        return (int) pct;
    }

    public static long parseLong(String s, long def) {
        if (s == null) {
            return def;
        }
        try {
            String t = s.trim();
            if (t.isEmpty()) {
                return def;
            }
            Matcher m = Pattern.compile("-?\\d+").matcher(t);
            if (!m.find()) {
                return def;
            }
            return Long.parseLong(m.group());
        } catch (Exception e) {
            return def;
        }
    }

    /** Current GPU OPP frequency (kHz) reported by MTK gpufreqv2 status. */
    public static long gpuStatusFreqKhz(String raw) {
        long[] freqs = gpuStatusFreqsKhz(raw);
        return freqs.length > 0 ? freqs[0] : -1;
    }

    /** All GPU OPP frequencies (kHz) listed in MTK gpufreqv2 status. */
    public static long[] gpuStatusFreqsKhz(String raw) {
        if (raw == null) {
            return new long[0];
        }
        List<Long> vals = new ArrayList<>();
        Pattern generic = Pattern.compile("\\[GPU\\s+OPP\\][^\\n]*?Freq:\\s*(\\d+)");
        Matcher m = generic.matcher(raw);
        while (m.find()) {
            Long v = parseLong(m.group(1), Long.MIN_VALUE);
            if (v != null && v > 0) {
                vals.add(v);
            }
        }
        if (vals.isEmpty()) {
            Matcher p = GPU_OPP.matcher(raw);
            while (p.find()) {
                String f = p.group(2);
                Long v = parseLong(f, Long.MIN_VALUE);
                if (v != null && v > 0) {
                    vals.add(v);
                }
            }
        }
        long[] out = new long[vals.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = vals.get(i);
        }
        return out;
    }

    /** All (index, freq kHz) GPU OPP pairs reported by MTK gpufreqv2 status. */
    public static long[][] gpuStatusOpps(String raw) {
        java.util.ArrayList<long[]> list = new java.util.ArrayList<>();
        if (raw != null) {
            Matcher m = Pattern.compile(
                    "\\[GPU\\s+OPP\\][^\\n]*?Index:\\s*(\\d+)[^\\n]*?Freq:\\s*(\\d+)").matcher(raw);
            while (m.find()) {
                long idx = parseLong(m.group(1), -1);
                long f = parseLong(m.group(2), -1);
                if (idx >= 0 && f > 0) {
                    list.add(new long[]{idx, f});
                }
            }
        }
        return list.toArray(new long[0][]);
    }

    /** First percentage-like integer in a GED/utilization node. */
    public static int firstPercent(String raw) {
        if (raw == null) {
            return -1;
        }
        Matcher m = Pattern.compile("(\\d{1,3})").matcher(raw);
        while (m.find()) {
            int v = (int) parseLong(m.group(1), -1);
            if (v >= 0 && v <= 100) {
                return v;
            }
        }
        return -1;
    }

    /** Last numeric token of a single-line sysfs value (GED current_freqency format). */
    public static long lastLong(String raw) {
        if (raw == null) {
            return -1;
        }
        Matcher m = Pattern.compile("\\d+").matcher(raw);
        long last = -1;
        while (m.find()) {
            last = parseLong(m.group(), -1);
        }
        return last;
    }

    public static String firstLine(String raw) {
        if (raw == null) {
            return "";
        }
        String[] lines = raw.split("\\R");
        return lines.length > 0 ? lines[0].trim() : "";
    }
}
