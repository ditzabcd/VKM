package com.ditz.vkm.hw;

import com.ditz.vkm.core.Sysfs;
import com.ditz.vkm.core.ValueCheck;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** MediaTek-first GPU discovery (Mali devfreq, MTK GPU sysfs, GPUFreq v2/GED). */
public final class GpuHw {
    public String name = "GPU";
    public String driver = "";
    public String model = "";
    public String base = "";
    public String curPath;
    public String minPath;
    public String maxPath;
    public String govPath;
    public String govListPath;
    public String freqListPath;
    public String utilPath;
    public boolean devfreqHz;
    public long[] freqsKhz = new long[0];
    private long[] controlFreqs = new long[0];
    public String[] governors = new String[0];
    public final String statusPath = "/proc/gpufreqv2/gpufreq_status";
    public final String gedCurPath = "/sys/kernel/ged/hal/current_freqency";
    public final String gedUtilPath = "/sys/kernel/ged/hal/gpu_utilization";
    public final String oppIndexPath = "/proc/gpufreqv2/fix_target_opp_index";
    public boolean hasStatus;
    public boolean hasGedCur;
    public boolean hasGedUtil;
    public boolean hasOppIndex;
    public long[][] opps = new long[0][];

    private GpuHw() {
    }

    public boolean discovered() {
        return !base.isEmpty();
    }

    public boolean canWriteGovernor() {
        return govPath != null && governors.length > 0;
    }

    public boolean canWriteFreq() {
        return (minPath != null || maxPath != null) && controlFreqs.length > 0;
    }

    public String[] freqValues() {
        return CpuHw.toStrArray(controlFreqs);
    }

    public String[] freqLabels() {
        String[] out = new String[controlFreqs.length];
        for (int i = 0; i < controlFreqs.length; i++) {
            out[i] = fmtFreq(devfreqHz ? controlFreqs[i] / 1000 : heuristicKhz(controlFreqs[i]));
        }
        return out;
    }

    public static String fmtFreq(long khz) {
        if (khz <= 0) {
            return "—";
        }
        if (khz >= 1000) {
            long mhz = khz / 1000;
            return mhz + " MHz";
        }
        return khz + " kHz";
    }

    public long curKhz(Map<String, String> d) {
        if (hasStatus) {
            long f = ProcParsers.gpuStatusFreqKhz(d.get(statusPath));
            if (f > 0) {
                return f;
            }
        }
        if (hasGedCur) {
            long f = ProcParsers.lastLong(d.get(gedCurPath));
            if (f > 0) {
                return heuristicKhz(f);
            }
        }
        if (curPath != null) {
            long v = ProcParsers.parseLong(d.get(curPath), -1);
            if (v > 0) {
                return devfreqHz ? v / 1000 : heuristicKhz(v);
            }
        }
        return -1;
    }

    public int utilPercent(Map<String, String> d) {
        if (utilPath == null) {
            return -1;
        }
        return ProcParsers.firstPercent(d.get(utilPath));
    }

    public static long heuristicKhz(long raw) {
        if (raw <= 0) {
            return -1;
        }
        if (raw >= 100_000_000L) {
            return raw / 1000;
        }
        if (raw >= 100_000L) {
            return raw;
        }
        return raw * 1000;
    }

    private static long[] toKhz(long[] raw, boolean hz) {
        if (hz) {
            long[] out = new long[raw.length];
            for (int i = 0; i < raw.length; i++) {
                out[i] = raw[i] / 1000;
            }
            return sortedDistinct(out);
        }
        long[] out = new long[raw.length];
        for (int i = 0; i < raw.length; i++) {
            out[i] = heuristicKhz(raw[i]);
        }
        return sortedDistinct(out);
    }

    private static long[] sortedDistinct(long[] in) {
        long[] sorted = in.clone();
        java.util.Arrays.sort(sorted);
        List<Long> uniq = new ArrayList<>();
        for (long v : sorted) {
            if (v > 0 && (uniq.isEmpty() || uniq.get(uniq.size() - 1) != v)) {
                uniq.add(v);
            }
        }
        long[] out = new long[uniq.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = uniq.get(i);
        }
        return out;
    }

