package com.ditz.vkm.device;

import com.ditz.vkm.sysfs.NodeAccess;
import com.ditz.vkm.sysfs.NodeSpec;
import com.ditz.vkm.util.ProcFiles;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GPU discovery. Every path belongs to a probe: when none matches the device
 * reports unsupported instead of guessing.
 */
public final class GpuManager {

    private static final String[] DEVFREQ_HINTS = {"mali", "gpu", "g3d", "pvr"};
    private static final Pattern CURRENT_KHZ =
            Pattern.compile("current_freq[^0-9]{0,20}(\\d{3,9})");
    private static final Pattern UTIL = Pattern.compile("(util|loading)[^0-9]{0,20}(\\d{1,3})");

    private GpuManager() {
    }

    public static GpuInfo discover(NodeAccess access) {
        GpuInfo devfreq = fromDevfreq(access);
        if (devfreq != null) {
            return devfreq;
        }
        GpuInfo mtk = fromMtk(access);
        if (mtk != null) {
            return mtk;
        }
        GpuInfo kernel = fromSysKernelGpu(access);
        return kernel != null ? kernel : new GpuInfo();
    }

    /**
     * Re-reads only the runtime values of an already discovered GPU. Full
     * discovery probes many candidate nodes and must not run on every tick.
     */
    public static void refresh(NodeAccess access, GpuInfo info) {
        if (info == null || !info.supported) {
            return;
        }
        if ("devfreq".equals(info.source)) {
            String base = "/sys/class/devfreq/" + info.name;
            info.currentHz = parseLong(access.read(base + "/cur_freq"), info.currentHz);
            info.loadPercent = readUtil(access, base);
            return;
        }
        if (info.source.startsWith("/proc/gpufreq")) {
            String text = ProcFiles.readAll(info.source);
            if (text == null) {
                text = access.read(info.source);
            }
            if (text != null) {
                Matcher current = CURRENT_KHZ.matcher(text);
                if (current.find()) {
                    info.currentHz = parseLong(current.group(1), 0) * 1000L;
                }
                Matcher util = UTIL.matcher(text);
                if (util.find()) {
                    info.loadPercent = clampPercent(parseLong(util.group(2), -1));
                }
            }
            return;
        }
        if ("/sys/kernel/gpu".equals(info.source)) {
            info.currentHz = parseLong(access.read("/sys/kernel/gpu/gpu_clock"),
                    info.currentHz) * 1000L;
            info.loadPercent = clampPercent(parseLong(
                    access.read("/sys/kernel/gpu/gpu_busy"), -1));
        }
    }

    private static GpuInfo fromDevfreq(NodeAccess access) {
        File root = new File("/sys/class/devfreq");
        File[] entries = root.listFiles();
        if (entries == null) {
            return null;
        }
        Arrays.sort(entries, Comparator.comparing(File::getName));
        for (File dir : entries) {
            String lower = dir.getName().toLowerCase(java.util.Locale.ROOT);
            boolean match = false;
            for (String hint : DEVFREQ_HINTS) {
                if (lower.contains(hint)) {
                    match = true;
                    break;
                }
            }
            if (!match) {
                continue;
            }
            String base = dir.getAbsolutePath();
            String cur = access.read(base + "/cur_freq");
            if (cur == null) {
                continue;
            }
            GpuInfo info = new GpuInfo();
            info.supported = true;
            info.name = dir.getName();
            info.source = "devfreq";
            info.currentHz = parseLong(cur, 0);
            info.minHz = parseLong(access.read(base + "/min_freq"), 0);
            info.maxHz = parseLong(access.read(base + "/max_freq"), 0);
            for (Long freq : parseList(access.read(base + "/available_frequencies"))) {
                info.freqsHz.add(freq);
            }
            if (info.minHz == 0 && !info.freqsHz.isEmpty()) {
                info.minHz = info.freqsHz.get(0);
            }
            if (info.maxHz == 0 && !info.freqsHz.isEmpty()) {
                info.maxHz = info.freqsHz.get(info.freqsHz.size() - 1);
            }
            String governor = access.read(base + "/governor");
            String governors = access.read(base + "/available_governors");
            if (governor != null && governors != null) {
                String[] names = governors.trim().split("\\s+");
                info.governorSpec = NodeSpec.choice("gpu.governor", "GPU governor",
                        base + "/governor", Arrays.asList(names), true);
            }
            if (access.exists(base + "/min_freq") && info.minHz > 0 && info.maxHz > 0) {
                List<String> values = new ArrayList<>();
                for (Long freq : info.freqsHz) {
                    values.add(String.valueOf(freq));
                }
                info.minSpec = NodeSpec.integer("gpu.min", "GPU min frequency",
                        base + "/min_freq", info.minHz, info.maxHz, values, "Hz", true);
                info.maxSpec = NodeSpec.integer("gpu.max", "GPU max frequency",
                        base + "/max_freq", info.minHz, info.maxHz, values, "Hz", true);
            }
            info.loadPercent = readUtil(access, base);
            return info;
        }
        return null;
    }

