package com.example.tiltalarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        // 鳴動サービスを起動
        ContextCompat.startForegroundService(
            context,
            Intent(context, AlarmService::class.java).setAction(AlarmService.ACTION_START)
        )
        // 繰り返し設定なら次回分を予約、単発ならオフにする
        val prefs = AlarmPrefs(context)
        if (prefs.enabled && prefs.repeatDaily) {
            AlarmScheduler.schedule(context, prefs)
        } else {
            prefs.enabled = false
        }
    }
}
