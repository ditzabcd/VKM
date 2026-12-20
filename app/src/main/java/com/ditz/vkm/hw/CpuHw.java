package com.ditz.vkm.hw;

import com.ditz.vkm.core.Sysfs;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** CPU topology and cpufreq discovery. */
public final class CpuHw {
    public static final class Cluster {
        public final int policy;
        public final int[] cpus;
        public final String dir;
        public String driver = "";
        public String governor = "";
        public String[] governors = new String[0];
        public long[] freqsKhz = new long[0];
        public long curKhz;
        public long minKhz;
        public long maxKhz;

        Cluster(int policy, int[] cpus, String dir) {
            this.policy = policy;
            this.cpus = cpus;
            this.dir = dir;
        }
    }

    public final List<Cluster> clusters = new ArrayList<>();
    public String scalingDriver = "";

    private CpuHw() {
    }

    public static CpuHw discover() {
        CpuHw out = new CpuHw();
        String base = "/sys/devices/system/cpu/cpufreq";
        List<String> names = Sysfs.list(base);
        List<String> paths = new ArrayList<>();
        List<Integer> policies = new ArrayList<>();
        for (String n : names) {
            if (n.startsWith("policy") && n.substring(6).matches("\\d+")) {
                int id = Integer.parseInt(n.substring(6));
                policies.add(id);
                String d = base + "/" + n;
                for (String k : new String[]{"related_cpus", "affected_cpus", "scaling_available_frequencies",
                        "scaling_driver", "scaling_available_governors", "scaling_governor",
                        "scaling_cur_freq", "scaling_min_freq", "scaling_max_freq", "stats/time_in_state"}) {
                    paths.add(d + "/" + k);
                }
            }
        }
        if (policies.isEmpty()) {
            return out;
        }
        Map<String, String> byPath = Sysfs.readMany(paths);
        java.util.Collections.sort(policies);
        for (int id : policies) {
            String d = base + "/policy" + id;
            int[] cpus = ProcParsers.cpuList(byPath.get(d + "/related_cpus"));
            if (cpus.length == 0) {
                cpus = ProcParsers.cpuList(byPath.get(d + "/affected_cpus"));
            }
            if (cpus.length == 0) {
                cpus = new int[]{id};
            }
            Cluster c = new Cluster(id, cpus, d);
            c.driver = nvl(byPath.get(d + "/scaling_driver"), "");
            c.governor = nvl(byPath.get(d + "/scaling_governor"), "");
            c.governors = splitTokens(byPath.get(d + "/scaling_available_governors"));
            long[] freqs = ProcParsers.numbers(byPath.get(d + "/scaling_available_frequencies"));
            if (freqs.length == 0) {
                freqs = ProcParsers.firstColumnNumbers(byPath.get(d + "/stats/time_in_state"));
            }
            c.curKhz = ProcParsers.parseLong(byPath.get(d + "/scaling_cur_freq"), 0);
            c.minKhz = ProcParsers.parseLong(byPath.get(d + "/scaling_min_freq"), 0);
            c.maxKhz = ProcParsers.parseLong(byPath.get(d + "/scaling_max_freq"), 0);
            if (freqs.length == 0) {
                List<Long> tmp = new ArrayList<>();
                if (c.minKhz > 0) {
                    tmp.add(c.minKhz);
                }
                if (c.curKhz > 0 && !tmp.contains(c.curKhz)) {
                    tmp.add(c.curKhz);
                }
                if (c.maxKhz > 0 && !tmp.contains(c.maxKhz)) {
                    tmp.add(c.maxKhz);
                }
                tmp.sort(Long::compareTo);
                freqs = new long[tmp.size()];
                for (int i = 0; i < freqs.length; i++) {
                    freqs[i] = tmp.get(i);
                }
            }
            c.freqsKhz = freqs;
            if (out.scalingDriver.isEmpty()) {
                out.scalingDriver = c.driver;
            }
            out.clusters.add(c);
        }
        return out;
    }

    public Cluster clusterOf(int cpu) {
        for (Cluster c : clusters) {
            for (int x : c.cpus) {
                if (x == cpu) {
                    return c;
                }
            }
        }
        return null;
    }

    public int coreCount() {
        int n = 0;
        for (Cluster c : clusters) {
            n += c.cpus.length;
        }
        return n;
    }

    public String topologySummary() {
        if (clusters.isEmpty()) {
            return "Unavailable";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < clusters.size(); i++) {
            Cluster c = clusters.get(i);
            if (i > 0) {
                sb.append(" + ");
            }
            sb.append(c.cpus.length).append("x ");
            if (c.freqsKhz.length > 0) {
                sb.append(c.freqsKhz[c.freqsKhz.length - 1] / 1000).append(" MHz");
            } else {
                sb.append("? MHz");
            }
        }
        return sb.toString();
    }

    public static String mhz(long khz) {
        if (khz <= 0) {
            return "—";
        }
        return (khz / 1000) + " MHz";
    }

    public static String[] splitTokens(String raw) {
        if (raw == null) {
            return new String[0];
        }
        String t = raw.trim();
        if (t.isEmpty()) {
            return new String[0];
        }
        String[] parts = t.split("\\s+");
        List<String> ok = new ArrayList<>();
        for (String p : parts) {
            if (!p.isEmpty()) {
                ok.add(p);
            }
        }
        return ok.toArray(new String[0]);
    }

    private static String nvl(String s, String def) {
        return s == null ? def : s;
    }

    public static String[] toStrArray(long[] v) {
        String[] out = new String[v.length];
        for (int i = 0; i < v.length; i++) {
            out[i] = String.valueOf(v[i]);
        }
        return out;
    }

    public static String[] toStrArray(int[] v) {
        String[] out = new String[v.length];
        for (int i = 0; i < v.length; i++) {
            out[i] = String.valueOf(v[i]);
        }
        return out;
    }
}
