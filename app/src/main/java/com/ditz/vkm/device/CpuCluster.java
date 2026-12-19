package com.ditz.vkm.device;

import com.ditz.vkm.sysfs.NodeAccess;
import com.ditz.vkm.sysfs.NodeSpec;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** One cpufreq policy (a hardware cluster) discovered from the device. */
public final class CpuCluster {

    public final String name;
    public final String policyDir;
    public final int firstCpu;
    public final int coreCount;
    public final List<Long> freqsKhz;
    public final String scalingDriver;
    public final NodeSpec governorSpec;
    public final NodeSpec minSpec;
    public final NodeSpec maxSpec;

    public long currentKhz;
    public long minKhz;
    public long maxKhz;
    public String governor = "—";
    public int onlineCores;

    CpuCluster(String name, String policyDir, int firstCpu, int coreCount,
               List<Long> freqsKhz, String scalingDriver,
               NodeSpec governorSpec, NodeSpec minSpec, NodeSpec maxSpec) {
        this.name = name;
        this.policyDir = policyDir;
        this.firstCpu = firstCpu;
        this.coreCount = coreCount;
        this.freqsKhz = freqsKhz;
        this.scalingDriver = scalingDriver;
        this.governorSpec = governorSpec;
        this.minSpec = minSpec;
        this.maxSpec = maxSpec;
    }

    public void refresh(NodeAccess access) {
        Long cur = readLong(access, policyDir + "/scaling_cur_freq");
        currentKhz = cur == null ? 0 : cur;
        Long min = readLong(access, policyDir + "/scaling_min_freq");
        if (min != null) {
            minKhz = min;
        }
        Long max = readLong(access, policyDir + "/scaling_max_freq");
        if (max != null) {
            maxKhz = max;
        }
        String gov = access.read(policyDir + "/scaling_governor");
        if (gov != null && !gov.isEmpty()) {
            governor = gov;
        }
        int online = 0;
        for (int cpu = firstCpu; cpu < firstCpu + coreCount; cpu++) {
            if (cpu == 0) {
                online++;
                continue;
            }
            String value = access.read("/sys/devices/system/cpu/cpu" + cpu + "/online");
            if (value == null || "1".equals(value)) {
                online++;
            }
        }
        onlineCores = online;
    }

    private static Long readLong(NodeAccess access, String path) {
        String value = access.read(path);
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static List<CpuCluster> discover(NodeAccess access) {
        List<CpuCluster> clusters = new ArrayList<>();
        File root = new File("/sys/devices/system/cpu/cpufreq");
        File[] entries = root.listFiles();
        if (entries != null) {
            Arrays.sort(entries, Comparator.comparing(File::getName));
            for (File entry : entries) {
                if (!entry.getName().startsWith("policy") || !entry.isDirectory()) {
                    continue;
                }
                CpuCluster cluster = build(access, entry);
                if (cluster != null) {
                    clusters.add(cluster);
                }
            }
        }
        if (clusters.isEmpty()) {
            File fallback = new File("/sys/devices/system/cpu/cpu0/cpufreq");
            if (fallback.isDirectory()) {
                CpuCluster cluster = build(access, fallback);
                if (cluster != null) {
                    clusters.add(cluster);
                }
            }
        }
        clusters.sort(Comparator.comparingInt(c -> c.firstCpu));
        int index = 1;
        List<CpuCluster> named = new ArrayList<>(clusters.size());
        for (CpuCluster cluster : clusters) {
            String range = cluster.coreCount > 1
                    ? cluster.firstCpu + "-" + (cluster.firstCpu + cluster.coreCount - 1)
                    : String.valueOf(cluster.firstCpu);
            named.add(new CpuCluster("Cluster " + index++ + " · CPU" + range,
                    cluster.policyDir, cluster.firstCpu, cluster.coreCount, cluster.freqsKhz,
                    cluster.scalingDriver, cluster.governorSpec, cluster.minSpec,
                    cluster.maxSpec));
        }
        return named;
    }

    private static CpuCluster build(NodeAccess access, File dir) {
        String base = dir.getAbsolutePath();
        String cpus = access.read(base + "/related_cpus");
        if (cpus == null || cpus.trim().isEmpty()) {
            cpus = access.read(base + "/affected_cpus");
        }
        int first = 0;
        int count = 1;
        if (cpus != null && !cpus.trim().isEmpty()) {
            List<Integer> parsed = parseCpuList(cpus);
            if (parsed.isEmpty()) {
                return null;
            }
            first = Collections.min(parsed);
            count = Collections.max(parsed) - first + 1;
        }
        List<Long> freqs = parseFreqs(access.read(base + "/scaling_available_frequencies"));
        if (freqs.isEmpty()) {
            freqs = parseFreqs(access.read(base + "/cpuinfo_max_freq"));
        }
        if (freqs.isEmpty()) {
            return null;
        }
        Collections.sort(freqs);
        List<String> freqStrings = new ArrayList<>(freqs.size());
        for (Long freq : freqs) {
            freqStrings.add(String.valueOf(freq));
        }

        String[] governors = split(access.read(base + "/scaling_available_governors"));
        long lowest = freqs.get(0);
        long highest = freqs.get(freqs.size() - 1);

        NodeSpec governor = access.exists(base + "/scaling_governor")
                ? NodeSpec.choice(first + ".governor", "Governor",
                base + "/scaling_governor", Arrays.asList(governors), true)
                : null;
        NodeSpec min = access.exists(base + "/scaling_min_freq")
                ? NodeSpec.integer(first + ".min", "Min frequency", base + "/scaling_min_freq",
                lowest, highest, freqStrings, "kHz", true)
                : null;
        NodeSpec max = access.exists(base + "/scaling_max_freq")
                ? NodeSpec.integer(first + ".max", "Max frequency", base + "/scaling_max_freq",
                lowest, highest, freqStrings, "kHz", true)
                : null;

        CpuCluster cluster = new CpuCluster("Cluster", base, first, count, freqs,
                text(access.read(base + "/scaling_driver")), governor, min, max);
        cluster.minKhz = lowest;
        cluster.maxKhz = highest;
        return cluster;
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }

    static List<Integer> parseCpuList(String raw) {
        List<Integer> result = new ArrayList<>();
        if (raw == null) {
            return result;
        }
        for (String token : raw.trim().split("[,\\s]+")) {
            if (token.isEmpty()) {
                continue;
            }
            int dash = token.indexOf('-');
            try {
                if (dash > 0) {
                    int start = Integer.parseInt(token.substring(0, dash));
                    int end = Integer.parseInt(token.substring(dash + 1));
                    for (int i = start; i <= end && i < start + 64; i++) {
                        result.add(i);
                    }
                } else {
                    result.add(Integer.parseInt(token));
                }
            } catch (NumberFormatException ignored) {
                // Ignore malformed driver output.
            }
        }
        return result;
    }

    static List<Long> parseFreqs(String raw) {
        List<Long> result = new ArrayList<>();
        if (raw == null) {
            return result;
        }
        for (String token : raw.trim().split("[,\\s]+")) {
            try {
                result.add(Long.parseLong(token.trim()));
            } catch (NumberFormatException ignored) {
                // Ignore non numeric tokens.
            }
        }
        return result;
    }

    static String[] split(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return new String[0];
        }
        return raw.trim().split("\\s+");
    }
}
