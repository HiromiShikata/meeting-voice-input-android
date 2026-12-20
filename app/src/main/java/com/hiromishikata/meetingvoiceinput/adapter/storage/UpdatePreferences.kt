package com.hiromishikata.meetingvoiceinput.adapter.storage

import android.content.Context
import com.hiromishikata.meetingvoiceinput.domain.DailyUpdateSchedule

class UpdatePreferences(context: Context) {
    private val preferences = context.getSharedPreferences("update", Context.MODE_PRIVATE)
    var updateToken: String get() = preferences.getString("updateToken", "") ?: ""; set(value) { preferences.edit().putString("updateToken", value).apply() }
    var updateCheckTimeUtc: String get() = preferences.getString("updateCheckTimeUtc", DailyUpdateSchedule.DEFAULT_CHECK_TIME_UTC) ?: DailyUpdateSchedule.DEFAULT_CHECK_TIME_UTC; set(value) { preferences.edit().putString("updateCheckTimeUtc", value).apply() }
    var scheduledUpdateCheckTimeUtc: String get() = preferences.getString("scheduledUpdateCheckTimeUtc", "") ?: ""; set(value) { preferences.edit().putString("scheduledUpdateCheckTimeUtc", value).apply() }
}
