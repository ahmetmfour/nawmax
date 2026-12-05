package com.ahmetm4.hyperislandpro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = context.getSharedPreferences("island_settings", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("start_on_boot", false) || !Settings.canDrawOverlays(context)) return
        val service = Intent(context, IslandOverlayService::class.java)
        if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(service) else context.startService(service)
    }
}
