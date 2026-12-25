package com.example.tiltalarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 端末再起動後にアラームを再登録する */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = AlarmPrefs(context)
        if (prefs.enabled) AlarmScheduler.schedule(context, prefs)
    }
}
