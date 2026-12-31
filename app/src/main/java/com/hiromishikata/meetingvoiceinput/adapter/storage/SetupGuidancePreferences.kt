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

    var microphoneDeniedPermanently: Boolean
        get() = preferences.getBoolean("microphoneDeniedPermanently", false)
        set(value) {
            preferences.edit().putBoolean("microphoneDeniedPermanently", value).apply()
        }

    var notificationsDeniedPermanently: Boolean
        get() = preferences.getBoolean("notificationsDeniedPermanently", false)
        set(value) {
            preferences.edit().putBoolean("notificationsDeniedPermanently", value).apply()
        }

    var speechTestPassed: Boolean
        get() = preferences.getBoolean("speechTestPassed", false)
        set(value) {
            preferences.edit().putBoolean("speechTestPassed", value).apply()
            if (!value) speechTestText = ""
        }

    var awaitingAccessibilityEnable: Boolean
        get() = preferences.getBoolean("awaitingAccessibilityEnable", false)
        set(value) {
            preferences.edit().putBoolean("awaitingAccessibilityEnable", value).apply()
        }

    var speechTestText: String
        get() = preferences.getString("speechTestText", "").orEmpty()
        set(value) {
            preferences.edit().putString("speechTestText", value).apply()
        }
}