    private static GpuInfo fromMtk(NodeAccess access) {
        String[] statusPaths = {"/proc/gpufreqv2/gpufreq_status", "/proc/gpufreq/gpufreq_status"};
        for (String path : statusPaths) {
            String text = ProcFiles.readAll(path);
            if (text == null) {
                text = access.read(path);
            }
            if (text == null || text.trim().isEmpty()) {
                continue;
            }
            GpuInfo info = new GpuInfo();
            info.supported = true;
            info.name = "MediaTek GPU";
            info.source = path;
            Matcher current = CURRENT_KHZ.matcher(text);
            if (current.find()) {
                info.currentHz = parseLong(current.group(1), 0) * 1000L;
            }
            Matcher util = UTIL.matcher(text);
            if (util.find()) {
                info.loadPercent = clampPercent(parseLong(util.group(2), -1));
            }
            if (info.loadPercent < 0) {
                info.loadPercent = clampPercent(parseLong(
                        access.read("/sys/kernel/ged/hal/gpu_utilization"), -1));
            }
            info.freqsHz.addAll(mtkFreqTable(access));
            if (!info.freqsHz.isEmpty()) {
                info.minHz = info.freqsHz.get(0);
                info.maxHz = info.freqsHz.get(info.freqsHz.size() - 1);
            }
            return info;
        }
        return null;
    }

    private static List<Long> mtkFreqTable(NodeAccess access) {
        List<Long> freqs = new ArrayList<>();
        String[] candidates = {
                "/proc/gpufreqv2/opp_table",
                "/proc/gpufreq/gpufreq_opp_dump",
                "/sys/kernel/gpu/gpu_freq_table"
        };
        for (String path : candidates) {
            List<Long> parsed = parseList(access.read(path));
            if (!parsed.isEmpty()) {
                freqs.addAll(parsed);
                return freqs;
            }
        }
        return freqs;
    }

    private static GpuInfo fromSysKernelGpu(NodeAccess access) {
        String clock = access.read("/sys/kernel/gpu/gpu_clock");
        if (clock == null) {
            return null;
        }
        GpuInfo info = new GpuInfo();
        info.supported = true;
        info.name = "GPU";
        info.source = "/sys/kernel/gpu";
        info.currentHz = parseLong(clock, 0) * 1000L;
        info.minHz = parseLong(access.read("/sys/kernel/gpu/gpu_min_clock"), 0) * 1000L;
        info.maxHz = parseLong(access.read("/sys/kernel/gpu/gpu_max_clock"), 0) * 1000L;
        info.loadPercent = clampPercent(parseLong(
                access.read("/sys/kernel/gpu/gpu_busy"), -1));
        String governor = access.read("/sys/kernel/gpu/gpu_governor");
        String governors = access.read("/sys/kernel/gpu/gpu_available_governor");
        if (governor != null && governors != null) {
            info.governorSpec = NodeSpec.choice("gpu.governor", "GPU governor",
                    "/sys/kernel/gpu/gpu_governor",
                    Arrays.asList(governors.trim().split("\\s+")), true);
        }
        return info;
    }

    private static double readUtil(NodeAccess access, String base) {
        for (String name : new String[]{"utilization", "load", "gpu_busy"}) {
            String value = access.read(base + "/" + name);
            if (value != null) {
                double parsed = parseDouble(value);
                if (parsed >= 0) {
                    return clampPercent((long) parsed);
                }
            }
        }
        String busy = access.read(base + "/busy_time");
        String total = access.read(base + "/total_time");
        if (busy != null && total != null) {
            long busyValue = parseLong(busy, 0);
            long totalValue = parseLong(total, 0);
            if (totalValue > 0) {
                return clampPercent(Math.round(busyValue * 100.0 / totalValue));
            }
        }
        return -1;
    }

    private static double parseDouble(String value) {
        if (value == null) {
            return -1;
        }
        try {
            return Double.parseDouble(value.trim().replace("%", ""));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static long parseLong(String value, long fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Long.parseLong(value.trim().replace("%", ""));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double clampPercent(long value) {
        if (value < 0) {
            return -1;
        }
        return Math.min(100, value);
    }

    private static List<Long> parseList(String raw) {
        List<Long> result = new ArrayList<>();
        if (raw == null) {
            return result;
        }
        for (String token : raw.trim().split("[,\\s]+")) {
            try {
                long value = Long.parseLong(token.trim());
                if (value > 0) {
                    result.add(value);
                }
            } catch (NumberFormatException ignored) {
                // Not a numeric frequency.
            }
        }
        java.util.Collections.sort(result);
        return result;
    }
}
