package com.ditz.vkm.ui;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.ditz.vkm.R;
import com.ditz.vkm.util.Tasks;
import com.google.android.material.appbar.MaterialToolbar;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Read-only sysfs browser. Directories are navigable, files are shown in a
 * dialog. There is no write path and no shell, by design.
 */
public final class SysfsBrowserActivity extends AppCompatActivity {

    private static final String START = "/sys/devices/system/cpu";

    private TextView pathView;
    private ListView listView;
    private String currentPath = START;
    private ArrayAdapter<String> adapter;
    private final List<File> entries = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sysfs_browser);
        Ui.applyInsets(findViewById(R.id.root));
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(R.string.sysfs_browser);
        toolbar.setNavigationOnClickListener(v -> back());
        pathView = findViewById(R.id.path);
        listView = findViewById(R.id.list);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1,
                android.R.id.text1, new ArrayList<>());
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) -> open(entries.get(position)));
        getOnBackPressedDispatcher().addCallback(this,
                new androidx.activity.OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        back();
                    }
                });
        load(START);
    }

    private void back() {
        File parent = new File(currentPath).getParentFile();
        if (parent == null || !parent.getAbsolutePath().startsWith("/sys")) {
            finish();
            return;
        }
        load(parent.getAbsolutePath());
    }

    private void load(String path) {
        currentPath = path;
        pathView.setText(path);
        entries.clear();
        File dir = new File(path);
        File[] children = dir.listFiles();
        if (children != null) {
            Arrays.sort(children, Comparator
                    .comparing((File f) -> !f.isDirectory())
                    .thenComparing(f -> f.getName().toLowerCase(java.util.Locale.US)));
            entries.addAll(Arrays.asList(children));
        }
        List<String> labels = new ArrayList<>(entries.size());
        for (File file : entries) {
            labels.add(file.isDirectory() ? file.getName() + "/" : file.getName());
        }
        if (labels.isEmpty()) {
            labels.add("(empty)");
        }
        adapter.clear();
        adapter.addAll(labels);
        adapter.notifyDataSetChanged();
    }

    private void open(File file) {
        if (file.isDirectory()) {
            load(file.getAbsolutePath());
            return;
        }
        Tasks.io(() -> {
            String content = com.ditz.vkm.util.ProcFiles.readAll(file.getAbsolutePath());
            if (content == null || content.isEmpty()) {
                content = "(unreadable or empty)";
            }
            final String body = content.length() > 8000
                    ? content.substring(0, 8000) + "\n… truncated"
                    : content;
            Tasks.main(() -> Ui.codeDialog(this, file.getAbsolutePath(), body));
        });
    }
}
