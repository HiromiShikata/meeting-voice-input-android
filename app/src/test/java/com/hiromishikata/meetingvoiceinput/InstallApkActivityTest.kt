package com.hiromishikata.meetingvoiceinput

import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class InstallApkActivityTest {
    @Test
    fun opensUnknownSourcesSettingsWhenInstallPermissionIsMissing() {
        val activity = Robolectric.buildActivity(InstallApkActivity::class.java).setup().get()

        val startedActivity = shadowOf(activity).nextStartedActivity
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, startedActivity.action)
        assertEquals(
            "package:${activity.packageName}",
            startedActivity.dataString,
        )
    }
}
