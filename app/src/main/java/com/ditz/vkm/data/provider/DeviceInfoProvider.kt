package com.ditz.vkm.data.provider

import android.os.Build
import com.ditz.vkm.data.model.SystemOverview
import com.ditz.vkm.shell.ShizukuManager
import com.ditz.vkm.shell.ShellManager

object DeviceInfoProvider {
    fun getOverview(): SystemOverview {
        // uname release; SELinux denies apps /proc/version (audit spam on every poll)
        val kernelVersion = System.getProperty("os.version")?.split("-")?.getOrNull(0) ?: "Unknown"

        val isRoot = ShellManager.hasRoot()
        val isShizukuActive = ShizukuManager.isAvailable() && ShizukuManager.hasPermission()

        return SystemOverview(
            deviceName = "${Build.MANUFACTURER} ${Build.MODEL}",
            kernelVersion = kernelVersion,
            isShizukuActive = isShizukuActive,
            isRootActive = isRoot
        )
    }
}
