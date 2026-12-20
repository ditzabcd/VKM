package com.ditz.vkm.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.ditz.vkm.R;
import com.ditz.vkm.device.DeviceRepository;
import com.ditz.vkm.engine.ApplyEngine;
import com.ditz.vkm.engine.BaselineStore;
import com.ditz.vkm.monitor.Ticker;
import com.ditz.vkm.profiles.ProfileRepository;
import com.ditz.vkm.sysfs.NodeSpec;
import com.ditz.vkm.util.Fmt;
import com.ditz.vkm.util.Prefs;
import com.ditz.vkm.util.Tasks;

import java.util.ArrayList;
import java.util.List;

/**
 * Screen scaffold: one scroll container, one lifecycle bound ticker, shared
 * apply/rollback helpers. Subclasses only build rows and render values.
 */
public abstract class BaseFragment extends Fragment {

    protected LinearLayout content;
    protected DeviceRepository repo;
    protected BaselineStore baseline;
    protected ProfileRepository profiles;
    private Ticker ticker;
    private boolean built;
    private boolean started;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.view_scroll, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        content = view.findViewById(R.id.content);
        baseline = BaselineStore.get(requireContext());
        profiles = ProfileRepository.get(requireContext());
        repo = DeviceRepository.peek();
        if (repo != null) {
            build(content);
            built = true;
            if (started) {
                startTicker();
            }
            return;
        }
        // Discovery probes root once; keep it off the main thread so a root
        // prompt can never block the UI thread.
        Tasks.io(() -> {
            DeviceRepository loaded = DeviceRepository.get(requireContext());
            Tasks.main(() -> {
                if (!isAdded() || built) {
                    return;
                }
                repo = loaded;
                build(content);
                built = true;
                if (started) {
                    startTicker();
                }
                render();
            });
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        started = true;
        if (built) {
            startTicker();
        }
    }

    @Override
    public void onPause() {
        started = false;
        stopTicker();
        super.onPause();
    }

    private void startTicker() {
        if (ticker != null) {
            return;
        }
        ticker = new Ticker(Prefs.intervalMs(requireContext()), this::tick);
        ticker.start();
        tick();
    }

    private void stopTicker() {
        if (ticker != null) {
            ticker.stop();
            ticker = null;
        }
    }

    private void tick() {
        if (!isAdded()) {
            return;
        }
        try {
            repo.refresh();
            render();
        } catch (RuntimeException e) {
            // A malformed node must never force close a monitoring screen; the
            // last values stay visible until the next successful tick.
        }
    }

    protected abstract void build(LinearLayout content);

    /** Called after every refresh; update existing TextViews only. */
    protected abstract void render();

    protected String display(NodeSpec spec, String raw) {
        if (raw == null) {
            return "—";
        }
        if (spec == null) {
            return raw;
        }
        if ("kHz".equals(spec.unit)) {
            try {
                return Fmt.khz(Long.parseLong(raw));
            } catch (NumberFormatException ignored) {
                return raw;
            }
        }
        if ("Hz".equals(spec.unit)) {
            try {
                return Fmt.hz(Long.parseLong(raw));
            } catch (NumberFormatException ignored) {
                return raw;
            }
        }
        return raw;
    }

    protected void requestChange(NodeSpec spec, String value) {
        String current = repo.access.read(spec.path);
        String message = spec.path + "\n\n"
                + display(spec, current) + " → " + display(spec, value);
        Ui.confirm(requireContext(), spec.label, message,
                () -> executeChanges(
                        java.util.Collections.singletonList(new ApplyEngine.Change(spec, value))));
    }

    protected void executeChanges(List<ApplyEngine.Change> changes) {
        if (changes.isEmpty()) {
            Ui.info(requireContext(), getString(R.string.apply), "Nothing to change.");
            return;
        }
        Tasks.io(() -> {
            ApplyEngine.Report report = ApplyEngine.apply(repo.access, baseline, changes);
            if (report.success()) {
                Prefs.addHistory(requireContext(), timeStamp() + " " + concise(report));
            }
            Tasks.main(() -> {
                if (!isAdded()) {
                    return;
                }
                Ui.info(requireContext(),
                        report.success() ? "Applied" : "Not applied",
                        report.summary());
                repo.refresh();
                render();
            });
        });
    }

    protected void restorePrevious(List<NodeSpec> specs) {
        List<ApplyEngine.Change> changes = new ArrayList<>();
        for (NodeSpec spec : specs) {
            String previous = baseline.get(spec.path);
            if (previous != null && spec.allows(previous)) {
                changes.add(new ApplyEngine.Change(spec, previous));
            }
        }
        if (changes.isEmpty()) {
            Ui.info(requireContext(), getString(R.string.restore_previous),
                    "No saved previous values for these settings yet.");
            return;
        }
        Ui.confirm(requireContext(), getString(R.string.restore_previous),
                "Restore " + changes.size() + " saved value(s)?",
                () -> executeChanges(changes));
    }

    private static String concise(ApplyEngine.Report report) {
        int ok = report.items.size() - report.failed();
        return ok + "/" + report.items.size() + " applied";
    }

    private static String timeStamp() {
        return new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                .format(new java.util.Date());
    }
}
