package com.ditz.vkm.ui;

import android.app.Activity;
import android.content.Context;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.ditz.vkm.R;
import com.ditz.vkm.core.Prefs;
import com.ditz.vkm.core.RootShell;
import com.ditz.vkm.hw.Hardware;

/** App preferences and information. */
public final class SettingsPage {
    private SettingsPage() {
    }

    public static void build(BasePage page, LinearLayout root) {
        final Context c = page.requireContext();
        final Context app = c.getApplicationContext();
        final Activity activity = page.requireActivity();

        page.section(root, "Appearance");
        LinearLayout look = page.card(root);
        final RowView theme = new RowView(c, "Theme", "Void Minimal Dark AMOLED or light Material 3");
        theme.setStatus("LOCAL", R.attr.vkm_text2);
        boolean light = "light".equals(Prefs.theme(app));
        theme.setValue(light ? "Light" : "Dark");
        theme.attachDropdown(new String[]{"Dark", "Light"}, value -> {
            boolean wantLight = "Light".equals(value);
            if (wantLight == "light".equals(Prefs.theme(app))) {
                return;
            }
            Prefs.setTheme(app, wantLight ? "light" : "dark");
            activity.recreate();
        });
        theme.setDropdown(light ? "Light" : "Dark");
        look.addView(theme, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        final String[] msValues = {"500", "1000", "1500", "2000", "3000", "5000", "10000"};
        final RowView refresh = new RowView(c, "Refresh interval",
                "Live pages only poll while visible; no background service");
        refresh.setStatus("LOCAL", R.attr.vkm_text2);
        int cur = Prefs.refreshMs(app);
        refresh.setValue(cur + " ms");
        refresh.attachSlider(msValues, msValues, value -> {
            int ms = Integer.parseInt(value);
            Prefs.setRefreshMs(app, ms);
            refresh.setValue(ms + " ms");
            Toast.makeText(app, "Refresh interval: " + ms + " ms", Toast.LENGTH_SHORT).show();
        });
        for (int i = 0; i < msValues.length; i++) {
            if (Integer.parseInt(msValues[i]) == cur) {
                refresh.setSliderIndex(i);
                break;
            }
        }
        look.addView(refresh, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        page.section(root, "Root engine");
        LinearLayout rootBox = page.card(root);
        boolean rooted = RootShell.available();
        page.staticRow(rootBox, "Status", "su -c probe",
                rooted ? "Granted · " + RootShell.provider() + " · " + RootShell.detail()
                        : "Not available · " + RootShell.detail());
        page.staticRow(rootBox, "Execution model",
                "One short-lived process per command, timeout, output cap, history capped at 80",
                "No persistent shell");
        page.staticRow(rootBox, "Providers", "Detection order",
                "KernelSU Next · KernelSU · Magisk · APatch");

        page.section(root, "Hardware cache");
        LinearLayout hw = page.card(root);
        page.staticRow(hw, "Discovery", "Cached static discovery from /sys, /proc and properties",
                "Rescan only when hardware or kernel interfaces change");
        page.buttonRow(hw, "Rescan hardware", "Clear cached discovery so pages rebuild interfaces",
                "Rescan", () -> {
                    Hardware.invalidate();
                    Toast.makeText(app, "Hardware cache cleared", Toast.LENGTH_SHORT).show();
                }, null);

        page.section(root, "About");
        LinearLayout about = page.card(root);
        page.staticRow(about, "VKM", "Void Kernel Manager", "2.0.0 (13)");
        page.staticRow(about, "Licence", "Free software, GPL-3.0",
                "Derived from SmartPack Kernel Manager (GPL-3.0) and prior MKM work; see LICENSE/NOTICE");
        page.staticRow(about, "Privacy", "No network permission, no telemetry, no accounts", "Local only");
        page.staticRow(about, "Background work", "No services, boot receivers, daemons or scheduled jobs", "Foreground only");
    }
}
