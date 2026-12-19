package com.ditz.vkm.ui;

import android.widget.LinearLayout;
import android.widget.TextView;

import com.ditz.vkm.R;
import com.ditz.vkm.device.GpuInfo;
import com.ditz.vkm.sysfs.NodeSpec;
import com.ditz.vkm.util.Fmt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** GPU page. Controls appear only when a writable driver node was found. */
public final class GpuFragment extends BaseFragment {

    private TextView nameValue;
    private TextView frequencyValue;
    private TextView rangeValue;
    private TextView loadValue;
    private TextView governorValue;
    private TextView minValue;
    private TextView maxValue;

    @Override
    protected void build(LinearLayout content) {
        GpuInfo gpu = repo.gpu;
        Ui.Card info = Ui.card(requireContext(), "GPU");
        nameValue = info.row("Name", "—");
        frequencyValue = info.row("Current frequency", "—");
        rangeValue = info.row("Frequency range", "—");
        loadValue = info.row("Load", "—");
        if (gpu.supported) {
            info.note("Detected via " + gpu.source + ".");
        } else {
            info.note(getString(R.string.unsupported)
                    + ": no readable GPU frequency node was found (checked devfreq, "
                    + "/proc/gpufreqv2 and /sys/kernel/gpu).");
        }
        Ui.addCard(content, info);

        Ui.section(content, "Settings");
        Ui.Card settings = Ui.card(requireContext(), "GPU tuning");
        if (!gpu.supported) {
            settings.note("Tuning stays hidden until the kernel exposes a writable node.");
        } else {
            governorValue = settings.row("Governor", "—",
                    gpu.governorSpec == null ? null : this::pickGovernor);
            minValue = settings.row("Min frequency", "—",
                    gpu.minSpec == null ? null : () -> pickFrequency(true));
            maxValue = settings.row("Max frequency", "—",
                    gpu.maxSpec == null ? null : () -> pickFrequency(false));
            if (gpu.governorSpec == null && gpu.minSpec == null && gpu.maxSpec == null) {
                settings.note("This GPU exposes read-only information only. VKM will not "
                        + "guess a write path.");
            }
            settings.row("Restore previous values", "Tap", this::restoreGpu);
        }
        Ui.addCard(content, settings);
    }

    @Override
    protected void render() {
        GpuInfo gpu = repo.gpu;
        if (!gpu.supported) {
            return;
        }
        nameValue.setText(gpu.name);
        frequencyValue.setText(gpu.currentText());
        if (gpu.maxHz > 0) {
            rangeValue.setText(Fmt.hz(gpu.minHz) + " – " + Fmt.hz(gpu.maxHz));
        } else {
            rangeValue.setText("—");
        }
        loadValue.setText(gpu.loadPercent >= 0 ? Fmt.percent(gpu.loadPercent) : "—");
        if (governorValue != null) {
            String governor = repo.access.read(gpu.governorSpec.path);
            governorValue.setText(governor == null ? "—" : governor);
        }
        if (minValue != null) {
            minValue.setText(display(gpu.minSpec, repo.access.read(gpu.minSpec.path)));
        }
        if (maxValue != null) {
            maxValue.setText(display(gpu.maxSpec, repo.access.read(gpu.maxSpec.path)));
        }
    }

    private void pickGovernor() {
        NodeSpec spec = repo.gpu.governorSpec;
        if (spec == null) {
            return;
        }
        List<String> allowed = new ArrayList<>(spec.allowed);
        String current = repo.access.read(spec.path);
        Ui.choose(requireContext(), "GPU governor", allowed, allowed.indexOf(current),
                index -> requestChange(spec, allowed.get(index)));
    }

    private void pickFrequency(boolean min) {
        NodeSpec spec = min ? repo.gpu.minSpec : repo.gpu.maxSpec;
        if (spec == null || repo.gpu.freqsHz.isEmpty()) {
            return;
        }
        List<Long> descending = new ArrayList<>(repo.gpu.freqsHz);
        Collections.reverse(descending);
        List<String> labels = new ArrayList<>(descending.size());
        for (Long hz : descending) {
            labels.add(Fmt.hz(hz));
        }
        String current = repo.access.read(spec.path);
        int checked = -1;
        for (int i = 0; i < descending.size(); i++) {
            if (String.valueOf(descending.get(i)).equals(current)) {
                checked = i;
                break;
            }
        }
        Ui.choose(requireContext(), min ? "GPU minimum" : "GPU maximum", labels, checked,
                index -> requestChange(spec, String.valueOf(descending.get(index))));
    }

    private void restoreGpu() {
        List<NodeSpec> specs = new ArrayList<>();
        if (repo.gpu.governorSpec != null) {
            specs.add(repo.gpu.governorSpec);
        }
        if (repo.gpu.minSpec != null) {
            specs.add(repo.gpu.minSpec);
        }
        if (repo.gpu.maxSpec != null) {
            specs.add(repo.gpu.maxSpec);
        }
        restorePrevious(specs);
    }
}
