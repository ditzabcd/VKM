package com.ditz.vkm.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.ditz.vkm.R;

/** Light category navigation below the bottom bar. */
public final class MoreFragment extends Fragment {
    public interface Host {
        void openPage(String key, String title);
    }

    private static final class Item {
        final String key;
        final String title;
        final String desc;

        Item(String key, String title, String desc) {
            this.key = key;
            this.title = title;
            this.desc = desc;
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        Context c = requireContext();
        ScrollView sv = new ScrollView(c);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Ui.color(c, R.attr.vkm_bg));
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 24));
        sv.addView(root, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        Item[] groups = new Item[]{
                new Item(Pages.MEMORY, "Memory", "RAM, swap, zram, pressure and VM tunables"),
                new Item(Pages.STORAGE, "Storage", "Block devices, schedulers, read ahead and I/O stats"),
                new Item(Pages.THERMAL, "Thermal", "Zones, temperatures and active-page history"),
                new Item(Pages.BATTERY, "Battery", "Level, charging, temps and exposed charging controls"),
                new Item(Pages.DISPLAY, "Display", "Panel metrics and backlight interface"),
                new Item(Pages.INPUT, "Input", "Input devices and touch gesture nodes"),
                new Item(Pages.SOUND, "Sound", "ALSA cards and sound devices"),
                new Item(Pages.NETWORK, "Network", "Interfaces and TCP congestion control"),
                new Item(Pages.KERNEL, "Kernel", "Version, cmdline, SELinux, entropy, wakeups"),
                new Item(Pages.TOOLS, "Tools", "Profiles, backups, history and hardware audit"),
                new Item(Pages.SETTINGS, "Settings", "Theme, refresh interval, root engine and about")
        };

        Ui.header(root, "Explore your system", "Hardware, tuning and the tools to manage it.");
        for (int i = 0; i < groups.length; i++) {
            if (i == 0 || i == 4 || i == 9) {
                android.widget.TextView label = Ui.medium(c,
                        i == 0 ? "SYSTEM" : i == 4 ? "DEVICE" : "WORKSPACE", 12, R.attr.vkm_accent);
                label.setLetterSpacing(0.08f);
                label.setPadding(Ui.dp(c, 4), Ui.dp(c, 20), 0, Ui.dp(c, 8));
                androidx.core.view.ViewCompat.setAccessibilityHeading(label, true);
                root.addView(label);
            }
            com.google.android.material.card.MaterialCardView card = Ui.card(c);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = Ui.dp(c, 8);
            root.addView(card, params);
            final Item item = groups[i];
            RowView row = new RowView(c, item.title, item.desc);
            row.setPadding(Ui.dp(c, 18), Ui.dp(c, 18), Ui.dp(c, 18), Ui.dp(c, 18));
            row.setValue("");
            row.setOnRowClick(() -> {
                if (requireActivity() instanceof Host) {
                    ((Host) requireActivity()).openPage(item.key, item.title);
                }
            });
            card.addView(row, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return sv;
    }
}
