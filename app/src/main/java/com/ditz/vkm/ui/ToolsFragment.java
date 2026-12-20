package com.ditz.vkm.ui;

import android.content.Intent;
import android.net.Uri;
import android.widget.LinearLayout;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.ditz.vkm.R;
import com.ditz.vkm.device.DeviceInfo;
import com.ditz.vkm.engine.ApplyEngine;
import com.ditz.vkm.profiles.ProfileRepository;
import com.ditz.vkm.root.RootManager;
import com.ditz.vkm.sysfs.NodeSpec;
import com.ditz.vkm.util.Prefs;
import com.ditz.vkm.util.Tasks;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Read-only tools, diagnostics and configuration backup. No free root shell. */
public final class ToolsFragment extends BaseFragment {

    private ActivityResultLauncher<Intent> exportLauncher;
    private ActivityResultLauncher<Intent> importLauncher;

    @Override
    public void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        exportLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() == android.app.Activity.RESULT_OK
                            && result.getData() != null) {
                        writeBackup(result.getData().getData());
                    }
                });
        importLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() == android.app.Activity.RESULT_OK
                            && result.getData() != null) {
                        readBackup(result.getData().getData());
                    }
                });
    }

    @Override
    protected void build(LinearLayout content) {
        Ui.section(content, "Information");
        Ui.Card info = Ui.card(requireContext(), "Device");
        info.row(getString(R.string.kernel_information), "Open", this::showKernelInfo);
        info.row(getString(R.string.system_information), "Open", this::showSystemInfo);
        info.row(getString(R.string.property_viewer), "Read", this::showProperties);
        Ui.addCard(content, info);

        Ui.section(content, "Kernel");
        Ui.Card kernel = Ui.card(requireContext(), "Inspection");
        kernel.row(getString(R.string.root_checker), "Open", this::showRootChecker);
        kernel.row(getString(R.string.sysfs_browser), "Read only",
                () -> startActivity(new Intent(requireContext(), SysfsBrowserActivity.class)));
        kernel.row(getString(R.string.command_history), "Open", this::showHistory);
        Ui.addCard(content, kernel);

        Ui.section(content, "Configuration");
        Ui.Card config = Ui.card(requireContext(), "Profiles and backup");
        config.row(getString(R.string.profiles), "Open",
                () -> startActivity(new Intent(requireContext(), ProfilesActivity.class)));
        config.row(getString(R.string.backup_configuration), "Export", this::startExport);
        config.row(getString(R.string.restore_configuration), "Import", this::startImport);
        config.note("Backups contain only VKM tracked kernel nodes and their saved values.");
        Ui.addCard(content, config);

        Ui.section(content, "Support");
        Ui.Card support = Ui.card(requireContext(), "Application");
        support.row(getString(R.string.diagnostics), "Open", this::showDiagnostics);
        support.row(getString(R.string.about), "v" + appVersion(), this::showAbout);
        Ui.addCard(content, support);
    }

    @Override
    protected void render() {
        // Tools is static; values are read on demand.
    }

    private void showKernelInfo() {
        DeviceInfo info = repo.info;
        StringBuilder sb = new StringBuilder();
        sb.append("Kernel release : ").append(info.kernelRelease).append('\n');
        sb.append("Kernel build   : ").append(info.kernelBuild).append('\n');
        sb.append("Architecture   : ").append(info.abi).append('\n');
        sb.append("Device         : ").append(info.manufacturer).append(' ')
                .append(info.model).append(" (").append(info.device).append(")\n");
        sb.append("SoC            : ").append(info.soc).append('\n');
        sb.append("Android        : ").append(info.androidRelease)
                .append(" (SDK ").append(info.sdk).append(")\n");
        sb.append("Security patch : ").append(info.securityPatch).append('\n');
        sb.append("SELinux        : ").append(info.selinux).append('\n');
        sb.append("Kernel config  : ")
                .append(info.kernelConfigAvailable ? "available" : "not exposed").append('\n');
        sb.append("Root provider  : ").append(info.rootProvider);
        if (!info.rootVersion.isEmpty()) {
            sb.append(" (").append(info.rootVersion).append(')');
        }
        sb.append('\n');
        sb.append("Uptime         : ").append(
                com.ditz.vkm.device.CpuLoad.readUptime(repo.access));
        Ui.codeDialog(requireContext(), getString(R.string.kernel_information), sb.toString());
    }

    private void showSystemInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append("App         : VKM ").append(appVersion()).append('\n');
        sb.append("Device      : ").append(repo.info.oneLine()).append('\n');
        sb.append("CPU clusters: ").append(repo.clusters.size()).append('\n');
        int cores = 0;
        for (com.ditz.vkm.device.CpuCluster cluster : repo.clusters) {
            cores += cluster.coreCount;
        }
        sb.append("CPU cores   : ").append(cores).append('\n');
        sb.append("GPU         : ").append(repo.gpu.supported ? repo.gpu.name : "unsupported")
                .append('\n');
        sb.append("Block devs  : ").append(repo.ioDevices.size()).append('\n');
        sb.append("VM tunables : ").append(repo.memorySpecs.size()).append('\n');
        sb.append("Refresh     : ").append(Prefs.intervalMs(requireContext())).append(" ms\n");
        sb.append("Profiles    : ")
                .append(ProfileRepository.get(requireContext()).list().size()).append('\n');
        Ui.codeDialog(requireContext(), getString(R.string.system_information), sb.toString());
    }

    private void showProperties() {
        Tasks.io(() -> {
            String text = readGetProp();
            Tasks.main(() -> {
                if (isAdded()) {
                    Ui.codeDialog(requireContext(), getString(R.string.property_viewer), text);
                }
            });
        });
    }

    private static String readGetProp() {
        StringBuilder sb = new StringBuilder();
        String[] prefixes = {"ro.product", "ro.build", "ro.board", "ro.hardware",
                "ro.soc", "ro.mediatek", "ro.opengles", "ro.kernel", "persist.sys.timezone"};
        try {
            Process process = new ProcessBuilder("getprop").redirectErrorStream(true).start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    for (String prefix : prefixes) {
                        if (line.startsWith("[" + prefix)) {
                            sb.append(line).append('\n');
                            break;
                        }
                    }
                }
            }
            process.waitFor();
        } catch (Exception e) {
            return "getprop unavailable: " + e.getMessage();
        }
        return sb.length() == 0 ? "No matching properties." : sb.toString().trim();
    }

    private void showRootChecker() {
        RootManager manager = RootManager.get();
        Tasks.io(() -> {
            manager.detect();
            String detail = "Root shell : " + (manager.shell() == null ? "none" : "su -c")
                    + "\nProvider   : " + manager.provider().label
                    + "\nVersion    : " + (manager.providerVersion().isEmpty()
                    ? "—" : manager.providerVersion())
                    + "\nAvailable  : " + (manager.isAvailable() ? "yes" : "no")
                    + "\nLast error : " + (manager.lastError().isEmpty()
                    ? "none" : manager.lastError());
            Tasks.main(() -> {
                if (isAdded()) {
                    Ui.codeDialog(requireContext(), getString(R.string.root_checker), detail);
                }
            });
        });
    }

    private void showHistory() {
        List<String> entries = Prefs.history(requireContext());
        StringBuilder sb = new StringBuilder();
        if (entries.isEmpty()) {
            sb.append("No writes recorded yet.");
        } else {
            for (String entry : entries) {
                sb.append(entry).append('\n');
            }
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.command_history)
                .setMessage(sb.toString())
                .setNeutralButton("Clear", (d, w) -> Prefs.clearHistory(requireContext()))
                .setPositiveButton(R.string.close, null)
                .show();
    }

    private void showDiagnostics() {
        RootManager manager = RootManager.get();
        Tasks.io(() -> {
            manager.detect();
            Tasks.main(this::showDiagnosticsNow);
        });
    }

    private void showDiagnosticsNow() {
        if (!isAdded()) {
            return;
        }
        RootManager manager = RootManager.get();
        StringBuilder sb = new StringBuilder();
        sb.append("Package      : ").append(requireContext().getPackageName()).append('\n');
        sb.append("Version      : ").append(appVersion()).append('\n');
        sb.append("Root         : ").append(manager.provider().label)
                .append(manager.isAvailable() ? " (granted)" : " (missing)").append('\n');
        sb.append("SELinux      : ").append(repo.info.selinux).append('\n');
        sb.append("Clusters     : ").append(repo.clusters.size()).append('\n');
        sb.append("GPU source   : ").append(repo.gpu.supported ? repo.gpu.source : "—")
                .append('\n');
        sb.append("Monitoring   : ").append(Prefs.intervalMs(requireContext()))
                .append(" ms, visible screens only\n");
        sb.append("Baseline     : ").append(baseline.all().size()).append(" saved nodes\n");
        sb.append("History      : ").append(Prefs.history(requireContext()).size())
                .append(" entries\n");
        sb.append("Root timeout : ").append(RootManager.DEFAULT_TIMEOUT_MS).append(" ms\n");
        sb.append("Write policy : /sys and /proc/sys only, validated values\n");
        Ui.codeDialog(requireContext(), getString(R.string.diagnostics), sb.toString());
    }

    private void showAbout() {
        Ui.info(requireContext(), getString(R.string.about),
                "Void Kernel Manager " + appVersion()
                        + "\nBuilt by Ditz.\n\nLightweight root kernel control with validated "
                        + "writes, read-back verification and rollback. No daemons, no "
                        + "background polling, no free root shell.");
    }

    private String appVersion() {
        try {
            return requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    private void startImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        importLauncher.launch(intent);
    }

    private void startExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "vkm-backup.json");
        exportLauncher.launch(intent);
    }

    private void writeBackup(Uri uri) {
        if (uri == null) {
            return;
        }
        JSONObject root = new JSONObject();
        try {
            root.put("app", "VKM");
            root.put("version", 1);
            JSONObject values = new JSONObject();
            for (Map.Entry<String, String> entry : baseline.all().entrySet()) {
                values.put(entry.getKey(), entry.getValue());
            }
            root.put("values", values);
            try (OutputStream out = requireContext().getContentResolver()
                    .openOutputStream(uri)) {
                if (out != null) {
                    out.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
                    out.flush();
                }
            }
            Ui.info(requireContext(), "Backup",
                    "Saved " + baseline.all().size() + " node values.");
        } catch (Exception e) {
            Ui.info(requireContext(), "Backup failed", String.valueOf(e.getMessage()));
        }
    }

    private void readBackup(Uri uri) {
        if (uri == null) {
            return;
        }
        try (InputStream in = requireContext().getContentResolver().openInputStream(uri)) {
            if (in == null) {
                return;
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }
            JSONObject root = new JSONObject(sb.toString());
            JSONObject values = root.optJSONObject("values");
            if (values == null) {
                Ui.info(requireContext(), "Restore", "File has no values object.");
                return;
            }
            List<ApplyEngine.Change> changes = new ArrayList<>();
            Iterator<String> keys = values.keys();
            while (keys.hasNext()) {
                String path = keys.next();
                String value = values.optString(path, "");
                NodeSpec generic = NodeSpec.text(path, path, path, true);
                if (generic.validate(value) == null) {
                    changes.add(new ApplyEngine.Change(generic, value));
                }
            }
            if (changes.isEmpty()) {
                Ui.info(requireContext(), "Restore", "No valid values in this file.");
                return;
            }
            Ui.confirm(requireContext(), "Restore",
                    "Write " + changes.size() + " saved value(s) back to the kernel?",
                    () -> executeChanges(changes));
        } catch (Exception e) {
            Ui.info(requireContext(), "Restore failed", String.valueOf(e.getMessage()));
        }
    }
}
