package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class RecordingFailureNotifierTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun resetNotificationsAndPermission() {
        context.getSystemService(NotificationManager::class.java).cancelAll()
        shadowOf(context.applicationContext as Application)
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun showPostsRecordingFailureNotificationWhenPermissionIsGranted() {
        showNotifier(context)

        val notification = shadowOf(context.getSystemService(NotificationManager::class.java))
            .getNotification(4)
        assertNotNull(notification)
        assertEquals("recording", notification.channelId)
        assertEquals(
            "Unable to record audio",
            notification.extras.getString(Notification.EXTRA_TITLE),
        )
    }

    @Test
    fun showDoesNotPostRecordingFailureNotificationWhenPermissionIsNotGranted() {
        shadowOf(context.applicationContext as Application)
            .denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        showNotifier(context)

        assertNull(
            shadowOf(context.getSystemService(NotificationManager::class.java)).getNotification(4),
        )
    }

    private fun showNotifier(context: Context) {
        val notifierClass = Class.forName(
            "com.hiromishikata.meetingvoiceinput.adapter.accessibility.RecordingFailureNotifier",
        )
        val notifier = notifierClass.getField("INSTANCE").get(null)
        notifierClass.getMethod("show", Context::class.java).invoke(notifier, context)
    }
}
