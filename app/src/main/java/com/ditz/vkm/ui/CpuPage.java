package com.ditz.vkm.ui;

import android.content.Context;
import android.widget.LinearLayout;

import com.ditz.vkm.R;
import com.ditz.vkm.core.ValueCheck;
import com.ditz.vkm.hw.CpuHw;
import com.ditz.vkm.hw.Hardware;
import com.ditz.vkm.hw.ProcParsers;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** CPU topology, per-cluster telemetry and validated controls. */
public final class CpuPage extends BasePage {
    @Override
    protected void build(LinearLayout root) {
        Context c = requireContext();
        Hardware h = Hardware.get();
        Ui.header(root, "Processor", "Live clocks, cluster limits and CPU governors.");
        if (h.cpu.clusters.isEmpty()) {
            section(root, "CPU");
            LinearLayout box = card(root);
            unsupported(box, "cpufreq", "No cpufreq policy discovered under /sys/devices/system/cpu/cpufreq");
            return;
        }

        section(root, "Topology");
        LinearLayout top = card(root);
        staticRow(top, "Scaling driver", "Primary driver reported by cpufreq", nz(h.cpu.scalingDriver));
        staticRow(top, "Clusters", "Discovered policies and max frequencies", h.cpu.topologySummary());

        List<String> onlinePaths = new ArrayList<>();
        int totalCores = 0;
        for (CpuHw.Cluster cl : h.cpu.clusters) {
            for (int cpu : cl.cpus) {
                totalCores++;
                if (cpu > 0) {
                    onlinePaths.add("/sys/devices/system/cpu/cpu" + cpu + "/online");
                }
            }
        }
        int total = totalCores;
        RowView online = info(top, "CPU online", "Per-core online state", m -> {
            int n = 0;
            for (CpuHw.Cluster cl : h.cpu.clusters) {
                for (int cpu : cl.cpus) {
                    if (cpu == 0) {
                        n++;
                    } else {
                        String raw = m.get("/sys/devices/system/cpu/cpu" + cpu + "/online");
                        if (raw == null || "1".equals(raw.trim())) {
                            n++;
                        }
                    }
                }
            }
            return n + " / " + total + " online";
        }, onlinePaths.toArray(new String[0]));
        online.setStatus("LIVE", R.attr.vkm_ok);

        for (int idx = 0; idx < h.cpu.clusters.size(); idx++) {
            CpuHw.Cluster cl = h.cpu.clusters.get(idx);
            section(root, "Cluster " + cl.policy + " · " + Arrays.toString(cl.cpus));
            LinearLayout box = card(root);
            staticRow(box, "CPUs", "affected_cpus / related_cpus", Arrays.toString(cl.cpus));
            staticRow(box, "Scaling driver", "Driver for this policy", nz(cl.driver));
            info(box, "Current frequency", "scaling_cur_freq",
                    m -> CpuHw.mhz(ProcParsers.parseLong(m.get(cl.dir + "/scaling_cur_freq"), -1)),
                    cl.dir + "/scaling_cur_freq").setStatus("LIVE", R.attr.vkm_ok);
            info(box, "Min frequency", "scaling_min_freq",
                    m -> CpuHw.mhz(ProcParsers.parseLong(m.get(cl.dir + "/scaling_min_freq"), -1)),
                    cl.dir + "/scaling_min_freq").setStatus("LIVE", R.attr.vkm_ok);
            info(box, "Max frequency", "scaling_max_freq",
                    m -> CpuHw.mhz(ProcParsers.parseLong(m.get(cl.dir + "/scaling_max_freq"), -1)),
                    cl.dir + "/scaling_max_freq").setStatus("LIVE", R.attr.vkm_ok);

            StringBuilder fl = new StringBuilder();
            for (long f : cl.freqsKhz) {
                if (fl.length() > 0) {
                    fl.append(" · ");
                }
                fl.append(CpuHw.mhz(f));
            }
            staticRow(box, "Available frequencies", "Driver frequency table", fl.length() == 0 ? "—" : fl.toString());
            staticRow(box, "Available governors", "scaling_available_governors",
                    join(cl.governors));

            divider(box);
            if (cl.governors.length > 0 && !cl.governor.isEmpty()) {
                dropdownRow(box, "Governor", "Writes scaling_governor; applied with verification",
                        cl.dir + "/scaling_governor", cl.governors, null);
            } else {
                unsupported(box, "Governor", "No writable governor list discovered for this cluster");
            }
            if (cl.freqsKhz.length > 1 && cl.maxKhz > 0) {
                sliderRow(box, "Max frequency", "Writes scaling_max_freq from the reported table",
                        cl.dir + "/scaling_max_freq", CpuHw.toStrArray(cl.freqsKhz),
                        mhzLabels(cl.freqsKhz), null);
            } else {
                unsupported(box, "Max frequency control", "No validated frequency table for scaling_max_freq");
            }
            if (cl.freqsKhz.length > 1 && cl.minKhz > 0) {
                sliderRow(box, "Min frequency", "Writes scaling_min_freq from the reported table",
                        cl.dir + "/scaling_min_freq", CpuHw.toStrArray(cl.freqsKhz),
                        mhzLabels(cl.freqsKhz), null);
            } else {
                unsupported(box, "Min frequency control", "No validated frequency table for scaling_min_freq");
            }
        }

        section(root, "Scheduler / boost");
        LinearLayout sched = card(root);
        unsupported(sched, "Scheduler and boost", "No validated MediaTek scheduler or boost interface discovered");
    }

    private static String[] mhzLabels(long[] khz) {
        String[] out = new String[khz.length];
        for (int i = 0; i < khz.length; i++) {
            out[i] = CpuHw.mhz(khz[i]);
        }
        return out;
    }

    private static String join(String[] values) {
        StringBuilder sb = new StringBuilder();
        for (String v : values) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(v);
        }
        return sb.length() == 0 ? "—" : sb.toString();
    }
}
