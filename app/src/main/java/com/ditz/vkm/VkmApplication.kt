package com.ditz.vkm

import android.app.Application
import com.ditz.vkm.shell.ShizukuManager
import com.ditz.vkm.service.GameBoostRegistry
import com.ditz.vkm.util.AppVisibilityMonitor
import com.topjohnwu.superuser.Shell
import rikka.shizuku.Shizuku

class VkmApplication : Application() {
    companion object {
        init {
            // Set settings before the main shell can be created
            Shell.enableVerboseLogging = BuildConfig.DEBUG
            Shell.setDefaultBuilder(
                Shell.Builder.create()
                    .setFlags(Shell.FLAG_REDIRECT_STDERR)
                    .setTimeout(10)
            )
        }
    }

    override fun onCreate() {
        super.onCreate()

        ShizukuManager.init(this)
        AppVisibilityMonitor.init(this)
        val gameBoost = GameBoostRegistry.manager(this)
        // The first reconcile can run before the Shizuku binder arrives and
        // report a false RecoveryRequired; re-check once the backend exists.
        ShizukuManager.addBinderReceivedListener(Shizuku.OnBinderReceivedListener { gameBoost.requestReconcile() })
    }
}
