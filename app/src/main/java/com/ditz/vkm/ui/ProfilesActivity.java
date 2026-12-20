package com.ditz.vkm.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.ditz.vkm.R;
import com.ditz.vkm.device.DeviceRepository;
import com.ditz.vkm.engine.ApplyEngine;
import com.ditz.vkm.engine.BaselineStore;
import com.ditz.vkm.profiles.Profile;
import com.ditz.vkm.profiles.ProfileRepository;
import com.ditz.vkm.sysfs.NodeSpec;
import com.ditz.vkm.util.Tasks;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Save, apply, update, export and import device profiles. */
public final class ProfilesActivity extends AppCompatActivity {

    private ProfileRepository repository;
    private volatile DeviceRepository device;
    private ListView listView;
    private ProfileAdapter adapter;
    private final List<Profile> profiles = new ArrayList<>();
    private Profile pendingExport;

    private final ActivityResultLauncher<Intent> exportLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK && result.getData() != null
                                && pendingExport != null) {
                            writeProfile(result.getData().getData(), pendingExport);
                        }
                        pendingExport = null;
                    });

    private final ActivityResultLauncher<Intent> importLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                            readProfile(result.getData().getData());
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profiles);
        Ui.applyInsets(findViewById(R.id.root));
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        repository = ProfileRepository.get(this);
        listView = findViewById(R.id.list);
        adapter = new ProfileAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position < profiles.size()) {
                showOptions(profiles.get(position));
            }
        });
        findViewById(R.id.btn_new).setOnClickListener(v -> promptNewProfile());
        findViewById(R.id.btn_import).setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            importLauncher.launch(intent);
        });
        Tasks.io(() -> {
            DeviceRepository loaded = DeviceRepository.get(this);
            device = loaded;
            repository.ensureDefaults(loaded);
            Tasks.main(this::refresh);
        });
    }

    private void refresh() {
        profiles.clear();
        profiles.addAll(repository.list());
        adapter.notifyDataSetChanged();
    }

    /** Two line list: profile name over its value count and source. */
    private final class ProfileAdapter extends android.widget.BaseAdapter {
        @Override
        public int getCount() {
            return profiles.size();
        }

        @Override
        public Object getItem(int position) {
            return profiles.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public android.view.View getView(int position, android.view.View convertView,
                                         android.view.ViewGroup parent) {
            android.view.View view = convertView != null ? convertView
                    : getLayoutInflater().inflate(R.layout.item_profile, parent, false);
            Profile profile = profiles.get(position);
            ((android.widget.TextView) view.findViewById(R.id.title)).setText(profile.name);
            ((android.widget.TextView) view.findViewById(R.id.summary)).setText(profile.summary());
            return view;
        }
    }

    private void promptNewProfile() {
        if (device == null) {
            toast("Still loading device state");
            return;
        }
        EditText input = new EditText(this);
        input.setHint("Profile name");
        input.setSingleLine(true);
        int pad = Ui.dp(this, 20);
        input.setPadding(pad, Ui.dp(this, 8), pad, 0);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.new_profile)
                .setView(input)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(
                androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            String error = Profile.validateName(name);
            if (error != null) {
                input.setError(error);
                return;
            }
            dialog.dismiss();
            Tasks.io(() -> {
                Profile profile = repository.capture(name, device.settingSpecs(), device.access);
                boolean saved = repository.save(profile);
                Tasks.main(() -> {
                    toast(saved ? "Saved " + profile.values.size() + " values"
                            : "Could not save profile");
                    refresh();
                });
            });
        }));
        dialog.show();
    }

    private void showOptions(Profile profile) {
        if (device == null) {
            toast("Still loading device state");
            return;
        }
        String[] actions = {"Apply", "Update from device", "Export", "Delete"};
        new MaterialAlertDialogBuilder(this)
                .setTitle(profile.name)
                .setItems(actions, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            confirmApply(profile);
                            break;
                        case 1:
                            updateFromDevice(profile);
                            break;
                        case 2:
                            pendingExport = profile;
                            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                            intent.addCategory(Intent.CATEGORY_OPENABLE);
                            intent.setType("application/json");
                            intent.putExtra(Intent.EXTRA_TITLE,
                                    "vkm-" + profile.name.toLowerCase().replace(' ', '-') + ".json");
                            exportLauncher.launch(intent);
                            break;
                        default:
                            confirmDelete(profile);
                            break;
                    }
                })
                .show();
    }

    private void confirmApply(Profile profile) {
        Map<String, NodeSpec> specs = new HashMap<>();
        for (NodeSpec spec : device.settingSpecs()) {
            specs.put(spec.path, spec);
        }
        List<ApplyEngine.Change> changes = new ArrayList<>();
        int skipped = 0;
        for (Map.Entry<String, String> entry : profile.values.entrySet()) {
            NodeSpec spec = specs.get(entry.getKey());
            if (spec == null || spec.validate(entry.getValue()) != null) {
                skipped++;
                continue;
            }
            changes.add(new ApplyEngine.Change(spec, entry.getValue()));
        }
        if (changes.isEmpty()) {
            Ui.info(this, "Apply profile",
                    "None of the settings in this profile are supported on this device.");
            return;
        }
        String message = "Apply " + changes.size() + " setting(s)?"
                + (skipped > 0 ? "\n\n" + skipped + " unsupported value(s) will be skipped." : "")
                + "\n\nEvery write is verified and rolled back on failure.";
        Ui.confirm(this, profile.name, message, () -> Tasks.io(() -> {
            ApplyEngine.Report report = ApplyEngine.apply(device.access,
                    BaselineStore.get(this), changes);
            Tasks.main(() -> Ui.info(this,
                    report.success() ? "Profile applied" : "Profile not applied",
                    report.summary()));
        }));
    }

    private void updateFromDevice(Profile profile) {
        Tasks.io(() -> {
            Profile captured = repository.capture(profile.name, device.settingSpecs(),
                    device.access);
            boolean saved = repository.save(captured);
            Tasks.main(() -> {
                toast(saved ? "Updated " + captured.values.size() + " values"
                        : "Could not update profile");
                refresh();
            });
        });
    }

    private void confirmDelete(Profile profile) {
        Ui.confirm(this, "Delete profile", "Delete \"" + profile.name + "\"?", () -> {
            repository.delete(profile);
            refresh();
        });
    }

    private void writeProfile(Uri uri, Profile profile) {
        if (uri == null) {
            return;
        }
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) {
                return;
            }
            out.write(repository.exportString(profile).getBytes(StandardCharsets.UTF_8));
            out.flush();
            toast("Exported " + profile.name);
        } catch (Exception e) {
            Ui.info(this, "Export failed", String.valueOf(e.getMessage()));
        }
    }

    private void readProfile(Uri uri) {
        if (uri == null) {
            return;
        }
        try (InputStream in = getContentResolver().openInputStream(uri)) {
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
            Profile imported = repository.importString(sb.toString());
            boolean exists = false;
            for (Profile existing : repository.list()) {
                if (existing.name.equalsIgnoreCase(imported.name)) {
                    exists = true;
                    break;
                }
            }
            if (exists) {
                Ui.confirm(this, "Profile exists",
                        "Overwrite \"" + imported.name + "\"?",
                        () -> saveImported(imported));
            } else {
                saveImported(imported);
            }
        } catch (Exception e) {
            Ui.info(this, "Import failed", String.valueOf(e.getMessage()));
        }
    }

    private void saveImported(Profile profile) {
        boolean saved = repository.save(profile);
        toast(saved ? "Imported " + profile.name : "Could not save profile");
        refresh();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
