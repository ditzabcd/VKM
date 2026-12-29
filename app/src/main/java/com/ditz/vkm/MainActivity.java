package com.ditz.vkm;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.ditz.vkm.core.Prefs;
import com.ditz.vkm.core.RootShell;
import com.ditz.vkm.hw.Hardware;
import com.ditz.vkm.ui.Ui;
import com.ditz.vkm.ui.BasePage;
import com.ditz.vkm.ui.CpuPage;
import com.ditz.vkm.ui.GpuPage;
import com.ditz.vkm.ui.MoreFragment;
import com.ditz.vkm.ui.OverviewPage;
import com.ditz.vkm.ui.PageFragment;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/** Single activity shell: bottom navigation, toolbar and lifecycle-bound pages. */
public final class MainActivity extends AppCompatActivity implements MoreFragment.Host {
    private MaterialToolbar toolbar;
    private BottomNavigationView nav;
    private boolean subpage;
    private boolean authorized;
    private boolean gateBusy;
    private boolean gateReady;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if ("light".equals(Prefs.theme(this))) {
            setTheme(R.style.Theme_Vkm_Light);
        } else {
            setTheme(R.style.Theme_Vkm);
        }
        // Re-authorize before restoring any hardware page after process recreation.
        super.onCreate(null);
        setContentView(R.layout.activity_main);
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        nav = findViewById(R.id.nav);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("VKM");
        }
        nav.getMenu().findItem(R.id.nav_overview).setChecked(true);
        nav.setOnItemSelectedListener(item -> {
            if (!authorized) return false;
            int id = item.getItemId();
            if (id == R.id.nav_overview) {
                showFragment(new OverviewPage(), "VKM", false);
                return true;
            }
            if (id == R.id.nav_cpu) {
                showFragment(new CpuPage(), "CPU", false);
                return true;
            }
            if (id == R.id.nav_gpu) {
                showFragment(new GpuPage(), "GPU", false);
                return true;
            }
            if (id == R.id.nav_more) {
                showFragment(new MoreFragment(), "More", false);
                return true;
            }
            return false;
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (subpage) {
                    showMore();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
        checkRoot();
    }

    private void checkRoot() {
        if (gateBusy) return;
        gateBusy = true;
        gate("Checking root access", "Allow VKM in your root manager. No settings are changed during discovery.", false);
        Ui.IO.execute(() -> {
            String error = null;
            try {
                RootShell.reset();
                if (!RootShell.available()) {
                    error = "Grant VKM root access, then retry.\n" + RootShell.detail();
                } else {
                    Hardware.invalidate();
                    Hardware.get();
                }
            } catch (RuntimeException e) {
                error = "Hardware discovery failed. Retry to scan again.";
            }
            final String failure = error;
            Ui.MAIN.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                gateBusy = false;
                if (failure != null) gate("Root setup incomplete", failure, true);
                else {
                    gateReady = true;
                    openReadyPage();
                }
            });
        });
    }

    private void gate(String title, String message, boolean retry) {
        nav.setVisibility(View.GONE);
        toolbar.setTitle("VKM");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(this, 28);
        box.setPadding(p, p, p, p);
        box.addView(Ui.medium(this, title, 28, R.attr.vkm_text));
        android.widget.TextView body = Ui.text(this, message, 16, R.attr.vkm_text2);
        body.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 24));
        box.addView(body);
        if (retry) {
            com.google.android.material.button.MaterialButton button =
                    new com.google.android.material.button.MaterialButton(this);
            button.setText("Retry root check");
            button.setOnClickListener(v -> checkRoot());
            box.addView(button);
        }
        FrameLayout host = findViewById(R.id.content);
        host.removeAllViews();
        host.addView(box, new FrameLayout.LayoutParams(-1, -1));
    }

    @Override
    protected void onPostResume() {
        super.onPostResume();
        openReadyPage();
    }

    private void openReadyPage() {
        if (!gateReady || authorized || getSupportFragmentManager().isStateSaved()
                || !getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return;
        authorized = true;
        ((FrameLayout) findViewById(R.id.content)).removeAllViews();
        nav.setVisibility(View.VISIBLE);
        showFragment(new OverviewPage(), "VKM", false);
    }

    private void showMore() {
        if (nav.getSelectedItemId() != R.id.nav_more) {
            nav.setSelectedItemId(R.id.nav_more);
        } else {
            showFragment(new MoreFragment(), "More", false);
        }
    }

    private void showFragment(Fragment fragment, String title, boolean sub) {
        if (!authorized) return;
        subpage = sub;
        toolbar.setTitle(title);
        if (sub) {
            toolbar.setNavigationIcon(R.drawable.ic_back);
            toolbar.setNavigationOnClickListener(v -> showMore());
        } else {
            toolbar.setNavigationIcon(null);
            toolbar.setNavigationOnClickListener(null);
        }
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.content, fragment)
                .commit();
    }

    @Override
    public void openPage(String key, String title) {
        showFragment(PageFragment.newInstance(key), title, true);
    }
}
