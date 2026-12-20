package com.ditz.vkm

import android.app.Application
import com.ditz.vkm.shell.ShizukuManager
import com.ditz.vkm.util.AppVisibilityMonitor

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
    }
}
