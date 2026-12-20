package com.ditz.vkm.ui;

import android.widget.LinearLayout;
import android.widget.TextView;

import com.ditz.vkm.R;
import com.ditz.vkm.device.CpuCluster;
import com.ditz.vkm.sysfs.NodeSpec;
import com.ditz.vkm.util.Fmt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Per-cluster CPU control. Only driver reported values are offered. */
public final class CpuFragment extends BaseFragment {

    private static final class ClusterRows {
        CpuCluster cluster;
        TextView cores;
        TextView governor;
        TextView min;
        TextView max;
        TextView current;
        final List<Ui.BarRow> coreLoad = new ArrayList<>();
    }

    private final List<ClusterRows> clusterRows = new ArrayList<>();
    private TextView driverValue;

    @Override
    protected void build(LinearLayout content) {
        if (repo.clusters.isEmpty()) {
            Ui.Card card = Ui.card(requireContext(), "CPU");
            card.note(getString(R.string.unsupported) + ": no cpufreq policy was found at "
                    + "/sys/devices/system/cpu/cpufreq.");
            Ui.addCard(content, card);
            return;
        }

        for (CpuCluster cluster : repo.clusters) {
            ClusterRows rows = new ClusterRows();
            rows.cluster = cluster;
            Ui.Card card = Ui.card(requireContext(), cluster.name);
            rows.cores = card.row("Cores online", "—");
            rows.governor = card.row("Governor", cluster.governor,
                    cluster.governorSpec == null ? null
                            : () -> pickGovernor(rows));
            rows.min = card.row("Min frequency", display(cluster.minSpec, null),
                    cluster.minSpec == null ? null : () -> pickFrequency(rows, true));
            rows.max = card.row("Max frequency", "—",
                    cluster.maxSpec == null ? null : () -> pickFrequency(rows, false));
            rows.current = card.row("Current frequency", "—");

            int cores = cluster.coreCount;
            for (int i = 0; i < cores; i++) {
                rows.coreLoad.add(card.barRow("CPU" + (cluster.firstCpu + i),
                        requireContext().getColor(R.color.accent)));
            }
            if (cluster.scalingDriver != null && !cluster.scalingDriver.isEmpty()) {
                card.note("Driver: " + cluster.scalingDriver);
            }
            clusterRows.add(rows);
            Ui.addCard(content, card);
        }

        Ui.section(content, "Safety");
        Ui.Card safety = Ui.card(requireContext(), "Restore");
        safety.note("Frequencies and governors are limited to the values reported by the "
                + "driver. Every write is read back and rolled back on failure.");
        safety.row("Restore previous values", "Tap", () -> restorePrevious(settingSpecs()));
        Ui.addCard(content, safety);

        driverValue = safety.row("Scaling driver", repo.clusters.isEmpty()
                ? "—" : Fmt.orUnknown(repo.clusters.get(0).scalingDriver));
    }

    @Override
    protected void render() {
        if (repo.clusters.isEmpty()) {
            return;
        }
        for (ClusterRows rows : clusterRows) {
            CpuCluster cluster = rows.cluster;
            rows.cores.setText(cluster.onlineCores + " / " + cluster.coreCount);
            rows.governor.setText(cluster.governor);
            rows.min.setText(display(cluster.minSpec, String.valueOf(cluster.minKhz)));
            rows.max.setText(display(cluster.maxSpec, String.valueOf(cluster.maxKhz)));
            rows.current.setText(cluster.currentKhz > 0
                    ? Fmt.khz(cluster.currentKhz) : "—");
            for (int i = 0; i < rows.coreLoad.size(); i++) {
                int cpu = cluster.firstCpu + i;
                double percent = cpu < repo.load.corePercent.length
                        ? repo.load.corePercent[cpu] : -1;
                rows.coreLoad.get(i).setPercent(percent);
            }
        }
        driverValue.setText(repo.clusters.isEmpty()
                ? "—" : Fmt.orUnknown(repo.clusters.get(0).scalingDriver));
    }

    private List<NodeSpec> settingSpecs() {
        List<NodeSpec> specs = new ArrayList<>();
        for (CpuCluster cluster : repo.clusters) {
            if (cluster.governorSpec != null) {
                specs.add(cluster.governorSpec);
            }
            if (cluster.minSpec != null) {
                specs.add(cluster.minSpec);
            }
            if (cluster.maxSpec != null) {
                specs.add(cluster.maxSpec);
            }
        }
        return specs;
    }

    private void pickGovernor(ClusterRows rows) {
        NodeSpec spec = rows.cluster.governorSpec;
        if (spec == null || spec.allowed.isEmpty()) {
            return;
        }
        List<String> allowed = new ArrayList<>(spec.allowed);
        int checked = allowed.indexOf(rows.cluster.governor);
        Ui.choose(requireContext(), rows.cluster.name + " governor", allowed, checked,
                index -> requestChange(spec, allowed.get(index)));
    }

    private void pickFrequency(ClusterRows rows, boolean min) {
        NodeSpec spec = min ? rows.cluster.minSpec : rows.cluster.maxSpec;
        if (spec == null) {
            return;
        }
        List<Long> ascending = rows.cluster.freqsKhz;
        if (ascending.isEmpty()) {
            Ui.info(requireContext(), spec.label,
                    "The driver does not report a frequency table for this cluster.");
            return;
        }
        List<Long> descending = new ArrayList<>(ascending);
        Collections.reverse(descending);
        List<String> labels = new ArrayList<>(descending.size());
        for (Long khz : descending) {
            labels.add(Fmt.khz(khz));
        }
        String current = min ? String.valueOf(rows.cluster.minKhz)
                : String.valueOf(rows.cluster.maxKhz);
        int checked = descending.indexOf(parseLong(current));
        Ui.choose(requireContext(),
                rows.cluster.name + (min ? " minimum" : " maximum"),
                labels, checked, index -> requestChange(spec, String.valueOf(descending.get(index))));
    }

    private static long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
