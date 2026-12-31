package com.ditz.vkm.ui;

import android.content.Context;
import android.widget.LinearLayout;

import com.ditz.vkm.R;
import com.ditz.vkm.core.ValueCheck;
import com.ditz.vkm.hw.GpuHw;
import com.ditz.vkm.hw.Hardware;
import com.ditz.vkm.hw.ThermalHw;

import java.util.ArrayList;
import java.util.List;

/** MediaTek-first GPU page: Mali devfreq, /sys/kernel/gpu, GPUFreq v2 and GED. */
public final class GpuPage extends BasePage {
    @Override
    protected void build(LinearLayout root) {
        Context c = requireContext();
        Hardware h = Hardware.get();
        GpuHw gpu = h.gpu;
        Ui.header(root, "Graphics", "GPU activity and the controls exposed by your kernel.");

        section(root, "GPU");
        if (!gpu.discovered()) {
            LinearLayout box = card(root);
            unsupported(box, "GPU", "No devfreq, /sys/kernel/gpu, GPUFreq v2 or GED interface discovered");
            return;
        }

        List<String> lp = new ArrayList<>();
        if (gpu.utilPath != null) {
            lp.add(gpu.utilPath);
        }
        if (gpu.hasStatus) {
            lp.add(gpu.statusPath);
        }
        if (gpu.hasGedCur) {
            lp.add(gpu.gedCurPath);
        }
        if (gpu.curPath != null) {
            lp.add(gpu.curPath);
        }
        for (ThermalHw.Zone z : h.thermal.zones) {
            lp.add(z.tempPath);
        }
        String[] paths = lp.toArray(new String[0]);

        LinearLayout id = card(root);
        staticRow(id, "Identity", "Resolved GPU driver", gpu.name + " · " + nz(gpu.driver));
        staticRow(id, "Model / node", "Detected device name", nz(gpu.model));
        staticRow(id, "Base", "Selected interface", nz(gpu.base));
        staticRow(id, "MTK interfaces", "Detected vendor nodes",
                "gpufreqv2=" + gpu.hasStatus + " · GED util=" + gpu.hasGedUtil
                        + " · GED cur=" + gpu.hasGedCur + " · target OPP=" + gpu.hasOppIndex);

        LinearLayout live = card(root);
        info(live, "Current frequency", "GPUFreq status → GED → devfreq precedence",
                m -> {
                    long k = gpu.curKhz(m);
                    return k > 0 ? GpuHw.fmtFreq(k) : "—";
                }, paths).setStatus("LIVE", R.attr.vkm_ok);
        info(live, "Utilization", "GED or driver load node",
                m -> {
                    int u = gpu.utilPercent(m);
                    return u >= 0 ? u + " %" : "—";
                }, paths).setStatus("LIVE", R.attr.vkm_ok);
        info(live, "GPU temperature", "Matching thermal zone",
                m -> ThermalHw.fmt(h.thermal.gpuTempC(m)), paths).setStatus("LIVE", R.attr.vkm_ok);

        StringBuilder fl = new StringBuilder();
        for (long f : gpu.freqsKhz) {
            if (fl.length() > 0) {
                fl.append(" · ");
            }
            fl.append(GpuHw.fmtFreq(f));
        }
        LinearLayout table = card(root);
        staticRow(table, "Available frequencies", "Driver OPP table", fl.length() == 0 ? "—" : fl.toString());
        staticRow(table, "Governors", "available_governors / gpu_available_governor",
                gpu.governors.length == 0 ? "—" : String.join(" · ", gpu.governors));

        section(root, "Controls");
        LinearLayout ctl = card(root);
        boolean any = false;
        if (gpu.canWriteGovernor() && gpu.govPath != null) {
            any = true;
            dropdownRow(ctl, "GPU governor", "Writes " + gpu.govPath, gpu.govPath, gpu.governors, null);
        }
        if (gpu.canWriteFreq() && gpu.minPath != null) {
            any = true;
            sliderRow(ctl, "Min frequency", "Writes " + gpu.minPath, gpu.minPath,
                    gpu.freqValues(), gpu.freqLabels(), null);
        }
        if (gpu.canWriteFreq() && gpu.maxPath != null) {
            any = true;
            sliderRow(ctl, "Max frequency", "Writes " + gpu.maxPath, gpu.maxPath,
                    gpu.freqValues(), gpu.freqLabels(), null);
        }
        if (gpu.hasOppIndex && gpu.opps.length > 0) {
            any = true;
            String[] values = new String[gpu.opps.length];
            String[] labels = new String[gpu.opps.length];
            for (int i = 0; i < gpu.opps.length; i++) {
                values[i] = String.valueOf(gpu.opps[i][0]);
                labels[i] = gpu.opps[i][0] + " · " + GpuHw.fmtFreq(gpu.opps[i][1]);
            }
            sliderRow(ctl, "Target OPP index", "Writes /proc/gpufreqv2/fix_target_opp_index (unverified)",
                    gpu.oppIndexPath, values, labels,
                    v -> {
                        String err = ValueCheck.validateIntRange(v, 0, 1000);
                        return err != null ? err : ValueCheck.validateOneOf(v, java.util.Arrays.asList(values));
                    });
        }
        if (!any) {
            unsupported(ctl, "GPU controls", "No writable GPU governor, frequency or OPP interface discovered");
        }
    }
}
