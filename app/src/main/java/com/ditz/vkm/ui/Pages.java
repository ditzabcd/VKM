package com.ditz.vkm.ui;

import android.content.Context;
import android.view.Display;
import android.util.DisplayMetrics;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.ditz.vkm.R;
import com.ditz.vkm.core.RootShell;
import com.ditz.vkm.core.Sysfs;
import com.ditz.vkm.core.ValueCheck;
import com.ditz.vkm.hw.BatteryHw;
import com.ditz.vkm.hw.Hardware;
import com.ditz.vkm.hw.MemHw;
import com.ditz.vkm.hw.ProcParsers;
import com.ditz.vkm.hw.StorageHw;
import com.ditz.vkm.hw.ThermalHw;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Builders for the secondary pages. */
public final class Pages {
    public static final String MEMORY = "memory";
    public static final String STORAGE = "storage";
    public static final String THERMAL = "thermal";
    public static final String BATTERY = "battery";
    public static final String DISPLAY = "display";
    public static final String INPUT = "input";
    public static final String SOUND = "sound";
    public static final String NETWORK = "network";
    public static final String KERNEL = "kernel";
    public static final String TOOLS = "tools";
    public static final String SETTINGS = "settings";

    private Pages() {
    }

    public static String titleOf(String key) {
        if (key == null) {
            return "VKM";
        }
        switch (key) {
            case MEMORY: return "Memory";
            case STORAGE: return "Storage";
            case THERMAL: return "Thermal";
            case BATTERY: return "Battery";
            case DISPLAY: return "Display";
            case INPUT: return "Input";
            case SOUND: return "Sound";
            case NETWORK: return "Network";
            case KERNEL: return "Kernel";
            case TOOLS: return "Tools";
            case SETTINGS: return "Settings";
            default: return "VKM";
        }
    }

    public static void build(BasePage page, String key, LinearLayout root) {
        if (key == null) {
            key = "";
        }
        switch (key) {
            case MEMORY: memory(page, root); break;
            case STORAGE: storage(page, root); break;
            case THERMAL: thermal(page, root); break;
            case BATTERY: battery(page, root); break;
            case DISPLAY: display(page, root); break;
            case INPUT: input(page, root); break;
            case SOUND: sound(page, root); break;
            case NETWORK: network(page, root); break;
            case KERNEL: kernel(page, root); break;
            case TOOLS: ToolsPage.build(page, root); break;
            case SETTINGS: SettingsPage.build(page, root); break;
            default: break;
        }
    }

    private static void add(List<String> list, String p) {
        if (p != null && !list.contains(p)) {
            list.add(p);
        }
    }

