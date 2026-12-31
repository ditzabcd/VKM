package com.ditz.vkm.ui;

import android.os.Bundle;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Hosts a secondary page selected from More. */
public final class PageFragment extends BasePage {
    private static final String ARG_KEY = "key";

    public static PageFragment newInstance(String key) {
        PageFragment f = new PageFragment();
        Bundle b = new Bundle();
        b.putString(ARG_KEY, key);
        f.setArguments(b);
        return f;
    }

    @Override
    protected void build(LinearLayout root) {
        String key = getArguments() == null ? "" : getArguments().getString(ARG_KEY, "");
        Ui.header(root, Pages.titleOf(key), "Device information and supported controls.");
        Pages.build(this, key, root);
    }
}
