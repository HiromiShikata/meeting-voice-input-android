package com.hiromishikata.meetingvoiceinput.adapter.storage

import android.content.Context
import com.hiromishikata.meetingvoiceinput.domain.LastOsScreen

class SetupGuidancePreferences(context: Context) {
    private val preferences = context.getSharedPreferences("setup-guidance", Context.MODE_PRIVATE)

    var lastOsScreen: LastOsScreen
        get() = preferences.getString("lastOsScreen", null)?.let { storedValue ->
            runCatching { LastOsScreen.valueOf(storedValue) }.getOrDefault(LastOsScreen.NONE)
        } ?: LastOsScreen.NONE
        set(value) {
            preferences.edit().putString("lastOsScreen", value.name).apply()
        }
}
