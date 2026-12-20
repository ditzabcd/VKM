package com.ditz.vkm.ui;

import android.os.Bundle;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;

import com.ditz.vkm.R;
import com.ditz.vkm.device.DeviceRepository;
import com.ditz.vkm.engine.ApplyEngine;
import com.ditz.vkm.engine.BaselineStore;
import com.ditz.vkm.sysfs.NodeSpec;
import com.ditz.vkm.util.Prefs;
import com.ditz.vkm.util.Tasks;
import com.google.android.material.appbar.MaterialToolbar;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Global preferences, restore of saved values and app identity. */
public final class SettingsActivity extends AppCompatActivity {

    private LinearLayout content;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        Ui.applyInsets(findViewById(R.id.root));
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        content = findViewById(R.id.content);
        build();
    }

    private void build() {
        Ui.section(content, "Monitoring");
        Ui.Card monitoring = Ui.card(this, "Refresh interval");
        monitoring.row("Interval", Prefs.intervalMs(this) + " ms", this::pickInterval);
        monitoring.note("Live values refresh only while a VKM screen is visible. Nothing runs "
                + "in the background, and no wake lock is ever taken.");
        Ui.addCard(content, monitoring);

        Ui.section(content, "Safety");
        Ui.Card safety = Ui.card(this, "Saved values");
        safety.row("Restore all previous values", "Apply", this::restoreAll);
        safety.row("Clear saved previous values", "Clear", this::clearBaseline);
        safety.note("VKM stores the value each node had before your last change, so every "
                + "edit can be reversed. Restores are validated and verified like any write.");
        Ui.addCard(content, safety);

        Ui.section(content, "History");
        Ui.Card history = Ui.card(this, "Command history");
        history.row("Recorded writes", String.valueOf(Prefs.history(this).size()),
                () -> Ui.codeDialog(this, getString(R.string.command_history),
                        String.join("\n", Prefs.history(this))));
        history.row("Clear history", "Clear", () -> {
            Prefs.clearHistory(this);
            build();
        });
        Ui.addCard(content, history);

        Ui.section(content, "Application");
        Ui.Card about = Ui.card(this, "About");
        about.row("Version", appVersion());
        DeviceRepository ready = DeviceRepository.peek();
        about.row("Root provider", ready == null ? "—" : ready.info.rootProvider);
        about.row("Write policy", "/sys + /proc/sys");
        about.note("VKM never runs a permanent root process, never offers a free root shell and "
                + "never changes Android memory management.");
        Ui.addCard(content, about);
    }

    private void pickInterval() {
        long[] values = {1000L, 2000L, 5000L, 10000L};
        List<String> labels = new ArrayList<>();
        for (long value : values) {
            labels.add(value / 1000 + " s");
        }
        long current = Prefs.intervalMs(this);
        int checked = 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                checked = i;
            }
        }
        Ui.choose(this, "Refresh interval", labels, checked, index -> {
            Prefs.setIntervalMs(this, values[index]);
            content.removeAllViews();
            build();
        });
    }

    private void restoreAll() {
        Map<String, String> saved = BaselineStore.get(this).all();
        List<ApplyEngine.Change> changes = new ArrayList<>();
        for (Map.Entry<String, String> entry : saved.entrySet()) {
            NodeSpec generic = NodeSpec.text(entry.getKey(), entry.getKey(), entry.getKey(), true);
            if (generic.validate(entry.getValue()) == null) {
                changes.add(new ApplyEngine.Change(generic, entry.getValue()));
            }
        }
        if (changes.isEmpty()) {
            Ui.info(this, getString(R.string.restore_previous), "No saved values yet.");
            return;
        }
        Ui.confirm(this, getString(R.string.restore_previous),
                "Restore " + changes.size() + " saved value(s)?",
                () -> Tasks.io(() -> {
                    DeviceRepository repo = DeviceRepository.get(this);
                    ApplyEngine.Report report = ApplyEngine.apply(repo.access,
                            BaselineStore.get(this), changes);
                    Tasks.main(() -> Ui.info(this,
                            report.success() ? "Restored" : "Restore failed",
                            report.summary()));
                }));
    }

    private void clearBaseline() {
        Ui.confirm(this, "Clear saved values",
                "Forget every saved previous value? Nodes keep their current values.",
                () -> {
                    BaselineStore.get(this).clear();
                    Ui.info(this, "Cleared", "Saved previous values removed.");
                });
    }

    private String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.0.0";
        }
    }
}
