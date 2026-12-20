package com.hiromishikata.meetingvoiceinput.adapter.update

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class InstallFailureNotificationTest {
    @Before
    fun grantNotificationPermission() {
        shadowOf(ApplicationProvider.getApplicationContext<Context>().applicationContext as android.app.Application)
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun failureNotificationCarriesTheRetryBroadcastIntent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        InstallFailureNotifier.show(context)

        val notification = shadowOf(context.getSystemService(NotificationManager::class.java)).getNotification(3)
        assertNotNull(notification)
        assertEquals("updates", notification.channelId)
        assertEquals(
            "Unable to install update",
            notification.extras.getString(Notification.EXTRA_TITLE),
        )
        val pendingIntent = notification.contentIntent
        assertNotNull(pendingIntent)
        assertEquals(
            "com.hiromishikata.meetingvoiceinput.adapter.update.UpdateRetryReceiver",
            shadowOf(pendingIntent).savedIntent.component?.className,
        )
    }

    @Test
    fun installerFailureShowsTheSameNotificationButSuccessDoesNot() {
        val context = Robolectric.buildActivity(com.hiromishikata.meetingvoiceinput.MainActivity::class.java).get()
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.cancelAll()
        val receiver = InstallResultReceiver()
        val failure = Intent()
            .putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
            .putExtra(PackageInstaller.EXTRA_STATUS_MESSAGE, "disk full")
        receiver.onReceive(context, failure)
        assertNotNull(shadowOf(notificationManager).getNotification(3))

        notificationManager.cancelAll()
        receiver.onReceive(context, Intent().putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_SUCCESS))
        assertNull(shadowOf(notificationManager).getNotification(3))
    }

    @Test
    fun installerFailureNotificationIncludesTheFailureReason() {
        val context = Robolectric.buildActivity(com.hiromishikata.meetingvoiceinput.MainActivity::class.java).get()
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.cancelAll()
        val receiver = InstallResultReceiver()
        val failure = Intent()
            .putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
            .putExtra(PackageInstaller.EXTRA_STATUS_MESSAGE, "insufficient storage")

        receiver.onReceive(context, failure)

        val notification = shadowOf(notificationManager).getNotification(3)
        assertNotNull(notification)
        val contentText = notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        assertTrue(contentText.contains("insufficient storage"))
    }
}
