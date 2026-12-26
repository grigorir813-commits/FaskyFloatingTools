package com.fasky.floating

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = context.getSharedPreferences("fasky", Context.MODE_PRIVATE)
            if (prefs.getBoolean("auto_start", false) && Settings.canDrawOverlays(context)) {
                val service = Intent(context, FloatingService::class.java)
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(service) else context.startService(service)
            }
        }
    }
}
