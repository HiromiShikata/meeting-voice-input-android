package com.hiromishikata.meetingvoiceinput

import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class InstallApkActivityReturnTest {
    @Test
    fun finishesWhenUnknownSourcesPermissionRemainsMissingAfterReturn() {
        val controller: ActivityController<InstallApkActivity> =
            Robolectric.buildActivity(InstallApkActivity::class.java)
        val activity = controller.setup().get()

        val startedActivity = shadowOf(activity).nextStartedActivity
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, startedActivity.action)

        controller.pause().resume()

        assertTrue(activity.isFinishing)
        assertNull(shadowOf(activity).nextStartedActivity)
    }
}
