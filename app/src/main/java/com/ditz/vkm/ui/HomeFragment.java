package com.ditz.vkm.ui;

import android.widget.LinearLayout;
import android.widget.TextView;

import com.ditz.vkm.R;
import com.ditz.vkm.device.BatteryReader;
import com.ditz.vkm.device.CpuLoad;
import com.ditz.vkm.device.MemoryManager;
import com.ditz.vkm.device.ThermalManager;
import com.ditz.vkm.util.Fmt;

import java.util.List;

/** Dashboard: identity, thermal, power and pressure in one glance. */
public final class HomeFragment extends BaseFragment {

    private TextView rootValue;
    private TextView kernelValue;
    private TextView androidValue;
    private TextView patchValue;
    private TextView uptimeValue;
    private Ui.BarRow usageBar;
    private TextView coresValue;
    private TextView cpuTempValue;

    private TextView batteryStatus;
    private TextView batteryTemp;
    private TextView batteryVoltage;
    private TextView batteryCurrent;
    private Ui.BarRow batteryBar;

    private Ui.BarRow ramBar;
    private TextView ramAvailable;
    private TextView ramCached;
    private TextView swapValue;
    private TextView zramValue;

    private TextView gpuName;
    private TextView gpuFreq;
    private Ui.BarRow gpuBar;

    @Override
    protected void build(LinearLayout content) {
        Ui.Card device = Ui.card(requireContext(), getString(R.string.app_long_name));
        device.row("Device", repo.info.manufacturer + " " + repo.info.model);
        device.row("SoC", repo.info.soc);
        rootValue = device.row("Root", "—");
        kernelValue = device.row("Kernel", repo.info.kernelRelease);
        androidValue = device.row("Android", repo.info.androidRelease
                + " (SDK " + repo.info.sdk + ")");
        patchValue = device.row("Security patch", repo.info.securityPatch);
        uptimeValue = device.row("Uptime", "—");
        Ui.addCard(content, device);

        Ui.section(content, "Pressure");
        Ui.Card cpu = Ui.card(requireContext(), "CPU");
        usageBar = cpu.barRow("Usage", requireContext().getColor(R.color.accent));
        coresValue = cpu.row("Cores online", "—");
        cpuTempValue = cpu.row("Temperature", "—");
        Ui.addCard(content, cpu);

        Ui.Card battery = Ui.card(requireContext(), "Battery");
        batteryBar = battery.barRow("Level", requireContext().getColor(R.color.positive));
        batteryStatus = battery.row("Status", "—");
        batteryTemp = battery.row("Temperature", "—");
        batteryVoltage = battery.row("Voltage", "—");
        batteryCurrent = battery.row("Current", "—");
        Ui.addCard(content, battery);

        Ui.section(content, "Memory and GPU");
        Ui.Card memory = Ui.card(requireContext(), "Memory");
        ramBar = memory.barRow("Used", requireContext().getColor(R.color.accent));
        ramAvailable = memory.row("Available", "—");
        ramCached = memory.row("Cached", "—");
        swapValue = memory.row("Swap", "—");
        zramValue = memory.row("Zram", "—");
        Ui.addCard(content, memory);

        Ui.Card gpu = Ui.card(requireContext(), "GPU");
        gpuName = gpu.row("Name", "—");
        gpuFreq = gpu.row("Frequency", "—");
        gpuBar = gpu.barRow("Load", requireContext().getColor(R.color.accent));
        Ui.addCard(content, gpu);
    }

    @Override
    protected void render() {
        if (!isAdded()) {
            return;
        }
        rootValue.setText(repo.info.rooted
                ? repo.info.rootProvider + (repo.info.rootVersion.isEmpty()
                ? "" : " · " + repo.info.rootVersion)
                : "No root");
        rootValue.setTextColor(requireContext().getColor(
                repo.info.rooted ? R.color.positive : R.color.negative));
        kernelValue.setText(repo.info.kernelRelease);
        androidValue.setText(repo.info.androidRelease + " (SDK " + repo.info.sdk + ")");
        patchValue.setText(repo.info.securityPatch);
        uptimeValue.setText(CpuLoad.readUptime(repo.access));

        usageBar.setPercent(repo.load.totalPercent);
        int online = 0;
        int total = 0;
        for (com.ditz.vkm.device.CpuCluster cluster : repo.clusters) {
            online += cluster.onlineCores;
            total += cluster.coreCount;
        }
        if (total > 0) {
            coresValue.setText(online + " / " + total);
        } else {
            coresValue.setText("—");
        }

        List<ThermalManager.Zone> zones = ThermalManager.zones(repo.access);
        double cpuTemp = ThermalManager.cpuTemperature(zones);
        cpuTempValue.setText(Double.isNaN(cpuTemp) ? "—" : Fmt.temp(cpuTemp));

        BatteryReader.Snapshot battery = BatteryReader.read(requireContext());
        batteryBar.set(battery.percent >= 0 ? battery.percent + "%" : "—", battery.percent);
        batteryStatus.setText(battery.status + " · " + battery.plugged);
        batteryTemp.setText(Double.isNaN(battery.temperatureC)
                ? "—" : Fmt.temp(battery.temperatureC));
        batteryVoltage.setText(battery.voltageMv > 0
                ? String.format(java.util.Locale.US, "%.2f V", battery.voltageMv / 1000.0)
                : "—");
        if (battery.currentUa == 0) {
            batteryCurrent.setText("—");
        } else {
            long ma = battery.currentUa / 1000L;
            batteryCurrent.setText((ma > 0 ? "+" : "") + ma + " mA");
        }

        MemoryManager.Snapshot memory = MemoryManager.read(repo.access);
        if (memory.totalKb > 0) {
            long usedKb = Math.max(0, memory.totalKb - memory.availableKb);
            ramBar.set(Fmt.memKb(usedKb), usedKb * 100.0 / memory.totalKb);
            ramAvailable.setText(Fmt.memKb(memory.availableKb)
                    + " of " + Fmt.memKb(memory.totalKb));
            ramCached.setText(Fmt.memKb(memory.cachedKb));
        } else {
            ramBar.set("—", 0);
            ramAvailable.setText("—");
            ramCached.setText("—");
        }
        if (memory.swapTotalKb > 0) {
            swapValue.setText(Fmt.memKb(memory.swapTotalKb - memory.swapFreeKb)
                    + " of " + Fmt.memKb(memory.swapTotalKb));
        } else {
            swapValue.setText("none");
        }
        if (memory.zramDisksizeBytes > 0) {
            zramValue.setText(Fmt.bytes(memory.zramDisksizeBytes)
                    + " · " + memory.zramAlgorithm);
        } else {
            zramValue.setText("not present");
        }

        if (repo.gpu.supported) {
            gpuName.setText(repo.gpu.name);
            gpuFreq.setText(repo.gpu.currentText() + (repo.gpu.maxHz > 0
                    ? " / " + Fmt.hz(repo.gpu.maxHz) : ""));
            gpuBar.setPercent(repo.gpu.loadPercent);
        } else {
            gpuName.setText(getString(R.string.unsupported));
            gpuFreq.setText("—");
            gpuBar.setPercent(-1);
        }
    }
}
