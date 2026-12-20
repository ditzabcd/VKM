package com.ditz.vkm.hw;

import com.ditz.vkm.core.Sysfs;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Cached hardware discovery plus lifecycle-friendly live sampling. */
public final class Hardware {
    private static volatile Hardware instance;

    public CpuHw cpu;
    public GpuHw gpu;
    public MemHw mem;
    public ThermalHw thermal;
    public BatteryHw battery;
    public StorageHw storage;
    public String kernelVersion = "";
    public String kernelRelease = "";
    public String backlightBase = "";
    public String backlightMaxPath;
    public String backlightBrightnessPath;
    public String backlightActualPath;
    public long backlightMax;
    public long backlightCur;
    public boolean hasBacklight;
    public String inputDevicesRaw = "";
    public String asoundCards = "";
    public String[] soundDevices = new String[0];
    public String[] networkIfaces = new String[0];
    public String[] tcpAvailable = new String[0];
    public final java.util.LinkedHashMap<String, String> touchNodes = new java.util.LinkedHashMap<>();

    private ProcParsers.CpuTimes prevStat;

    public static final class Sample {
        public int cpuUtil = -1;
        public int gpuUtil = -1;
        public float cpuTempC = -1;
        public float gpuTempC = -1;
        public float batTempC = -1;
        public float maxTempC = -1;
        public int batteryCap = -1;
        public String batteryStatus = "";
        public long memTotalKb;
        public long memAvailKb;
        public long gpuCurKhz = -1;
    }

    private Hardware() {
    }

    public static Hardware get() {
        Hardware h = instance;
        if (h == null) {
            synchronized (Hardware.class) {
                h = instance;
                if (h == null) {
                    h = discover();
                    instance = h;
                }
            }
        }
        return h;
    }

    public static synchronized void invalidate() {
        instance = null;
    }

    private static Hardware discover() {
        Hardware h = new Hardware();
        h.battery = BatteryHw.discover();
        h.cpu = CpuHw.discover();
        h.gpu = GpuHw.discover();
        h.mem = MemHw.discover();
        String meminfo = Sysfs.read("/proc/meminfo");
        if (meminfo != null) {
            MemHw.applyMeminfo(h.mem, meminfo);
        }
        h.thermal = ThermalHw.discover(h.battery);
        h.storage = StorageHw.discover();
        String ver = Sysfs.read("/proc/version");
        if (ver != null) {
            h.kernelVersion = ver.trim();
            String[] parts = ver.trim().split("\\s+");
            h.kernelRelease = parts.length >= 3 ? parts[2] : "";
        }
        List<String> bl = Sysfs.list("/sys/class/backlight");
        if (!bl.isEmpty()) {
            String base = "/sys/class/backlight/" + bl.get(0);
            Map<String, String> bd = Sysfs.readMany(java.util.Arrays.asList(base + "/max_brightness",
                    base + "/brightness", base + "/actual_brightness"));
            String max = bd.get(base + "/max_brightness");
            String cur = bd.get(base + "/brightness");
            if (max != null && cur != null) {
                h.hasBacklight = true;
                h.backlightBase = base;
                h.backlightMaxPath = base + "/max_brightness";
                h.backlightBrightnessPath = base + "/brightness";
                h.backlightActualPath = bd.get(base + "/actual_brightness") != null ? base + "/actual_brightness" : null;
                h.backlightMax = ProcParsers.parseLong(max, 0);
                h.backlightCur = ProcParsers.parseLong(cur, 0);
            }
        }
        String input = Sysfs.read("/proc/bus/input/devices");
        h.inputDevicesRaw = input == null ? "" : input;
        String cards = Sysfs.read("/proc/asound/cards");
        h.asoundCards = cards == null ? "" : cards;
        h.soundDevices = Sysfs.list("/sys/class/sound").toArray(new String[0]);
        h.networkIfaces = Sysfs.list("/sys/class/net").toArray(new String[0]);
        String tcp = Sysfs.read("/proc/sys/net/ipv4/tcp_available_congestion_control");
        h.tcpAvailable = CpuHw.splitTokens(tcp);
        List<String> touchCandidates = java.util.Arrays.asList(
                "/sys/android_touch/doubletap2wake",
                "/sys/android_touch/double_tap_enable",
                "/sys/android_touch/wake_gesture",
                "/sys/android_touch2/doubletap2wake",
                "/sys/android_touch2/sweep2wake",
                "/proc/touchpanel/double_tap_enable",
                "/proc/touchpanel/enable_dt2w",
                "/proc/touchpanel/sweep_wake_enable",
                "/proc/touchpanel/camera_enable",
                "/sys/devices/virtual/input/lge_touch/dt_wake_enabled",
                "/sys/devices/virtual/input/lge_touch/touch_gesture");
        Map<String, String> td = Sysfs.readMany(touchCandidates);
        for (Map.Entry<String, String> e : td.entrySet()) {
            if (e.getValue() != null) {
                h.touchNodes.put(e.getKey(), e.getValue().trim());
            }
        }
        return h;
    }

