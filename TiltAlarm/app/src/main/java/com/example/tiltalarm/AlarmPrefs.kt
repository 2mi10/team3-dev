package com.example.tiltalarm

import android.content.Context

class AlarmPrefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("alarm_prefs", Context.MODE_PRIVATE)

    var hour: Int
        get() = sp.getInt("hour", 7)
        set(v) = sp.edit().putInt("hour", v).apply()

    var minute: Int
        get() = sp.getInt("minute", 0)
        set(v) = sp.edit().putInt("minute", v).apply()

    var enabled: Boolean
        get() = sp.getBoolean("enabled", false)
        set(v) = sp.edit().putBoolean("enabled", v).apply()

    var repeatDaily: Boolean
        get() = sp.getBoolean("repeat", true)
        set(v) = sp.edit().putBoolean("repeat", v).apply()

    var difficulty: String
        get() = sp.getString("difficulty", Difficulty.NORMAL.name) ?: Difficulty.NORMAL.name
        set(v) = sp.edit().putString("difficulty", v).apply()
}
