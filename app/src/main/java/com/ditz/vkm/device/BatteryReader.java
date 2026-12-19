package com.ditz.vkm.device;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;

/** Snapshot of battery state from the sticky broadcast, no polling of hardware. */
public final class BatteryReader {

    public static final class Snapshot {
        public int percent = -1;
        public String status = "—";
        public double temperatureC = Double.NaN;
        public int voltageMv;
        public long currentUa;
        public String plugged = "—";
        public String technology = "";
    }

    private BatteryReader() {
    }

    public static Snapshot read(Context context) {
        Snapshot snapshot = new Snapshot();
        Intent intent = context.registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (intent == null) {
            return snapshot;
        }
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        if (level >= 0 && scale > 0) {
            snapshot.percent = Math.round(level * 100f / scale);
        }
        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        switch (status) {
            case BatteryManager.BATTERY_STATUS_CHARGING:
                snapshot.status = "Charging";
                break;
            case BatteryManager.BATTERY_STATUS_DISCHARGING:
                snapshot.status = "Discharging";
                break;
            case BatteryManager.BATTERY_STATUS_FULL:
                snapshot.status = "Full";
                break;
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING:
                snapshot.status = "Not charging";
                break;
            default:
                snapshot.status = "Unknown";
                break;
        }
        int temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
        if (temp != Integer.MIN_VALUE) {
            snapshot.temperatureC = temp / 10.0;
        }
        snapshot.voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);

        BatteryManager manager = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
        if (manager != null && status == BatteryManager.BATTERY_STATUS_CHARGING) {
            long chargingUa = manager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            snapshot.currentUa = chargingUa;
        } else if (manager != null) {
            snapshot.currentUa = manager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
        }

        int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        switch (plugged) {
            case BatteryManager.BATTERY_PLUGGED_AC:
                snapshot.plugged = "AC";
                break;
            case BatteryManager.BATTERY_PLUGGED_USB:
                snapshot.plugged = "USB";
                break;
            case BatteryManager.BATTERY_PLUGGED_WIRELESS:
                snapshot.plugged = "Wireless";
                break;
            default:
                snapshot.plugged = "Unplugged";
                break;
        }
        String tech = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
        snapshot.technology = tech == null ? "" : tech;
        return snapshot;
    }
}