    public synchronized Sample sample() {
        Sample s = new Sample();
        List<String> paths = new ArrayList<>();
        paths.add("/proc/stat");
        paths.add("/proc/meminfo");
        if (battery.base != null && !battery.base.isEmpty()) {
            addPath(paths, battery.capPath);
            addPath(paths, battery.statusPath);
            addPath(paths, battery.tempPath);
        }
        for (ThermalHw.Zone z : thermal.zones) {
            addPath(paths, z.tempPath);
        }
        if (gpu.utilPath != null) {
            addPath(paths, gpu.utilPath);
        }
        if (gpu.hasStatus) {
            addPath(paths, gpu.statusPath);
        }
        if (gpu.hasGedCur) {
            addPath(paths, gpu.gedCurPath);
        }
        if (gpu.curPath != null) {
            addPath(paths, gpu.curPath);
        }
        Map<String, String> data = Sysfs.readMany(paths);

        ProcParsers.CpuTimes ct = ProcParsers.parseStat(data.get("/proc/stat"));
        if (ct != null) {
            if (prevStat != null) {
                s.cpuUtil = ProcParsers.cpuUtil(prevStat, ct);
            }
            prevStat = ct;
        }
        MemHw.applyMeminfo(mem, data.get("/proc/meminfo"));
        s.memTotalKb = mem.totalKb;
        s.memAvailKb = mem.availKb;
        thermal.update(data);
        s.cpuTempC = thermal.cpuTempC(data);
        s.gpuTempC = thermal.gpuTempC(data);
        s.maxTempC = thermal.hottestC(data);
        if (battery.base != null && !battery.base.isEmpty()) {
            s.batTempC = BatteryHw.tempC(data.get(battery.tempPath));
            s.batteryCap = (int) ProcParsers.parseLong(data.get(battery.capPath), -1);
            String st = data.get(battery.statusPath);
            s.batteryStatus = st == null ? "" : st;
        }
        s.gpuUtil = gpu.utilPercent(data);
        s.gpuCurKhz = gpu.curKhz(data);
        return s;
    }

    private static void addPath(List<String> list, String p) {
        if (p != null && !list.contains(p)) {
            list.add(p);
        }
    }

    /** Plain-text hardware audit used by Tools export. */
    public Map<String, String> auditMap() {
        LinkedHashMap<String, String> m = new LinkedHashMap<>();
        m.put("kernel.release", kernelRelease);
        m.put("kernel.version", kernelVersion);
        m.put("cpu.driver", cpu.scalingDriver);
        m.put("cpu.topology", cpu.topologySummary());
        for (int i = 0; i < cpu.clusters.size(); i++) {
            CpuHw.Cluster c = cpu.clusters.get(i);
            m.put("cpu.cluster" + i + ".dir", c.dir);
            m.put("cpu.cluster" + i + ".cpus", java.util.Arrays.toString(c.cpus));
            m.put("cpu.cluster" + i + ".governor", c.governor);
            m.put("cpu.cluster" + i + ".governors", java.util.Arrays.toString(c.governors));
            m.put("cpu.cluster" + i + ".freqs_khz", java.util.Arrays.toString(c.freqsKhz));
            m.put("cpu.cluster" + i + ".cur_khz", String.valueOf(c.curKhz));
            m.put("cpu.cluster" + i + ".min_khz", String.valueOf(c.minKhz));
            m.put("cpu.cluster" + i + ".max_khz", String.valueOf(c.maxKhz));
        }
        m.put("gpu.name", gpu.name);
        m.put("gpu.driver", gpu.driver);
        m.put("gpu.base", gpu.base);
        m.put("gpu.model", gpu.model);
        m.put("gpu.freqs_khz", java.util.Arrays.toString(gpu.freqsKhz));
        m.put("gpu.governors", java.util.Arrays.toString(gpu.governors));
        m.put("gpu.cur_path", String.valueOf(gpu.curPath));
        m.put("gpu.min_path", String.valueOf(gpu.minPath));
        m.put("gpu.max_path", String.valueOf(gpu.maxPath));
        m.put("gpu.gov_path", String.valueOf(gpu.govPath));
        m.put("gpu.util_path", String.valueOf(gpu.utilPath));
        m.put("gpu.mtk_gpufreq_status", String.valueOf(gpu.hasStatus));
        m.put("gpu.mtk_ged_util", String.valueOf(gpu.hasGedUtil));
        m.put("gpu.mtk_opp_index", String.valueOf(gpu.hasOppIndex));
        m.put("mem.total_kb", String.valueOf(mem.totalKb));
        m.put("mem.avail_kb", String.valueOf(mem.availKb));
        m.put("mem.zram", String.valueOf(mem.hasZram));
        m.put("thermal.zones", String.valueOf(thermal.zones.size()));
        for (ThermalHw.Zone z : thermal.zones) {
            m.put("thermal." + z.id + ".type", z.type);
        }
        m.put("battery.base", battery.base);
        m.put("battery.charge_limit", String.valueOf(battery.hasChargeLimit));
        m.put("battery.charging_enable", String.valueOf(battery.hasChargingEnable));
        for (StorageHw.Dev d : storage.devices) {
            m.put("storage." + d.name + ".size", String.valueOf(d.sizeBytes));
            m.put("storage." + d.name + ".scheduler", d.scheduler);
            m.put("storage." + d.name + ".read_ahead_kb", String.valueOf(d.readAheadKb));
        }
        m.put("display.backlight", hasBacklight ? backlightBase : "");
        m.put("network.interfaces", java.util.Arrays.toString(networkIfaces));
        m.put("network.tcp_available", java.util.Arrays.toString(tcpAvailable));
        m.put("input.touch_nodes", touchNodes.keySet().toString());
        m.put("sound.devices", java.util.Arrays.toString(soundDevices));
        return m;
    }
}
