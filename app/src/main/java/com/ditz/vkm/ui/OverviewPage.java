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
        TextView brand = Ui.medium(c, "VKM", 28f, R.attr.vkm_text);
        hero.addView(brand);
        TextView sub = Ui.text(c, "Void Kernel Manager", 13f, R.attr.vkm_text2);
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
                Ui.dp(c, 58)));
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

        ProcParsers.CpuTimes[] lastStat = new ProcParsers.CpuTimes[1];
        RowView cpuRow = info(live, "CPU utilization", "Computed from /proc/stat deltas", m -> {
            ProcParsers.CpuTimes cur = ProcParsers.parseStat(m.get("/proc/stat"));
            int util = ProcParsers.cpuUtil(lastStat[0], cur);
            lastStat[0] = cur;
            if (util >= 0) {
                cpuSpark.push(util);
                return util + " %";
            }
            return "—";
        }, paths);
        cpuRow.setStatus("LIVE", R.attr.vkm_ok);

        RowView gpuUtil = info(live, "GPU utilization", "Driver utilization node when exposed", m -> {
            int u = h.gpu.utilPercent(m);
            return u >= 0 ? u + " %" : "—";
        }, paths);
        gpuUtil.setStatus("LIVE", R.attr.vkm_ok);

        RowView gpuFreq = info(live, "GPU clock", "Real driver clock when available", m -> {
            long k = h.gpu.curKhz(m);
            return k > 0 ? GpuHw.fmtFreq(k) : "—";
        }, paths);
        gpuFreq.setStatus("LIVE", R.attr.vkm_ok);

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
}