    public static GpuHw discover() {
        GpuHw g = new GpuHw();
        List<String> devs = Sysfs.list("/sys/class/devfreq");
        String candidate = null;
        int score = 0;
        for (String n : devs) {
            String l = n.toLowerCase();
            int s = l.contains("mali") ? 3 : (l.contains("gpu") ? 2 : 0);
            if (s > score) {
                score = s;
                candidate = n;
            }
        }
        if (candidate != null) {
            String dir = "/sys/class/devfreq/" + candidate;
            List<String> paths = new ArrayList<>();
            for (String k : new String[]{"cur_freq", "min_freq", "max_freq", "governor",
                    "available_governors", "available_frequencies", "name", "stats/time_in_state"}) {
                paths.add(dir + "/" + k);
            }
            Map<String, String> d = Sysfs.readMany(paths);
            boolean present = d.get(dir + "/cur_freq") != null || d.get(dir + "/available_frequencies") != null
                    || d.get(dir + "/governor") != null;
            if (present) {
                g.base = dir;
                g.devfreqHz = true;
                g.curPath = d.get(dir + "/cur_freq") != null ? dir + "/cur_freq" : null;
                g.minPath = d.get(dir + "/min_freq") != null ? dir + "/min_freq" : null;
                g.maxPath = d.get(dir + "/max_freq") != null ? dir + "/max_freq" : null;
                g.govPath = d.get(dir + "/governor") != null ? dir + "/governor" : null;
                g.govListPath = d.get(dir + "/available_governors") != null ? dir + "/available_governors" : null;
                g.freqListPath = d.get(dir + "/available_frequencies") != null ? dir + "/available_frequencies" : null;
                g.name = "ARM Mali";
                String nm = d.get(dir + "/name");
                g.driver = (nm == null || nm.isEmpty()) ? "Mali devfreq" : nm;
                g.model = candidate;
                long[] raw = ValueCheck.frequencyTable(d.get(dir + "/available_frequencies"),
                        d.get(dir + "/stats/time_in_state"));
                g.controlFreqs = raw;
                g.freqsKhz = toKhz(raw, true);
                g.governors = CpuHw.splitTokens(d.get(dir + "/available_governors"));
            }
        }

        String kg = "/sys/kernel/gpu";
        List<String> kpaths = new ArrayList<>();
        for (String k : new String[]{"gpu_clock", "gpu_min_clock", "gpu_max_clock", "gpu_governor",
                "gpu_available_governor", "gpu_freq_table", "gpu_load", "gpu_busy", "gpu_model"}) {
            kpaths.add(kg + "/" + k);
        }
        Map<String, String> kd = Sysfs.readMany(kpaths);
        boolean kPresent = kd.get(kg + "/gpu_clock") != null || kd.get(kg + "/gpu_freq_table") != null
                || kd.get(kg + "/gpu_governor") != null || kd.get(kg + "/gpu_min_clock") != null;
        if (kPresent) {
            if (g.base.isEmpty()) {
                g.base = kg;
                g.devfreqHz = false;
                g.name = "ARM Mali (MTK)";
                g.driver = "MTK GPU sysfs";
                g.curPath = kd.get(kg + "/gpu_clock") != null ? kg + "/gpu_clock" : null;
                g.minPath = kd.get(kg + "/gpu_min_clock") != null ? kg + "/gpu_min_clock" : null;
                g.maxPath = kd.get(kg + "/gpu_max_clock") != null ? kg + "/gpu_max_clock" : null;
                g.govPath = kd.get(kg + "/gpu_governor") != null ? kg + "/gpu_governor" : null;
                g.govListPath = kd.get(kg + "/gpu_available_governor") != null ? kg + "/gpu_available_governor" : null;
                g.freqListPath = kd.get(kg + "/gpu_freq_table") != null ? kg + "/gpu_freq_table" : null;
                g.governors = CpuHw.splitTokens(kd.get(kg + "/gpu_available_governor"));
                g.controlFreqs = ValueCheck.frequencyTable(kd.get(kg + "/gpu_freq_table"), null);
            }
            if (g.freqsKhz.length == 0) {
                g.freqsKhz = toKhz(ValueCheck.frequencyTable(kd.get(kg + "/gpu_freq_table"), null), false);
            }
            if (g.utilPath == null) {
                if (kd.get(kg + "/gpu_load") != null) {
                    g.utilPath = kg + "/gpu_load";
                } else if (kd.get(kg + "/gpu_busy") != null) {
                    g.utilPath = kg + "/gpu_busy";
                }
            }
            String model = kd.get(kg + "/gpu_model");
            if (model != null && !model.isEmpty()) {
                g.model = model;
            }
        }

        List<String> mpaths = new ArrayList<>();
        mpaths.add(g.statusPath);
        mpaths.add(g.gedCurPath);
        mpaths.add(g.gedUtilPath);
        mpaths.add(g.oppIndexPath);
        mpaths.add("/sys/kernel/ged/hal/gpu_frequency_table");
        mpaths.add("/sys/kernel/ged/hal/gpu_freq_table");
        Map<String, String> md = Sysfs.readMany(mpaths);
        g.hasStatus = md.get(g.statusPath) != null;
        g.hasGedCur = md.get(g.gedCurPath) != null;
        g.hasGedUtil = md.get(g.gedUtilPath) != null;
        g.hasOppIndex = md.get(g.oppIndexPath) != null;
        if (g.hasStatus) {
            g.opps = ProcParsers.gpuStatusOpps(md.get(g.statusPath));
        }
        if (g.hasGedUtil) {
            g.utilPath = g.gedUtilPath;
        }
        if (g.freqsKhz.length == 0 && g.hasStatus) {
            g.freqsKhz = sortedDistinct(ProcParsers.gpuStatusFreqsKhz(md.get(g.statusPath)));
        }
        if (g.freqsKhz.length == 0) {
            long[] raw = ProcParsers.numbers(md.get("/sys/kernel/ged/hal/gpu_frequency_table"));
            if (raw.length == 0) {
                raw = ProcParsers.numbers(md.get("/sys/kernel/ged/hal/gpu_freq_table"));
            }
            g.freqsKhz = toKhz(raw, false);
        }
        if (g.base.isEmpty() && (g.hasStatus || g.hasGedCur)) {
            g.base = g.hasStatus ? "/proc/gpufreqv2" : "/sys/kernel/ged/hal";
            g.name = "ARM Mali (MTK GPUFreq)";
            g.driver = g.hasStatus ? "MTK GPUFreq v2" : "MTK GED";
        }
        return g;
    }
}
