package com.lily.timecard.data

import android.content.Context

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("tc_settings", Context.MODE_PRIVATE)

    var adminPin: String
        get() = prefs.getString("admin_pin", "0000") ?: "0000"
        set(value) = prefs.edit().putString("admin_pin", value).apply()
}
