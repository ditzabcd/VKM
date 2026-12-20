package com.ditz.vkm;

import android.app.Application;

import com.ditz.vkm.core.ChangeLog;
import com.ditz.vkm.core.Profiles;

import java.io.File;

/** Process entry point: initializes local stores only. No services or receivers. */
public final class VkmApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        ChangeLog.init(new File(getFilesDir(), "changelog.jsonl"));
        Profiles.init(this);
    }
}
