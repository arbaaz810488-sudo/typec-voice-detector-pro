package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

// Service auto-start on boot
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            try {
                TypeCMonitorService.start(context.applicationContext)
            } catch (e: Exception) {
                Log.e("BootCompletedReceiver", "Failed to auto-start service: ${e.message}")
            }
        }
    }
}
