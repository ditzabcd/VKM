package com.ditz.vkm.ui;

import android.content.Context;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.ditz.vkm.R;
import com.ditz.vkm.core.ChangeLog;
import com.ditz.vkm.core.Prefs;
import com.ditz.vkm.core.ProfileCodec;
import com.ditz.vkm.core.Profiles;
import com.ditz.vkm.core.Sysfs;
import com.ditz.vkm.core.SafeConfig;
import com.ditz.vkm.core.ControlPolicy;
import com.ditz.vkm.hw.CpuHw;
import com.ditz.vkm.hw.Hardware;
import com.ditz.vkm.hw.MemHw;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Tools: profiles, backups, defaults, history, audit and disabled dangerous surfaces. */
public final class ToolsPage {
    private ToolsPage() {
    }

    public static void build(BasePage page, LinearLayout root) {
        new View(page, root).attach();
    }

    private static final class View {
        private final BasePage page;
        private final Context c;
        private final Context app;
        private final LinearLayout root;
        private final LinearLayout profilesHost;
        private final LinearLayout backupsHost;
        private final TextView historyText;

        View(BasePage page, LinearLayout root) {
            this.page = page;
            this.c = page.requireContext();
            this.app = c.getApplicationContext();
            this.root = root;
            this.profilesHost = new LinearLayout(c);
            this.profilesHost.setOrientation(LinearLayout.VERTICAL);
            this.backupsHost = new LinearLayout(c);
            this.backupsHost.setOrientation(LinearLayout.VERTICAL);
            this.historyText = Ui.text(c, "", 12.5f, R.attr.vkm_text2);
        }

