package com.ditz.vkm.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.ditz.vkm.R;
import com.ditz.vkm.device.DeviceRepository;
import com.ditz.vkm.root.RootManager;
import com.ditz.vkm.util.Tasks;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/** Single activity shell: toolbar, five tabs, lifecycle correct fragment swap. */
public final class MainActivity extends AppCompatActivity {

    private static boolean rootNoticeShown;

    private MaterialToolbar toolbar;
    private BottomNavigationView bottomNav;
    private Fragment current;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        toolbar = findViewById(R.id.toolbar);
        bottomNav = findViewById(R.id.bottom_nav);
        View root = findViewById(R.id.root);

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_settings) {
                startActivity(new Intent(this, SettingsActivity.class));
                return true;
            }
            return false;
        });

        bottomNav.setOnItemSelectedListener(item -> {
            show(item.getItemId());
            return true;
        });

        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(R.id.nav_home);
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (bottomNav.getSelectedItemId() != R.id.nav_home) {
                    bottomNav.setSelectedItemId(R.id.nav_home);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        Tasks.io(() -> DeviceRepository.get(this));
        explainRootOnce();
    }

    private void explainRootOnce() {
        if (rootNoticeShown) {
            return;
        }
        rootNoticeShown = true;
        Tasks.io(() -> {
            boolean available = RootManager.get().isAvailable();
            Tasks.main(() -> {
                if (!available && !isFinishing()) {
                    Ui.info(this, getString(R.string.root_missing),
                            getString(R.string.root_missing_body));
                }
            });
        });
    }

    private void show(int itemId) {
        FragmentManager manager = getSupportFragmentManager();
        Fragment target = manager.findFragmentByTag(tagFor(itemId));
        FragmentTransaction transaction = manager.beginTransaction().setReorderingAllowed(true);
        if (target == null) {
            target = create(itemId);
            transaction.add(R.id.container, target, tagFor(itemId));
        }
        for (Fragment fragment : manager.getFragments()) {
            if (fragment != target) {
                transaction.hide(fragment);
            }
        }
        transaction.show(target);
        transaction.commit();
        current = target;
        toolbar.setTitle(titleFor(itemId));
    }

    private Fragment create(int itemId) {
        if (itemId == R.id.nav_cpu) {
            return new CpuFragment();
        }
        if (itemId == R.id.nav_gpu) {
            return new GpuFragment();
        }
        if (itemId == R.id.nav_memory) {
            return new MemoryFragment();
        }
        if (itemId == R.id.nav_tools) {
            return new ToolsFragment();
        }
        return new HomeFragment();
    }

    private static String tagFor(int itemId) {
        if (itemId == R.id.nav_cpu) {
            return "cpu";
        }
        if (itemId == R.id.nav_gpu) {
            return "gpu";
        }
        if (itemId == R.id.nav_memory) {
            return "memory";
        }
        if (itemId == R.id.nav_tools) {
            return "tools";
        }
        return "home";
    }

    private String titleFor(int itemId) {
        if (itemId == R.id.nav_cpu) {
            return getString(R.string.cpu_title);
        }
        if (itemId == R.id.nav_gpu) {
            return getString(R.string.gpu_title);
        }
        if (itemId == R.id.nav_memory) {
            return getString(R.string.memory_title);
        }
        if (itemId == R.id.nav_tools) {
            return getString(R.string.tools_title);
        }
        return getString(R.string.app_long_name);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
    }
}
