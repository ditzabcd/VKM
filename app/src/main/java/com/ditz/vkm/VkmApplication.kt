package com.ditz.vkm

import android.app.Application
import com.ditz.vkm.shell.ShizukuManager
import com.ditz.vkm.service.GameBoostRegistry
import com.ditz.vkm.util.AppVisibilityMonitor
import rikka.shizuku.Shizuku

class VkmApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // One off probe so the first screen can read the cached answer instead of
        // waiting on `su` while composing.
        java.util.concurrent.CompletableFuture.runAsync {
            com.ditz.vkm.shell.ShellManager.hasRoot()
        }

        ShizukuManager.init(this)
        AppVisibilityMonitor.init(this)
        val gameBoost = GameBoostRegistry.manager(this)
        // The first reconcile can run before the Shizuku binder arrives and
        // report a false RecoveryRequired; re-check once the backend exists.
        ShizukuManager.addBinderReceivedListener(Shizuku.OnBinderReceivedListener { gameBoost.requestReconcile() })
    }
}