    private static void memory(BasePage page, LinearLayout root) {
        Context c = page.requireContext();
        Hardware h = Hardware.get();
        MemHw mem = h.mem;
        List<String> lp = new ArrayList<>();
        add(lp, mem.meminfoPath);
        add(lp, mem.swapsPath);
        add(lp, mem.pressurePath);
        add(lp, mem.swappinessPath);
        add(lp, mem.vfsCachePath);
        add(lp, mem.dirtyRatioPath);
        add(lp, mem.dirtyBgPath);
        add(lp, "/sys/block/zram0/disksize");
        add(lp, "/sys/block/zram0/comp_algorithm");
        add(lp, "/sys/block/zram0/mm_stat");
        String[] paths = lp.toArray(new String[0]);

        page.section(root, "RAM");
        LinearLayout box = page.card(root);
        page.info(box, "Total RAM", "/proc/meminfo MemTotal",
                m -> {
                    MemHw.applyMeminfo(mem, m.get(mem.meminfoPath));
                    return MemHw.gb(mem.totalKb);
                }, paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Used", "Total - MemAvailable",
                m -> {
                    MemHw.applyMeminfo(mem, m.get(mem.meminfoPath));
                    return MemHw.gb(MemHw.usedKb(mem)) + " (" + MemHw.percent(MemHw.usedKb(mem), mem.totalKb) + "%)";
                }, paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Available", "MemAvailable",
                m -> {
                    MemHw.applyMeminfo(mem, m.get(mem.meminfoPath));
                    return MemHw.gb(mem.availKb);
                }, paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Cached", "Cached + SReclaimable",
                m -> {
                    MemHw.applyMeminfo(mem, m.get(mem.meminfoPath));
                    return MemHw.gb(mem.cachedKb);
                }, paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Buffers", "Buffers",
                m -> {
                    MemHw.applyMeminfo(mem, m.get(mem.meminfoPath));
                    return MemHw.gb(mem.buffersKb);
                }, paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Swap", "SwapTotal / SwapFree",
                m -> {
                    MemHw.applyMeminfo(mem, m.get(mem.meminfoPath));
                    long used = Math.max(0, mem.swapTotalKb - mem.swapFreeKb);
                    return MemHw.mb(used) + " / " + MemHw.mb(mem.swapTotalKb);
                }, paths).setStatus("LIVE", R.attr.vkm_ok);

        page.section(root, "Zram");
        LinearLayout zbox = page.card(root);
        if (mem.hasZram) {
            page.info(zbox, "Disksize", "/sys/block/zram0/disksize",
                    m -> ProcParsers.parseLong(m.get("/sys/block/zram0/disksize"), 0) <= 0
                            ? "—" : MemHw.mb(ProcParsers.parseLong(m.get("/sys/block/zram0/disksize"), 0) / 1024),
                    paths).setStatus("LIVE", R.attr.vkm_ok);
            page.info(zbox, "Compression algorithm", "comp_algorithm",
                    m -> nz(m.get("/sys/block/zram0/comp_algorithm")), paths);
            page.info(zbox, "Compression stats", "mm_stat",
                    m -> nz(m.get("/sys/block/zram0/mm_stat")), paths);
        } else {
            page.unsupported(zbox, "Zram", "No /sys/block/zram0 block device discovered");
        }

        page.section(root, "Pressure");
        LinearLayout pbox = page.card(root);
        if (mem.hasPressure) {
            page.info(pbox, "Memory pressure", "/proc/pressure/memory",
                    m -> nz(m.get(mem.pressurePath)), paths).setStatus("LIVE", R.attr.vkm_ok);
        } else {
            page.unsupported(pbox, "PSI memory pressure", "No /proc/pressure/memory on this kernel");
        }

        page.section(root, "VM tunables");
        LinearLayout tbox = page.card(root);
        Map<String, String> probe = Sysfs.readMany(Arrays.asList(
                mem.swappinessPath, mem.vfsCachePath, mem.dirtyRatioPath, mem.dirtyBgPath));
        if (probe.get(mem.swappinessPath) != null) {
            String[] vals = sequence(0, 200, 5);
            page.sliderRow(tbox, "Swappiness", "Writes /proc/sys/vm/swappiness", mem.swappinessPath,
                    vals, vals, null);
        }
        if (probe.get(mem.vfsCachePath) != null) {
            String[] vals = {"1", "5", "10", "20", "50", "100", "200", "500", "1000"};
            page.sliderRow(tbox, "VFS cache pressure", "Writes /proc/sys/vm/vfs_cache_pressure",
                    mem.vfsCachePath, vals, vals, null);
        }
        if (probe.get(mem.dirtyRatioPath) != null) {
            String[] vals = {"0", "5", "10", "20", "30", "40", "50", "60", "80", "100"};
            page.sliderRow(tbox, "Dirty ratio", "Writes /proc/sys/vm/dirty_ratio",
                    mem.dirtyRatioPath, vals, vals, null);
        }
        if (probe.get(mem.dirtyBgPath) != null) {
            String[] vals = {"0", "5", "10", "20", "30", "40", "50", "60", "80", "100"};
            page.sliderRow(tbox, "Dirty background ratio", "Writes /proc/sys/vm/dirty_background_ratio",
                    mem.dirtyBgPath, vals, vals, null);
        }
        if (probe.get(mem.swappinessPath) == null && probe.get(mem.vfsCachePath) == null
                && probe.get(mem.dirtyRatioPath) == null && probe.get(mem.dirtyBgPath) == null) {
            page.unsupported(tbox, "VM tunables", "No writable /proc/sys/vm tunable discovered");
        }
        page.staticRow(tbox, "LMKD and memory protection",
                "VKM never disables LMKD or applies aggressive memory-kill settings", "Untouched");
    }