        void attach() {
            page.section(root, "Profiles");
            LinearLayout actions = page.card(root);
            page.buttonRow(actions, "Save current profile",
                    "Capture discovered writable values as JSON", "Save profile", this::promptSave, null);
            root.addView(profilesHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            page.section(root, "Backups & defaults");
            LinearLayout backups = page.card(root);
            page.buttonRow(backups, "Create backup", "Snapshot current values and original defaults",
                    "Backup now", this::backupNow, null);
            page.buttonRow(backups, "Reset defaults",
                    "Restore captured original values for every changed interface",
                    "Reset defaults", this::confirmReset, null);
            root.addView(backupsHost, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            page.section(root, "History");
            LinearLayout history = page.card(root);
            page.buttonRow(history, "Clear change history", "Delete the local mutation log",
                    "Clear", this::confirmClearHistory, null);
            history.addView(historyText, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            page.section(root, "Audit");
            LinearLayout audit = page.card(root);
            page.staticRow(audit, "Hardware audit", "All discovered interfaces and parsed values",
                    "Local JSON export");
            page.buttonRow(audit, "Export audit", "Write a JSON snapshot into app-private storage",
                    "Export JSON", this::exportAudit, null);

            page.section(root, "Advanced features");
            LinearLayout adv = page.card(root);
            page.unsupported(adv, "Script manager",
                    "Disabled by design: no free-form root shell input, scripts or background jobs");
            page.unsupported(adv, "Boot-time configuration",
                    "Disabled by design: VKM has no boot receivers, daemons or automatic apply");
            page.unsupported(adv, "Custom controllers",
                    "No validated vendor controller interface discovered");
            refreshProfiles();
            refreshBackups();
            refreshHistory();
        }

        private void promptSave() {
            final EditText input = new EditText(c);
            input.setInputType(InputType.TYPE_CLASS_TEXT);
            input.setHint("Profile name");
            new AlertDialog.Builder(c)
                    .setTitle("Save profile")
                    .setMessage("Store the currently discovered writable values.")
                    .setView(input)
                    .setPositiveButton("Save", (d, w) -> {
                        String name = input.getText().toString().trim();
                        if (name.isEmpty() || name.length() > 48 || name.contains("..")) {
                            toast("Invalid profile name");
                            return;
                        }
                        saveProfile(name);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }

        private void saveProfile(String name) {
            Ui.IO.execute(() -> {
                LinkedHashMap<String, String> values = snapshot();
                ProfileCodec.Profile p = new ProfileCodec.Profile(name);
                p.values.putAll(values);
                Profiles.get().save(p);
                Ui.MAIN.post(() -> {
                    if (!page.isAdded()) {
                        return;
                    }
                    toast("Saved " + name + " (" + values.size() + " values)");
                    refreshProfiles();
                });
            });
        }

        private void confirmApply(String name) {
            new AlertDialog.Builder(c)
                    .setTitle("Apply profile")
                    .setMessage("Apply \"" + name + "\"? Each value is validated, written, read back and rolled back on failure.")
                    .setPositiveButton("Apply", (d, w) -> Ui.IO.execute(() -> {
                        ProfileCodec.Profile found = null;
                        for (ProfileCodec.Profile p : Profiles.get().all()) {
                            if (p.name.equals(name)) {
                                found = p;
                                break;
                            }
                        }
                        if (found == null) {
                            Ui.MAIN.post(() -> toast("Profile not found"));
                            return;
                        }
                        SafeConfig.Outcome outcome = Profiles.get().applyProfile(found);
                        if (outcome.ok) {
                            Prefs.setActiveProfile(app, name);
                        }
                        final String s = outcome.message;
                        Ui.MAIN.post(() -> {
                            if (!page.isAdded()) {
                                return;
                            }
                            toast(s);
                            refreshHistory();
                        });
                    }))
                    .setNegativeButton("Cancel", null)
                    .show();
        }

        private void confirmDelete(String name) {
            new AlertDialog.Builder(c)
                    .setTitle("Delete profile")
                    .setMessage("Delete \"" + name + "\" from local storage?")
                    .setPositiveButton("Delete", (d, w) -> Ui.IO.execute(() -> {
                        Profiles.get().delete(name);
                        Ui.MAIN.post(() -> {
                            if (!page.isAdded()) {
                                return;
                            }
                            toast("Deleted " + name);
                            refreshProfiles();
                        });
                    }))
                    .setNegativeButton("Cancel", null)
                    .show();
        }

        private void backupNow() {
            Ui.IO.execute(() -> {
                String path = Profiles.get().backupNow();
                Ui.MAIN.post(() -> {
                    if (!page.isAdded()) {
                        return;
                    }
                    toast("Backup saved: " + path);
                    refreshBackups();
                });
            });
        }

        private void confirmRestore(String name) {
            new AlertDialog.Builder(c)
                    .setTitle("Restore backup")
                    .setMessage("Restore values from " + name + "? Existing current values are read and rollback is attempted per path.")
                    .setPositiveButton("Restore", (d, w) -> Ui.IO.execute(() -> {
                        String summary = Profiles.get().restoreBackup(name).message;
                        Ui.MAIN.post(() -> {
                            if (!page.isAdded()) {
                                return;
                            }
                            toast(summary);
                            refreshHistory();
                        });
                    }))
                    .setNegativeButton("Cancel", null)
                    .show();
        }

        private void confirmReset() {
            new AlertDialog.Builder(c)
                    .setTitle("Reset defaults")
                    .setMessage("Restore every interface to the original value captured before VKM first changed it?")
                    .setPositiveButton("Reset", (d, w) -> Ui.IO.execute(() -> {
                        String summary = Profiles.get().resetDefaults().message;
                        Ui.MAIN.post(() -> {
                            if (!page.isAdded()) {
                                return;
                            }
                            toast(summary);
                            refreshHistory();
                        });
                    }))
                    .setNegativeButton("Cancel", null)
                    .show();
        }

        private void confirmClearHistory() {
            new AlertDialog.Builder(c)
                    .setTitle("Clear history")
                    .setMessage("Delete the local change history log?")
                    .setPositiveButton("Clear", (d, w) -> {
                        ChangeLog log = ChangeLog.get();
                        if (log != null) {
                            log.clear();
                            refreshHistory();
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }

        private void exportAudit() {
            Ui.IO.execute(() -> {
                File out = new File(app.getFilesDir(), "vkm-audit-" + System.currentTimeMillis() + ".json");
                String msg;
                try (FileOutputStream fos = new FileOutputStream(out, false)) {
                    fos.write(new org.json.JSONObject(Hardware.get().auditMap()).toString(2).getBytes(StandardCharsets.UTF_8));
                    msg = "Audit exported: " + out.getAbsolutePath();
                } catch (Exception e) {
                    msg = "Audit export failed: " + e.getMessage();
                }
                final String m = msg;
                Ui.MAIN.post(() -> toast(m));
            });
        }

        private void refreshProfiles() {
            profilesHost.removeAllViews();
            List<ProfileCodec.Profile> list = Profiles.get().all();
            if (list.isEmpty()) {
                LinearLayout box = page.card(profilesHost);
                page.staticRow(box, "No saved profiles", "Save a profile to capture current values", "—");
                return;
            }
            for (ProfileCodec.Profile p : list) {
                LinearLayout box = page.card(profilesHost);
                RowView row = new RowView(c, p.name, p.values.size() + " stored value(s)");
                row.setValue("Local JSON");
                row.addActionButton("Apply", () -> confirmApply(p.name));
                row.addActionButton("Delete", () -> confirmDelete(p.name));
                box.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }

        private void refreshBackups() {
            backupsHost.removeAllViews();
            List<String> names = Profiles.get().backups();
            if (names.isEmpty()) {
                LinearLayout box = page.card(backupsHost);
                page.staticRow(box, "No backups", "Create a backup to snapshot current values", "—");
                return;
            }
            for (String name : names) {
                LinearLayout box = page.card(backupsHost);
                RowView row = new RowView(c, name, "Local backup in app-private storage");
                row.setValue("JSON");
                row.addActionButton("Restore", () -> confirmRestore(name));
                box.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }

        private void refreshHistory() {
            ChangeLog log = ChangeLog.get();
            List<ChangeLog.Record> list = log == null ? new ArrayList<>() : log.recent(20);
            if (list.isEmpty()) {
                historyText.setText("No changes recorded yet.");
                return;
            }
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MM-dd HH:mm:ss", Locale.US);
            StringBuilder sb = new StringBuilder();
            for (ChangeLog.Record r : list) {
                if (sb.length() > 0) {
                    sb.append("\n\n");
                }
                sb.append(fmt.format(new java.util.Date(r.time))).append(" · ")
                        .append(r.ok ? "OK" : "FAIL").append(" · ").append(r.label).append("\n")
                        .append(r.path).append("\n")
                        .append("old: ").append(r.oldValue).append(" -> new: ").append(r.newValue).append("\n")
                        .append(r.message);
            }
            historyText.setText(sb.toString());
        }

        private LinkedHashMap<String, String> snapshot() {
            Hardware h = Hardware.get();
            List<String> paths = new ArrayList<>();
            for (CpuHw.Cluster cl : h.cpu.clusters) {
                if (!cl.governor.isEmpty()) {
                    paths.add(cl.dir + "/scaling_governor");
                }
                if (cl.maxKhz > 0) {
                    paths.add(cl.dir + "/scaling_max_freq");
                }
                if (cl.minKhz > 0) {
                    paths.add(cl.dir + "/scaling_min_freq");
                }
            }
            if (h.gpu.govPath != null) {
                paths.add(h.gpu.govPath);
            }
            if (h.gpu.minPath != null) {
                paths.add(h.gpu.minPath);
            }
            if (h.gpu.maxPath != null) {
                paths.add(h.gpu.maxPath);
            }
            if (h.gpu.hasOppIndex) {
                paths.add(h.gpu.oppIndexPath);
            }
            paths.add(h.mem.swappinessPath);
            paths.add(h.mem.vfsCachePath);
            paths.add(h.mem.dirtyRatioPath);
            paths.add(h.mem.dirtyBgPath);
            if (h.battery.hasChargeLimit && h.battery.chargeLimitPath != null) {
                paths.add(h.battery.chargeLimitPath);
            }
            if (h.battery.hasChargingEnable && h.battery.chargingEnabledPath != null) {
                paths.add(h.battery.chargingEnabledPath);
            }
            LinkedHashMap<String, String> out = new LinkedHashMap<>();
            Map<String, String> data = Sysfs.readMany(paths);
            for (String p : paths) {
                String v = data.get(p);
                if (v != null && Sysfs.canWrite(p) && !out.containsKey(p)
                        && ControlPolicy.validate(p, v.trim(), SafeConfig.DEFAULT_BACKEND, data) == null) {
                    out.put(p, v.trim());
                }
            }
            return out;
        }

        private void toast(String msg) {
            Toast.makeText(app, msg, Toast.LENGTH_SHORT).show();
        }
    }
}
