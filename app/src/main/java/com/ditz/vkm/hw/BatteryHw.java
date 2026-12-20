package com.ditz.vkm.hw;

import com.ditz.vkm.core.Sysfs;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Battery and charging interface discovery. */
public final class BatteryHw {
    public String base = "";
    public String usbBase = "";
    public String capPath;
    public String statusPath;
    public String tempPath;
    public String voltPath;
    public String curPath;
    public String chargeCounterPath;
    public String chargeFullPath;
    public String chargeFullDesignPath;
    public String healthPath;
    public String techPath;
    public String cyclePath;
    public String chargeLimitPath;
    public String chargingEnabledPath;
    public String usbOnlinePath;
    public String usbTypePath;
    public String usbVoltPath;
    public String usbCurPath;
    public boolean hasChargeLimit;
    public boolean hasChargingEnable;

    private BatteryHw() {
    }

    public static BatteryHw discover() {
        BatteryHw b = new BatteryHw();
        List<String> names = Sysfs.list("/sys/class/power_supply");
        if (names.isEmpty()) {
            return b;
        }
        List<String> typePaths = new ArrayList<>();
        for (String n : names) {
            typePaths.add("/sys/class/power_supply/" + n + "/type");
        }
        Map<String, String> types = Sysfs.readMany(typePaths);
        String bat = null;
        String usb = null;
        for (String n : names) {
            String t = types.get("/sys/class/power_supply/" + n + "/type");
            String l = t == null ? "" : t.toLowerCase();
            String nl = n.toLowerCase();
            if (bat == null && (l.contains("battery") || nl.equals("battery"))) {
                bat = n;
            } else if (usb == null && (l.contains("usb") || l.contains("mains") || nl.contains("usb") || nl.contains("charger"))) {
                usb = n;
            }
        }
        if (bat == null) {
            return b;
        }
        b.base = "/sys/class/power_supply/" + bat;
        b.capPath = b.base + "/capacity";
        b.statusPath = b.base + "/status";
        b.tempPath = b.base + "/temp";
        b.voltPath = b.base + "/voltage_now";
        b.curPath = b.base + "/current_now";
        b.chargeCounterPath = b.base + "/charge_counter";
        b.chargeFullPath = b.base + "/charge_full";
        b.chargeFullDesignPath = b.base + "/charge_full_design";
        b.healthPath = b.base + "/health";
        b.techPath = b.base + "/technology";
        b.cyclePath = b.base + "/cycle_count";
        b.chargeLimitPath = b.base + "/charge_control_end_threshold";
        String ce = b.base + "/battery_charging_enabled";
        if (!Sysfs.exists(ce)) {
            ce = b.base + "/charging_enabled";
        }
        b.chargingEnabledPath = ce;
        b.hasChargeLimit = Sysfs.exists(b.chargeLimitPath);
        b.hasChargingEnable = Sysfs.exists(ce);
        if (usb != null) {
            b.usbBase = "/sys/class/power_supply/" + usb;
            b.usbOnlinePath = b.usbBase + "/online";
            b.usbTypePath = b.usbBase + "/type";
            b.usbVoltPath = b.usbBase + "/voltage_now";
            b.usbCurPath = b.usbBase + "/current_now";
        }
        return b;
    }

    public Map<String, String> pathMap() {
        LinkedHashMap<String, String> m = new LinkedHashMap<>();
        m.put("cap", capPath);
        m.put("status", statusPath);
        m.put("temp", tempPath);
        m.put("volt", voltPath);
        m.put("cur", curPath);
        m.put("counter", chargeCounterPath);
        m.put("full", chargeFullPath);
        m.put("design", chargeFullDesignPath);
        m.put("health", healthPath);
        m.put("tech", techPath);
        m.put("cycle", cyclePath);
        m.put("limit", chargeLimitPath);
        m.put("chargingEnabled", chargingEnabledPath);
        m.put("usbOnline", usbOnlinePath);
        m.put("usbType", usbTypePath);
        m.put("usbVolt", usbVoltPath);
        m.put("usbCur", usbCurPath);
        return m;
    }

    public static float tempC(String raw) {
        long v = ProcParsers.parseLong(raw, Long.MIN_VALUE);
        if (v == Long.MIN_VALUE || v == 0) {
            return -1;
        }
        return v / 10f;
    }

    public static String fmtTemp(float c) {
        if (c <= 0) {
            return "—";
        }
        return String.format(java.util.Locale.US, "%.1f °C", c);
    }

    public static String fmtMicroVolt(String raw) {
        long v = ProcParsers.parseLong(raw, -1);
        if (v <= 0) {
            return "—";
        }
        return String.format(java.util.Locale.US, "%.2f V", v / 1_000_000.0);
    }

    public static String fmtMicroAmp(String raw) {
        long v = ProcParsers.parseLong(raw, -1);
        if (v == -1) {
            return "—";
        }
        return Math.abs(v) / 1000 + " mA";
    }

    public static String fmtCharge(String raw, boolean microAhToMah) {
        long v = ProcParsers.parseLong(raw, -1);
        if (v <= 0) {
            return "—";
        }
        if (microAhToMah) {
            return String.format(java.util.Locale.US, "%.0f mAh", v / 1000.0);
        }
        return String.format(java.util.Locale.US, "%.0f mAh", v / 1000.0);
    }
}