    private static void storage(BasePage page, LinearLayout root) {
        Hardware h = Hardware.get();
        page.section(root, "Block devices");
        if (h.storage.devices.isEmpty()) {
            page.unsupported(page.card(root), "Storage", "No supported block device found under /sys/block");
            return;
        }
        for (StorageHw.Dev d : h.storage.devices) {
            LinearLayout box = page.card(root);
            page.staticRow(box, d.name, "Block device", StorageHw.fmtSize(d.sizeBytes));
            page.info(box, "I/O scheduler", "queue/scheduler",
                    m -> nz(m.get(d.schedulerPath)), d.schedulerPath);
            page.info(box, "Read ahead", "queue/read_ahead_kb",
                    m -> nz(m.get(d.readAheadPath)) + " KB", d.readAheadPath);
            page.info(box, "Queue depth", "queue/nr_requests",
                    m -> nz(m.get(d.base + "/queue/nr_requests")), d.base + "/queue/nr_requests");
            page.info(box, "Rotational", "queue/rotational",
                    m -> "1".equals(m.get(d.base + "/queue/rotational")) ? "Yes" : "No",
                    d.base + "/queue/rotational");
            page.staticRow(box, "Model", "device/model", nz(d.model));
            page.info(box, "I/O statistics", "queue stats",
                    m -> nz(m.get(d.base + "/stat")), d.base + "/stat");
            page.divider(box);
            if (d.schedulers.length > 1) {
                page.dropdownRow(box, "Scheduler", "Writes queue/scheduler from driver list",
                        d.schedulerPath, d.schedulers, null);
            } else {
                page.unsupported(box, "Scheduler control", "Only one scheduler exposed by the driver");
            }
            if (d.readAheadKb >= 0) {
                String[] vals = {"0", "64", "128", "256", "512", "1024", "2048"};
                page.sliderRow(box, "Read ahead control", "Writes queue/read_ahead_kb",
                        d.readAheadPath, vals, vals,
                        v -> ValueCheck.validateIntRange(v, 0, 65536));
            }
        }
        page.section(root, "Filesystems");
        LinearLayout fs = page.card(root);
        page.info(fs, "Mounted root and /data", "/proc/mounts",
                m -> mountFor(m.get("/proc/mounts"), "/") + " · /data: " + mountFor(m.get("/proc/mounts"), "/data"),
                "/proc/mounts");
        page.staticRow(fs, "Destructive operations",
                "Format, erase, repartition and filesystem changes are not implemented", "Disabled");
    }

