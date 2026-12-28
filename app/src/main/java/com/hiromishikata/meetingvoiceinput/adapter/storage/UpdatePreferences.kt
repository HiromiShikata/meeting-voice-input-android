package com.hiromishikata.meetingvoiceinput.adapter.storage

import android.content.Context
import com.hiromishikata.meetingvoiceinput.domain.DailyUpdateSchedule

class UpdatePreferences(context: Context) {
    private val preferences = context.getSharedPreferences("update", Context.MODE_PRIVATE)
    var updateToken: String get() = preferences.getString("updateToken", "") ?: ""; set(value) { preferences.edit().putString("updateToken", value).apply() }
    var updateCheckTimeUtc: String get() = preferences.getString("updateCheckTimeUtc", DailyUpdateSchedule.DEFAULT_CHECK_TIME_UTC) ?: DailyUpdateSchedule.DEFAULT_CHECK_TIME_UTC; set(value) { preferences.edit().putString("updateCheckTimeUtc", value).apply() }
    var scheduledUpdateCheckTimeUtc: String get() = preferences.getString("scheduledUpdateCheckTimeUtc", "") ?: ""; set(value) { preferences.edit().putString("scheduledUpdateCheckTimeUtc", value).apply() }
    var lastUpdateCheckMillis: Long get() = preferences.getLong("lastUpdateCheckMillis", 0L); set(value) { preferences.edit().putLong("lastUpdateCheckMillis", value).apply() }
    var lastUpdateCheckResult: String get() = preferences.getString("lastUpdateCheckResult", "") ?: ""; set(value) { preferences.edit().putString("lastUpdateCheckResult", value).apply() }
}
