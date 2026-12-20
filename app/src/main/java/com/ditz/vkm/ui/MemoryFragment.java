package com.ditz.vkm.ui;

import android.widget.LinearLayout;
import android.widget.TextView;

import com.ditz.vkm.R;
import com.ditz.vkm.device.IoManager;
import com.ditz.vkm.device.MemoryManager;
import com.ditz.vkm.sysfs.NodeSpec;
import com.ditz.vkm.util.Fmt;

import java.util.ArrayList;
import java.util.List;

/** Memory, zram and block I/O in one screen. */
public final class MemoryFragment extends BaseFragment {

    private TextView totalValue;
    private Ui.BarRow usedBar;
    private TextView availableValue;
    private TextView cachedValue;
    private TextView swapValue;
    private TextView zramValue;
    private TextView zramAlgorithm;

    private final List<SpecRow> memoryRows = new ArrayList<>();
    private final List<DeviceRows> deviceRows = new ArrayList<>();

    private static final class SpecRow {
        NodeSpec spec;
        TextView value;
    }

    private static final class DeviceRows {
        IoManager.Device device;
        TextView scheduler;
        TextView readAhead;
    }

    @Override
    protected void build(LinearLayout content) {
        Ui.Card memory = Ui.card(requireContext(), "Memory");
        totalValue = memory.row("Total", "—");
        usedBar = memory.barRow("Used", requireContext().getColor(R.color.accent));
        availableValue = memory.row("Available", "—");
        cachedValue = memory.row("Cached", "—");
        swapValue = memory.row("Swap", "—");
        zramValue = memory.row("Zram size", "—");
        zramAlgorithm = memory.row("Zram algorithm", "—");
        Ui.addCard(content, memory);

        Ui.section(content, "Kernel tunables");
        Ui.Card tunables = Ui.card(requireContext(), "Virtual memory");
        if (repo.memorySpecs.isEmpty()) {
            tunables.note(getString(R.string.unsupported)
                    + ": /proc/sys/vm entries are not readable on this kernel.");
        } else {
            for (NodeSpec spec : repo.memorySpecs) {
                SpecRow row = new SpecRow();
                row.spec = spec;
                row.value = tunables.row(spec.label + " (" + spec.min + "–" + spec.max + ")",
                        "—", () -> Ui.inputNumber(requireContext(), spec.label,
                                repo.access.read(spec.path), spec.min, spec.max,
                                value -> requestChange(spec, value)));
                memoryRows.add(row);
            }
            tunables.note("LMKD and Android memory management are never modified. Values are "
                    + "range checked against the kernel node before writing.");
            tunables.row("Restore previous values", "Tap",
                    () -> restorePrevious(new ArrayList<>(repo.memorySpecs)));
        }
        Ui.addCard(content, tunables);

        Ui.section(content, "Storage and I/O");
        if (repo.ioDevices.isEmpty()) {
            Ui.Card empty = Ui.card(requireContext(), "Block devices");
            empty.note(getString(R.string.unsupported)
                    + ": no /sys/block queue node exposes scheduler or read ahead.");
            Ui.addCard(content, empty);
        } else {
            for (IoManager.Device device : repo.ioDevices) {
                DeviceRows rows = new DeviceRows();
                rows.device = device;
                Ui.Card card = Ui.card(requireContext(), "/dev/block/" + device.name);
                card.row("Size", device.sizeText());
                rows.scheduler = card.row("Scheduler", device.scheduler,
                        device.schedulerSpec == null ? null : () -> pickScheduler(rows));
                rows.readAhead = card.row("Read ahead", device.readAheadKb + " KB",
                        device.readAheadSpec == null ? null : () -> pickReadAhead(rows));
                deviceRows.add(rows);
                Ui.addCard(content, card);
            }
        }
    }

    @Override
    protected void render() {
        MemoryManager.Snapshot memory = MemoryManager.read(repo.access);
        totalValue.setText(memory.totalKb > 0 ? Fmt.memKb(memory.totalKb) : "—");
        if (memory.totalKb > 0) {
            long usedKb = Math.max(0, memory.totalKb - memory.availableKb);
            usedBar.set(Fmt.memKb(usedKb), usedKb * 100.0 / memory.totalKb);
            availableValue.setText(Fmt.memKb(memory.availableKb));
            cachedValue.setText(Fmt.memKb(memory.cachedKb));
        } else {
            usedBar.set("—", 0);
            availableValue.setText("—");
            cachedValue.setText("—");
        }
        swapValue.setText(memory.swapTotalKb > 0
                ? Fmt.memKb(memory.swapTotalKb - memory.swapFreeKb)
                + " of " + Fmt.memKb(memory.swapTotalKb) : "none");
        zramValue.setText(memory.zramDisksizeBytes > 0
                ? Fmt.bytes(memory.zramDisksizeBytes) : "not present");
        zramAlgorithm.setText(memory.zramAlgorithm.isEmpty() ? "—" : memory.zramAlgorithm);

        for (SpecRow row : memoryRows) {
            row.value.setText(Fmt.orUnknown(repo.access.read(row.spec.path)));
        }
        for (DeviceRows rows : deviceRows) {
            if (rows.device.schedulerSpec != null) {
                rows.scheduler.setText(Fmt.orUnknown(IoManager.currentScheduler(
                        repo.access.read(rows.device.schedulerSpec.path))));
            }
            if (rows.device.readAheadSpec != null) {
                rows.readAhead.setText(Fmt.orUnknown(
                        repo.access.read(rows.device.readAheadSpec.path)) + " KB");
            }
        }
    }

    private void pickScheduler(DeviceRows rows) {
        NodeSpec spec = rows.device.schedulerSpec;
        if (spec == null) {
            return;
        }
        List<String> allowed = new ArrayList<>(spec.allowed);
        String current = repo.access.read(spec.path);
        Ui.choose(requireContext(), rows.device.name + " scheduler", allowed,
                allowed.indexOf(current), index -> requestChange(spec, allowed.get(index)));
    }

    private void pickReadAhead(DeviceRows rows) {
        NodeSpec spec = rows.device.readAheadSpec;
        if (spec == null) {
            return;
        }
        String current = repo.access.read(spec.path);
        Ui.inputNumber(requireContext(), rows.device.name + " read ahead (KB)",
                current, spec.min, spec.max, value -> requestChange(spec, value));
    }
}
