package com.ditz.vkm.ui;

import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.ditz.vkm.R;
import com.ditz.vkm.core.Prefs;
import com.ditz.vkm.core.SafeConfig;
import com.ditz.vkm.core.Sysfs;
import com.ditz.vkm.core.ValueCheck;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Collections;
import java.util.function.Consumer;
import java.util.function.Function;

/** Base class for all pages: lifecycle-aware live refresh and safe control rows. */
public abstract class BasePage extends Fragment {
    private static final class Binding {
        final Consumer<Map<String, String>> updater;
        final List<String> paths;

        Binding(Consumer<Map<String, String>> updater, String[] paths) {
            this.updater = updater;
            this.paths = new ArrayList<>();
            if (paths != null) {
                for (String p : paths) {
                    if (p != null) {
                        this.paths.add(p);
                    }
                }
            }
        }
    }

    protected LinearLayout root;
    private ScrollView scroll;
    private final List<Binding> bindings = new ArrayList<>();
    private final List<String> extraPaths = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean resumed;
    private boolean inFlight;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!resumed || !isAdded()) {
                return;
            }
            refresh();
            handler.postDelayed(this, Prefs.refreshMs(requireContext().getApplicationContext()));
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        Context c = requireContext();
        ScrollView sv = new ScrollView(c);
        scroll = sv;
        sv.setFillViewport(true);
        sv.setBackgroundColor(Ui.color(c, R.attr.vkm_bg));
        sv.setClipToPadding(false);
        sv.setPadding(0, 0, 0, Ui.dp(c, 24));
        root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        // Keep refreshed selectable text from taking initial focus and scrolling the page.
        root.setFocusableInTouchMode(true);
        root.setPadding(Ui.dp(c, 16), Ui.dp(c, 4), Ui.dp(c, 16), Ui.dp(c, 8));
        sv.addView(root, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        build(root);
        if (savedInstanceState != null && scroll != null) {
            int y = savedInstanceState.getInt("scroll_y", 0);
            ScrollView expected = scroll;
            expected.post(() -> { if (scroll == expected) expected.scrollTo(0, y); });
        }
    }

    protected abstract void build(LinearLayout root);

    protected void section(LinearLayout parent, String title) {
        android.widget.TextView t = Ui.medium(requireContext(), title, 12, R.attr.vkm_accent);
        t.setAllCaps(true);
        t.setLetterSpacing(0.08f);
        androidx.core.view.ViewCompat.setAccessibilityHeading(t, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(requireContext(), 18);
        lp.bottomMargin = Ui.dp(requireContext(), 2);
        lp.leftMargin = Ui.dp(requireContext(), 4);
        parent.addView(t, lp);
    }

    /** Adds a card surface and returns the inner vertical container. */
    protected LinearLayout card(LinearLayout parent) {
        Context c = requireContext();
        com.google.android.material.card.MaterialCardView cv = Ui.card(c);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(c, 8);
        clp.bottomMargin = Ui.dp(c, 8);
        parent.addView(cv, clp);
        LinearLayout inner = new LinearLayout(c);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(Ui.dp(c, 18), Ui.dp(c, 4), Ui.dp(c, 18), Ui.dp(c, 4));
        cv.addView(inner);
        return inner;
    }

    protected void divider(LinearLayout parent) {
        View v = new View(requireContext());
        v.setBackgroundColor(Ui.color(requireContext(), R.attr.vkm_outline));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.topMargin = Ui.dp(requireContext(), 6);
        parent.addView(v, lp);
    }

    public void bind(Consumer<Map<String, String>> updater, String... paths) {
        bindings.add(new Binding(updater, paths));
    }

    public void watch(String... paths) {
        if (paths == null) {
            return;
        }
        for (String p : paths) {
            if (p != null && !extraPaths.contains(p)) {
                extraPaths.add(p);
            }
        }
    }

    /** Hook for pages that compute custom live values from the batch map. */
    protected void onData(Map<String, String> data) {
    }

    protected RowView info(LinearLayout parent, String title, String desc,
                           Function<Map<String, String>, String> fmt, String... paths) {
        RowView row = new RowView(requireContext(), title, desc);
        parent.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        bind(m -> row.setValue(fmt.apply(m)), paths);
        return row;
    }

    protected RowView staticRow(LinearLayout parent, String title, String desc, String value) {
        RowView row = new RowView(requireContext(), title, desc);
        row.setValue(value == null || value.trim().isEmpty() ? "—" : value);
        parent.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    protected RowView unsupported(LinearLayout parent, String title, String desc) {
        RowView row = new RowView(requireContext(), title, desc);
        row.setStatus("UNSUPPORTED", R.attr.vkm_text2);
        row.setValue("No compatible interface on this kernel");
        parent.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    protected RowView switchRow(LinearLayout parent, String title, String desc, String path,
                                SafeConfig.Validator validator) {
        RowView row = controlRow(parent, title, desc);
        row.attachSwitch(v -> apply(row, title, path, v, validator));
        bind(m -> {
            String raw = m.get(path);
            row.setSwitch("1".equals(raw != null ? raw.trim() : ""));
            row.setValue(raw == null ? "—" : raw.trim());
        }, path);
        checkControl(row, path);
        return row;
    }

    protected RowView dropdownRow(LinearLayout parent, String title, String desc, String path,
                                  String[] options, SafeConfig.Validator validator) {
        RowView row = controlRow(parent, title, desc);
        row.attachDropdown(options, pick -> {
            SafeConfig.Validator v = validator;
            if (v == null) {
                List<String> allowed = Arrays.asList(options);
                v = value -> ValueCheck.validateOneOf(value, allowed);
            }
            apply(row, title, path, pick, v);
        });
        bind(m -> {
            String raw = m.get(path);
            if (raw != null) {
                String selected = ValueCheck.selectedValue(raw);
                row.setDropdown(selected == null ? raw.trim() : selected);
                row.setValue(raw.trim());
            }
        }, path);
        checkControl(row, path);
        return row;
    }

    protected RowView sliderRow(LinearLayout parent, String title, String desc, String path,
                                String[] values, String[] labels, SafeConfig.Validator validator) {
        RowView row = controlRow(parent, title, desc);
        List<String> allowed = Arrays.asList(values);
        SafeConfig.Validator v = validator != null ? validator
                : val -> ValueCheck.validateOneOf(val, allowed);
        row.attachSlider(labels, values, pick -> apply(row, title, path, pick, v));
        bind(m -> {
            String raw = m.get(path);
            if (raw == null) {
                return;
            }
            String t = raw.trim();
            for (int i = 0; i < values.length; i++) {
                if (ValueCheck.sameValue(values[i], t)) {
                    row.setSliderIndex(i);
                    row.setValue(labels[i]);
                    return;
                }
            }
            row.setValue(t);
        }, path);
        checkControl(row, path);
        return row;
    }

    protected RowView buttonRow(LinearLayout parent, String title, String desc, String label,
                                Runnable onClick, Runnable onLongClick) {
        RowView row = new RowView(requireContext(), title, desc);
        row.setValue("");
        row.attachButton(label, onClick, onLongClick);
        parent.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private RowView controlRow(LinearLayout parent, String title, String desc) {
        RowView row = new RowView(requireContext(), title, desc);
        row.setStatus("CHECKING", R.attr.vkm_text2);
        parent.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private void checkControl(RowView row, String path) {
        row.setControlsEnabled(false);
        LinearLayout expected = root;
        Ui.IO.execute(() -> {
            String reason;
            try {
                String current = ValueCheck.selectedValue(Sysfs.read(path));
                reason = current == null ? "Current value unavailable" : SafeConfig.rejection(path, current);
            } catch (RuntimeException e) {
                reason = "Interface check failed";
            }
            String failure = reason;
            Ui.MAIN.post(() -> {
                if (root == expected && isAdded()) row.setControlAvailability(failure);
            });
        });
    }

    public void apply(RowView row, String label, String path, String value,
                      SafeConfig.Validator validator) {
        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Apply " + label + "?")
                .setMessage(path + "\n\nNew value: " + value
                        + "\nThe current value is saved before writing. Read-back is checked; rollback is attempted on failure.")
                .setNegativeButton("Cancel", (d, w) -> requestRefresh())
                .setOnCancelListener(d -> requestRefresh())
                .setPositiveButton("Apply", (d, w) -> applyConfirmed(row, label, path, value, validator))
                .show();
    }

    private void applyConfirmed(RowView row, String label, String path, String value,
                                SafeConfig.Validator validator) {
        final LinearLayout expected = root;
        final Context app = requireContext().getApplicationContext();
        if (row != null) row.setControlsEnabled(false);
        Ui.IO.execute(() -> {
            SafeConfig.Outcome o = SafeConfig.apply(label, path, value, validator);
            Ui.MAIN.post(() -> {
                if (root != expected || !isAdded()) {
                    return;
                }
                if (row != null) {
                    row.setControlsEnabled(true);
                    row.setStatus(o.ok ? "VERIFIED" : "FAILED", o.ok ? R.attr.vkm_ok : R.attr.vkm_err);
                }
                if (resumed) Toast.makeText(app, label + ": " + o.message, Toast.LENGTH_LONG).show();
                requestRefresh();
            });
        });
    }

    public void requestRefresh() {
        handler.removeCallbacks(tick);
        if (resumed) {
            handler.post(tick);
        }
    }

    private void refresh() {
        if (inFlight) {
            return;
        }
        List<String> paths = new ArrayList<>();
        for (Binding b : bindings) {
            for (String p : b.paths) {
                if (Sysfs.validPath(p) && !paths.contains(p)) {
                    paths.add(p);
                }
            }
        }
        for (String p : extraPaths) {
            if (Sysfs.validPath(p) && !paths.contains(p)) {
                paths.add(p);
            }
        }
        if (paths.isEmpty() && bindings.isEmpty()) {
            return;
        }
        inFlight = true;
        final LinearLayout expected = root;
        Ui.IO.execute(() -> {
            Map<String, String> sampled;
            try {
                sampled = Sysfs.readMany(paths);
            } catch (RuntimeException e) {
                sampled = Collections.emptyMap();
            }
            final Map<String, String> data = sampled;
            Ui.MAIN.post(() -> {
                if (root != expected) return;
                inFlight = false;
                if (!resumed || !isAdded() || root != expected) {
                    return;
                }
                for (Binding b : bindings) {
                    try {
                        b.updater.accept(data);
                    } catch (Exception ignored) {
                        // a broken value must not stop the rest of the page
                    }
                }
                onData(data);
            });
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        resumed = true;
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    @Override
    public void onPause() {
        resumed = false;
        handler.removeCallbacks(tick);
        super.onPause();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        if (scroll != null) state.putInt("scroll_y", scroll.getScrollY());
    }

    @Override
    public void onDestroyView() {
        resumed = false;
        handler.removeCallbacks(tick);
        root = null;
        scroll = null;
        inFlight = false;
        bindings.clear();
        extraPaths.clear();
        super.onDestroyView();
    }

    protected static String nz(String v) {
        return v == null || v.trim().isEmpty() ? "—" : v.trim();
    }

    protected static int parseResource(String raw, int def) {
        if (raw == null) {
            return def;
        }
        String t = raw.trim();
        int a = t.indexOf('[');
        int b = t.indexOf(']');
        if (a >= 0 && b > a) {
            t = t.substring(a + 1, b);
        }
        return (int) com.ditz.vkm.hw.ProcParsers.parseLong(t, def);
    }

    protected static int statusColorAttr(boolean ok) {
        return ok ? R.attr.vkm_ok : R.attr.vkm_err;
    }
}
