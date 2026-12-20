package com.ditz.vkm;

import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.ditz.vkm.core.Prefs;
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if ("light".equals(Prefs.theme(this))) {
            setTheme(R.style.Theme_Vkm_Light);
        } else {
            setTheme(R.style.Theme_Vkm);
        }
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        nav = findViewById(R.id.nav);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("VKM");
        }
        showFragment(new OverviewPage(), "VKM", false);
        nav.getMenu().findItem(R.id.nav_overview).setChecked(true);
        nav.setOnItemSelectedListener(item -> {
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
    }

    private void showMore() {
        if (nav.getSelectedItemId() != R.id.nav_more) {
            nav.setSelectedItemId(R.id.nav_more);
        } else {
            showFragment(new MoreFragment(), "More", false);
        }
    }

    private void showFragment(Fragment fragment, String title, boolean sub) {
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
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.content, fragment)
                .commit();
    }

    @Override
    public void openPage(String key, String title) {
        showFragment(PageFragment.newInstance(key), title, true);
    }
}
