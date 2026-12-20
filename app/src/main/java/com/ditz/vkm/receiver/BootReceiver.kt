package com.ditz.vkm.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.ditz.vkm.service.BatteryMonitorService
import com.ditz.vkm.service.BootApplyService
import com.ditz.vkm.service.BootSettingsManager
import com.ditz.vkm.service.GameBoostAutoBoost
import com.ditz.vkm.service.GameBoostService
import com.ditz.vkm.service.GameBoostSnapshotStore

/**
 * Restarts the battery monitor foreground service after device boot
 * if the user had previously enabled the persistent notification.
 * Also starts [BootApplyService] if any "apply on boot" settings are enabled.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        // A previous-boot Game Boost session is never resumed: remove its
        // ownership snapshot so a reboot cannot replay stale tuning. Game Boost
        // starts at boot only through the explicit opt-in "apply on boot"
        // setting (BootApplyService) or per-app auto boost.
        val gameBoostStore = GameBoostSnapshotStore(context)
        gameBoostStore.load()?.let { snapshot ->
            if (!gameBoostStore.isSameBoot(snapshot)) gameBoostStore.clear()
        }

        // --- Battery monitor (existing behaviour) ---
        val batteryPrefs = context.getSharedPreferences(
            BatteryMonitorService.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        val batteryEnabled = batteryPrefs.getBoolean(BatteryMonitorService.PREF_NOTIFICATION_ENABLED, false)
        if (batteryEnabled) {
            val batteryIntent = Intent(context, BatteryMonitorService::class.java).apply {
                action = BatteryMonitorService.ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(batteryIntent)
            } else {
                context.startService(batteryIntent)
            }
        }

        // --- Per-app auto boost watcher ---
        if (GameBoostAutoBoost.isEnabled(context)) GameBoostService.start(context)

        // --- Boot settings (new) ---
        if (BootSettingsManager.hasAnyEnabled(context)) {
            val bootIntent = Intent(context, BootApplyService::class.java).apply {
                action = BootApplyService.ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(bootIntent)
            } else {
                context.startService(bootIntent)
            }
        }
    }
}