    private static void thermal(BasePage page, LinearLayout root) {
        Context c = page.requireContext();
        Hardware h = Hardware.get();
        ThermalHw t = h.thermal;
        page.section(root, "Temperatures");
        LinearLayout box = page.card(root);
        List<String> lp = new ArrayList<>();
        for (ThermalHw.Zone z : t.zones) {
            add(lp, z.tempPath);
        }
        add(lp, h.battery.tempPath);
        String[] paths = lp.toArray(new String[0]);

        SparkView chart = new SparkView(c, 48);
        box.addView(Ui.text(c, "Hottest zone history (active page only)", 11.5f, R.attr.vkm_text2));
        box.addView(chart, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 56)));
        page.divider(box);

        page.info(box, "Hottest zone", "Maximum valid thermal zone",
                m -> {
                    float v = t.hottestC(m);
                    if (v > 0) {
                        chart.push(v);
                    }
                    return ThermalHw.fmt(v);
                }, paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "CPU temperature", "cpu / tscpu / soc / cluster zones",
                m -> ThermalHw.fmt(t.cpuTempC(m)), paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "GPU temperature", "gpu / mali zones",
                m -> ThermalHw.fmt(t.gpuTempC(m)), paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Battery temperature", "Battery power supply",
                m -> BatteryHw.fmtTemp(BatteryHw.tempC(m.get(h.battery.tempPath))), paths)
                .setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Charging temperature", "charger / usb / vbus zones",
                m -> ThermalHw.fmt(t.maxTemp(m, "charger", "usb", "vbus")), paths);

        page.section(root, "Zones");
        LinearLayout zbox = page.card(root);
        if (t.zones.isEmpty()) {
            page.unsupported(zbox, "Thermal zones", "No valid thermal_zone*/temp discovered");
        } else {
            for (ThermalHw.Zone z : t.zones) {
                page.info(zbox, z.id + " · " + z.type, z.tempPath,
                        m -> ThermalHw.fmt(ThermalHw.parseZoneTemp(m.get(z.tempPath))), z.tempPath);
            }
        }
        page.section(root, "Configuration");
        LinearLayout cbox = page.card(root);
        if (t.hasSconfig) {
            page.info(cbox, "Thermal sconfig", "Read-only MediaTek thermal profile", m -> nz(m.get(t.sconfigPath)),
                    t.sconfigPath);
        } else {
            page.unsupported(cbox, "Thermal sconfig", "No thermal_message/sconfig on this kernel");
        }
        page.staticRow(cbox, "Thermal protection",
                "VKM never disables thermal throttling, cooling devices or protection services",
                "Untouched");
    }

    private static void battery(BasePage page, LinearLayout root) {
        Hardware h = Hardware.get();
        BatteryHw b = h.battery;
        page.section(root, "Battery");
        LinearLayout box = page.card(root);
        if (b.base == null || b.base.isEmpty()) {
            page.unsupported(box, "Battery", "No battery power_supply discovered");
            return;
        }
        List<String> lp = new ArrayList<>();
        for (String p : b.pathMap().values()) {
            add(lp, p);
        }
        String[] paths = lp.toArray(new String[0]);

        page.info(box, "Level", "capacity", m -> {
            String v = m.get(b.capPath);
            return v == null ? "—" : v.trim() + " %";
        }, paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Status", "status", m -> nz(m.get(b.statusPath)), paths)
                .setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Temperature", "temp", m ->
                BatteryHw.fmtTemp(BatteryHw.tempC(m.get(b.tempPath))), paths)
                .setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Voltage", "voltage_now", m ->
                BatteryHw.fmtMicroVolt(m.get(b.voltPath)), paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Current", "current_now", m ->
                BatteryHw.fmtMicroAmp(m.get(b.curPath)), paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Charge counter", "charge_counter", m ->
                BatteryHw.fmtCharge(m.get(b.chargeCounterPath), true), paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Charge full", "charge_full", m ->
                BatteryHw.fmtCharge(m.get(b.chargeFullPath), true), paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Design capacity", "charge_full_design", m ->
                BatteryHw.fmtCharge(m.get(b.chargeFullDesignPath), true), paths).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Health", "health (only if kernel reports it)", m ->
                nz(m.get(b.healthPath)), paths);
        page.info(box, "Technology", "technology", m -> nz(m.get(b.techPath)), paths);
        page.info(box, "Cycle count", "cycle_count", m -> nz(m.get(b.cyclePath)), paths);
        page.info(box, "USB / charger", "online · type", m -> {
            String online = m.get(b.usbOnlinePath);
            String type = m.get(b.usbTypePath);
            return (online == null ? "—" : online.trim()) + " · " + (type == null ? "—" : type.trim());
        }, paths);
        page.info(box, "USB voltage / current", "charger power supply", m ->
                BatteryHw.fmtMicroVolt(m.get(b.usbVoltPath)) + " · " + BatteryHw.fmtMicroAmp(m.get(b.usbCurPath)),
                paths);

        page.section(root, "Charging controls");
        LinearLayout ctl = page.card(root);
        boolean any = false;
        if (b.hasChargeLimit) {
            any = true;
            String[] vals = {"60", "65", "70", "75", "80", "85", "90", "95", "100"};
            page.sliderRow(ctl, "Charge limit", "Writes charge_control_end_threshold",
                    b.chargeLimitPath, vals, vals, v -> ValueCheck.validateIntRange(v, 1, 100));
        }
        if (b.hasChargingEnable) {
            any = true;
            page.switchRow(ctl, "Charging enabled", "Writes " + b.chargingEnabledPath,
                    b.chargingEnabledPath, null);
        }
        if (!any) {
            page.unsupported(ctl, "Charging controls",
                    "No charge limit or charging enable interface exposed by this kernel");
        }
    }

    private static void display(BasePage page, LinearLayout root) {
        Context c = page.requireContext();
        Hardware h = Hardware.get();
        page.section(root, "Panel");
        LinearLayout info = page.card(root);
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        Display display = page.requireActivity().getWindowManager().getDefaultDisplay();
        page.staticRow(info, "Resolution", "Logical display", dm.widthPixels + " × " + dm.heightPixels);
        page.staticRow(info, "Density", "Display metrics", dm.densityDpi + " dpi");
        page.staticRow(info, "Refresh rate", "Display mode", String.format(java.util.Locale.US, "%.1f Hz",
                display.getRefreshRate()));

        page.section(root, "Backlight");
        LinearLayout box = page.card(root);
        if (!h.hasBacklight || h.backlightMax <= 0) {
            page.unsupported(box, "Backlight", "No /sys/class/backlight device discovered");
            return;
        }
        page.info(box, "Max brightness", "max_brightness", m -> nz(m.get(h.backlightMaxPath)),
                h.backlightMaxPath).setStatus("LIVE", R.attr.vkm_ok);
        page.info(box, "Brightness", "brightness", m -> nz(m.get(h.backlightBrightnessPath)),
                h.backlightBrightnessPath).setStatus("LIVE", R.attr.vkm_ok);
        if (h.backlightActualPath != null) {
            page.info(box, "Actual brightness", "actual_brightness", m -> nz(m.get(h.backlightActualPath)),
                    h.backlightActualPath).setStatus("LIVE", R.attr.vkm_ok);
        }
        List<String> values = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        int steps = 20;
        for (int i = 0; i <= steps; i++) {
            long raw = Math.max(1, Math.round(h.backlightMax * (i / (double) steps)));
            String v = String.valueOf(raw);
            if (!values.contains(v)) {
                values.add(v);
                labels.add(i == 0 ? "Minimum" : (i * 100 / steps) + "%");
            }
        }
        final long max = h.backlightMax;
        page.sliderRow(box, "Brightness control", "Writes backlight brightness (unverified)",
                h.backlightBrightnessPath, values.toArray(new String[0]), labels.toArray(new String[0]),
                v -> {
                    String err = ValueCheck.validateIntRange(v, 1, max);
                    return err != null ? err : ValueCheck.validateOneOf(v, values);
                });
    }

    private static void input(BasePage page, LinearLayout root) {
        Hardware h = Hardware.get();
        page.section(root, "Input devices");
        LinearLayout info = page.card(root);
        page.staticRow(info, "Input device count", "/proc/bus/input/devices",
                String.valueOf(countInputDevices(h.inputDevicesRaw)));
        page.staticRow(info, "Names", "Discovered input names", inputNames(h.inputDevicesRaw));

        page.section(root, "Touch and gesture nodes");
        LinearLayout box = page.card(root);
        if (h.touchNodes.isEmpty()) {
            page.unsupported(box, "Touch nodes", "No known touch gesture sysfs/procfs node discovered");
            return;
        }
        for (Map.Entry<String, String> e : h.touchNodes.entrySet()) {
            String path = e.getKey();
            String raw = e.getValue();
            if ("0".equals(raw.trim()) || "1".equals(raw.trim())) {
                page.switchRow(box, path.substring(path.lastIndexOf('/') + 1), path, path, null);
            } else {
                page.info(box, path.substring(path.lastIndexOf('/') + 1), path, m -> nz(m.get(path)), path);
            }
        }
        page.staticRow(box, "Safety", "Changes go through validation, read-back and rollback", "Unverified");
    }

    private static void sound(BasePage page, LinearLayout root) {
        Hardware h = Hardware.get();
        page.section(root, "Sound");
        LinearLayout info = page.card(root);
        page.staticRow(info, "ALSA cards", "/proc/asound/cards", nz(h.asoundCards));
        page.staticRow(info, "Sound devices", "/sys/class/sound",
                h.soundDevices.length == 0 ? "—" : String.join(" · ", h.soundDevices));
        page.section(root, "Controls");
        LinearLayout box = page.card(root);
        page.unsupported(box, "Kernel sound controls",
                "No validated MediaTek sound gain or codec control interface discovered");
    }

    private static void network(BasePage page, LinearLayout root) {
        Hardware h = Hardware.get();
        page.section(root, "TCP congestion control");
        LinearLayout box = page.card(root);
        String currentPath = "/proc/sys/net/ipv4/tcp_congestion_control";
        page.info(box, "Current algorithm", currentPath, m -> nz(m.get(currentPath)), currentPath)
                .setStatus("LIVE", R.attr.vkm_ok);
        page.staticRow(box, "Available algorithms", "tcp_available_congestion_control",
                h.tcpAvailable.length == 0 ? "—" : String.join(" · ", h.tcpAvailable));
        if (h.tcpAvailable.length > 0) {
            page.dropdownRow(box, "Congestion control", "Writes " + currentPath,
                    currentPath, h.tcpAvailable, null);
        } else {
            page.unsupported(box, "Congestion control", "No available congestion control list discovered");
        }

        page.section(root, "Interfaces");
        LinearLayout ibox = page.card(root);
        List<String> lp = new ArrayList<>();
        for (String name : h.networkIfaces) {
            add(lp, "/sys/class/net/" + name + "/operstate");
        }
        String[] paths = lp.toArray(new String[0]);
        page.info(ibox, "Network interfaces", "operstate per interface",
                m -> interfaceState(m, h.networkIfaces), paths).setStatus("LIVE", R.attr.vkm_ok);
    }

    private static void kernel(BasePage page, LinearLayout root) {
        Hardware h = Hardware.get();
        page.section(root, "Kernel");
        LinearLayout box = page.card(root);
        page.staticRow(box, "Release", "Live kernel release", nz(h.kernelRelease));
        page.staticRow(box, "Root provider", "Detected root implementation",
                RootShell.available() ? RootShell.provider() + " · " + RootShell.detail() : "Not available");
        page.info(box, "Version", "/proc/version", m -> nz(m.get("/proc/version")), "/proc/version");
        page.info(box, "Command line", "/proc/cmdline", m -> nz(m.get("/proc/cmdline")), "/proc/cmdline");
        page.info(box, "Uptime", "/proc/uptime", m -> nz(m.get("/proc/uptime")), "/proc/uptime");
        page.info(box, "SELinux enforce", "/sys/fs/selinux/enforce",
                m -> nz(m.get("/sys/fs/selinux/enforce")), "/sys/fs/selinux/enforce");
        page.info(box, "Entropy available", "/proc/sys/kernel/random/entropy_avail",
                m -> nz(m.get("/proc/sys/kernel/random/entropy_avail")),
                "/proc/sys/kernel/random/entropy_avail");
        page.info(box, "Loaded modules", "/proc/modules", m -> {
            String raw = m.get("/proc/modules");
            return raw == null ? "—" : raw.split("\\R").length + " modules";
        }, "/proc/modules");
        page.info(box, "Printk console level", "Read-only kernel logging setting",
                m -> nz(m.get("/proc/sys/kernel/printk")), "/proc/sys/kernel/printk");
        page.info(box, "Wakeup sources", "/sys/kernel/debug/wakeup_sources (read-only)",
                m -> {
                    String raw = m.get("/sys/kernel/debug/wakeup_sources");
                    if (raw == null) {
                        return "Unavailable";
                    }
                    int n = Math.max(0, raw.split("\\R").length - 1);
                    return n + " entries";
                }, "/sys/kernel/debug/wakeup_sources");

        page.section(root, "Feature detection");
        LinearLayout feat = page.card(root);
        String state = "CPU clusters: " + h.cpu.clusters.size()
                + " · GPU: " + (h.gpu.discovered() ? "available" : "unavailable")
                + " · thermal zones: " + h.thermal.zones.size()
                + " · battery: " + (h.battery.base == null || h.battery.base.isEmpty() ? "unavailable" : "available")
                + " · storage: " + h.storage.devices.size();
        page.staticRow(feat, "Discovered interfaces", "Cached hardware discovery", state);
        page.unsupported(feat, "Kernel logging controls",
                "Only read-only printk visibility is offered; VKM does not disable kernel logging");
    }

    private static String[] sequence(int start, int end, int step) {
        List<String> vals = new ArrayList<>();
        for (int i = start; i <= end; i += step) {
            vals.add(String.valueOf(i));
        }
        return vals.toArray(new String[0]);
    }

    private static String mountFor(String raw, String point) {
        if (raw == null) {
            return "—";
        }
        for (String line : raw.split("\\R")) {
            String[] f = line.trim().split("\\s+");
            if (f.length >= 3 && f[1].equals(point)) {
                return f[0] + " (" + f[2] + ")";
            }
        }
        return "not found";
    }

    private static int countInputDevices(String raw) {
        if (raw == null) {
            return 0;
        }
        int n = 0;
        for (String line : raw.split("\\R")) {
            if (line.startsWith("N: Name=")) {
                n++;
            }
        }
        return n;
    }

    private static String inputNames(String raw) {
        if (raw == null) {
            return "—";
        }
        List<String> names = new ArrayList<>();
        for (String line : raw.split("\\R")) {
            int idx = line.indexOf("N: Name=");
            if (idx >= 0) {
                names.add(line.substring(idx + 8).trim().replace("\"", ""));
                if (names.size() >= 6) {
                    break;
                }
            }
        }
        return names.isEmpty() ? "—" : String.join(" · ", names);
    }

    private static String interfaceState(Map<String, String> data, String[] names) {
        List<String> parts = new ArrayList<>();
        for (String name : names) {
            String v = data.get("/sys/class/net/" + name + "/operstate");
            parts.add(name + "=" + (v == null ? "—" : v.trim()));
        }
        return parts.isEmpty() ? "—" : String.join(" · ", parts);
    }

    private static String nz(String v) {
        return v == null || v.trim().isEmpty() ? "—" : v.trim();
    }
}
