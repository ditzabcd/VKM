package com.ditz.vkm.ui;

import android.content.Context;
import android.os.Build;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.ditz.vkm.R;
import com.ditz.vkm.core.Prefs;
import com.ditz.vkm.core.RootShell;
import com.ditz.vkm.hw.BatteryHw;
import com.ditz.vkm.hw.CpuHw;
import com.ditz.vkm.hw.GpuHw;
import com.ditz.vkm.hw.Hardware;
import com.ditz.vkm.hw.MemHw;
import com.ditz.vkm.hw.ProcParsers;
import com.ditz.vkm.hw.StorageHw;
import com.ditz.vkm.hw.ThermalHw;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Dashboard: identity, root status, live telemetry and cached summaries. */
public final class OverviewPage extends BasePage {
    @Override
    protected void build(LinearLayout root) {
        Context c = requireContext();
        Hardware h = Hardware.get();

        LinearLayout hero = card(root);
        hero.setPadding(Ui.dp(c, 20), Ui.dp(c, 24), Ui.dp(c, 20), Ui.dp(c, 12));
        TextView brand = Ui.medium(c, "Your device, at a glance", 28f, R.attr.vkm_text);
        hero.addView(brand);
        TextView sub = Ui.text(c, "VKM / SYSTEM OVERVIEW", 11f, R.attr.vkm_accent);
        sub.setLetterSpacing(0.1f);
        sub.setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 16));
        hero.addView(sub);
        hero.addView(Ui.text(c, Build.MANUFACTURER + " " + Build.MODEL + " · Android "
                + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")", 13f, R.attr.vkm_text));
        hero.addView(Ui.text(c, "Kernel " + nz(h.kernelRelease), 12.5f, R.attr.vkm_text2));
        boolean rooted = RootShell.available();
        RowView rootRow = new RowView(c, "Root access", "Provider and uid check");
        rootRow.setStatus(rooted ? "ROOT" : "NO ROOT", rooted ? R.attr.vkm_ok : R.attr.vkm_err);
        rootRow.setValue(rooted ? RootShell.provider() + " · " + RootShell.detail() : RootShell.detail());
        hero.addView(rootRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        section(root, "Live");
        LinearLayout live = card(root);
        SparkView cpuSpark = new SparkView(c, 48);
        live.addView(Ui.text(c, "CPU utilization history (while this page is visible)", 11.5f, R.attr.vkm_text2));
        live.addView(cpuSpark, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Ui.dp(c, 88)));
        divider(live);

        List<String> lp = new ArrayList<>();
        lp.add("/proc/stat");
        lp.add("/proc/meminfo");
        add(lp, h.battery.capPath);
        add(lp, h.battery.statusPath);
        add(lp, h.battery.tempPath);
        for (ThermalHw.Zone z : h.thermal.zones) {
            add(lp, z.tempPath);
        }
        if (h.gpu.utilPath != null) {
            add(lp, h.gpu.utilPath);
        }
        if (h.gpu.hasStatus) {
            add(lp, h.gpu.statusPath);
        }
        if (h.gpu.hasGedCur) {
            add(lp, h.gpu.gedCurPath);
        }
        add(lp, h.gpu.curPath);
        String[] paths = lp.toArray(new String[0]);

        LinearLayout first = new LinearLayout(c);
        live.addView(first);
        TextView cpuValue = metric(first, "CPU", "Processor load");
        TextView memValue = metric(first, "MEMORY", "RAM in use");
        LinearLayout second = new LinearLayout(c);
        live.addView(second);
        TextView gpuValue = metric(second, "GPU", "Graphics clock");
        TextView batteryValue = metric(second, "BATTERY", "Charge level");
        ProcParsers.CpuTimes[] lastStat = new ProcParsers.CpuTimes[1];
        bind(m -> {
            ProcParsers.CpuTimes cur = ProcParsers.parseStat(m.get("/proc/stat"));
            int util = ProcParsers.cpuUtil(lastStat[0], cur);
            lastStat[0] = cur;
            if (util >= 0) {
                cpuSpark.push(util);
            }
            Ui.updateText(cpuValue, util >= 0 ? util + "%" : "—");
            MemHw.applyMeminfo(h.mem, m.get("/proc/meminfo"));
            Ui.updateText(memValue, h.mem.totalKb > 0
                    ? MemHw.percent(MemHw.usedKb(h.mem), h.mem.totalKb) + "%" : "—");
            long clock = h.gpu.curKhz(m);
            Ui.updateText(gpuValue, clock > 0 ? GpuHw.fmtFreq(clock) : "—");
            String capacity = m.get(h.battery.capPath);
            Ui.updateText(batteryValue, capacity == null ? "—" : capacity.trim() + "%");
        }, paths);

        RowView gpuUtil = info(live, "GPU utilization", "Driver utilization node when exposed", m -> {
            int u = h.gpu.utilPercent(m);
            return u >= 0 ? u + " %" : "—";
        }, paths);
        gpuUtil.setStatus("LIVE", R.attr.vkm_ok);

        RowView mem = info(live, "Memory", "Used (total - available) / total", m -> {
            MemHw.applyMeminfo(h.mem, m.get("/proc/meminfo"));
            long used = MemHw.usedKb(h.mem);
            return MemHw.gb(used) + " / " + MemHw.gb(h.mem.totalKb)
                    + " (" + MemHw.percent(used, h.mem.totalKb) + "%)";
        }, paths);
        mem.setStatus("LIVE", R.attr.vkm_ok);

        RowView bat = info(live, "Battery", "Level and charging state", m -> {
            String cap = m.get(h.battery.capPath);
            String st = m.get(h.battery.statusPath);
            return (cap == null ? "—" : cap.trim() + "%") + " · " + (st == null ? "—" : st.trim());
        }, paths);
        bat.setStatus("LIVE", R.attr.vkm_ok);

        RowView cpuTemp = info(live, "CPU temperature", "Hottest matching thermal zone", m ->
                ThermalHw.fmt(h.thermal.cpuTempC(m)), paths);
        cpuTemp.setStatus("LIVE", R.attr.vkm_ok);
        RowView gpuTemp = info(live, "GPU temperature", "Matching GPU thermal zone", m ->
                ThermalHw.fmt(h.thermal.gpuTempC(m)), paths);
        gpuTemp.setStatus("LIVE", R.attr.vkm_ok);
        RowView batTemp = info(live, "Battery temperature", "Power supply temp", m ->
                BatteryHw.fmtTemp(BatteryHw.tempC(m.get(h.battery.tempPath))), paths);
        batTemp.setStatus("LIVE", R.attr.vkm_ok);

        section(root, "Summary");
        LinearLayout sum = card(root);
        staticRow(sum, "CPU clusters", "Discovered cpufreq policies", h.cpu.topologySummary());
        staticRow(sum, "GPU", "Mali / MediaTek discovery", h.gpu.discovered()
                ? h.gpu.name + " · " + nz(h.gpu.driver) + " · " + nz(h.gpu.model) : "Unavailable");
        staticRow(sum, "Memory", "Total RAM and zram presence", MemHw.gb(h.mem.totalKb)
                + " · zram " + (h.mem.hasZram ? "present" : "not found"));
        String st = "No block device discovered";
        if (!h.storage.devices.isEmpty()) {
            StorageHw.Dev d = h.storage.devices.get(0);
            st = h.storage.devices.size() + " device(s) · " + d.name + " · " + StorageHw.fmtSize(d.sizeBytes);
        }
        staticRow(sum, "Storage", "Detected block devices", st);
        staticRow(sum, "Active profile", "From local profile store", Prefs.activeProfile(c));
        staticRow(sum, "Kernel", "Live kernel release", nz(h.kernelRelease));
    }

    private void add(List<String> list, String p) {
        if (p != null && !list.contains(p)) {
            list.add(p);
        }
    }

    private TextView metric(LinearLayout row, String label, String detail) {
        Context c = requireContext();
        LinearLayout cell = new LinearLayout(c);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setPadding(Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16));
        cell.setBackground(Ui.pill(c, android.graphics.Color.TRANSPARENT,
                Ui.color(c, R.attr.vkm_surface2)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(c, 4), Ui.dp(c, 8), Ui.dp(c, 4), 0);
        row.addView(cell, lp);
        TextView title = Ui.medium(c, label, 11, R.attr.vkm_accent);
        title.setLetterSpacing(0.08f);
        cell.addView(title);
        TextView value = Ui.medium(c, "—", 25, R.attr.vkm_text);
        value.setFontFeatureSettings("tnum");
        value.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 6));
        cell.addView(value);
        cell.addView(Ui.text(c, detail, 11, R.attr.vkm_text2));
        return value;
    }
}
