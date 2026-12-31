package com.hiromishikata.meetingvoiceinput

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.hiromishikata.meetingvoiceinput.MainActivity
import com.hiromishikata.meetingvoiceinput.adapter.storage.SetupGuidancePreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class UpdateInstalledReceiverTest {
    private lateinit var context: Context
    private lateinit var notificationManager: NotificationManager

    @Before
    fun resetState() {
        context = ApplicationProvider.getApplicationContext()
        notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.cancelAll()
        shadowOf(context.applicationContext as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(context.applicationContext as Application).denyPermissions(Manifest.permission.RECORD_AUDIO)
        shadowOf(context.packageManager).setCanRequestPackageInstalls(false)
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "")
        SetupGuidancePreferences(context).speechTestPassed = false
    }

    @Test
    fun declaresPackageReplacementReceiver() {
        val receivers = context.packageManager.queryBroadcastReceivers(
            Intent(Intent.ACTION_MY_PACKAGE_REPLACED).setPackage(context.packageName),
            0,
        )

        val receiver = receivers.single { it.activityInfo.name == "com.hiromishikata.meetingvoiceinput.adapter.update.UpdateInstalledReceiver" }
        assertEquals(false, receiver.activityInfo.exported)
    }

    @Test
    fun postsSetupNotificationWhenEachSetupRequirementIsMissing() {
        val missingRequirements = arrayOf<() -> Unit>(
            { shadowOf(context.applicationContext as Application).denyPermissions(Manifest.permission.RECORD_AUDIO) },
            { shadowOf(context.packageManager).setCanRequestPackageInstalls(false) },
            { Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "") },
            { SetupGuidancePreferences(context).speechTestPassed = false },
        )

        missingRequirements.forEach { makeRequirementMissing ->
            setCompleteSetup()
            makeRequirementMissing()
            receiver().onReceive(context, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))

            val notification = shadowOf(notificationManager).getNotification(3)
            assertNotNull(notification)
            assertEquals("setup", notification!!.channelId)
            assertEquals("Setup", notificationManager.getNotificationChannel("setup")!!.name)
            assertEquals(
                NotificationManager.IMPORTANCE_HIGH,
                notificationManager.getNotificationChannel("setup")!!.importance,
            )
            assertEquals("Update installed", notification.extras.getString(Notification.EXTRA_TITLE))
            assertEquals("Tap to finish setting up voice input.", notification.extras.getString(Notification.EXTRA_TEXT))
            assertEquals(true, notification.flags and Notification.FLAG_AUTO_CANCEL != 0)
            assertEquals(MainActivity::class.java.name, shadowOf(notification.contentIntent).savedIntent.component!!.className)
            notificationManager.cancelAll()
        }
    }

    @Test
    fun postsNothingWithoutNotificationPermission() {
        shadowOf(context.applicationContext as Application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        receiver().onReceive(context, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))

        assertNull(shadowOf(notificationManager).getNotification(3))
    }

    @Test
    fun postsNothingForOtherActions() {
        receiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))

        assertNull(shadowOf(notificationManager).getNotification(3))
    }

    @Test
    fun postsNothingWhenSetupIsCompleteAndSpeechTestPassed() {
        setCompleteSetup()

        receiver().onReceive(context, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))

        assertNull(shadowOf(notificationManager).getNotification(3))
    }

    private fun receiver(): BroadcastReceiver = Class.forName(
        "com.hiromishikata.meetingvoiceinput.adapter.update.UpdateInstalledReceiver",
    ).getDeclaredConstructor().newInstance() as BroadcastReceiver

    private fun setCompleteSetup() {
        shadowOf(context.applicationContext as Application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, serviceComponent())
        SetupGuidancePreferences(context).speechTestPassed = true
    }

    private fun serviceComponent() = "${context.packageName}/com.hiromishikata.meetingvoiceinput.adapter.accessibility.DictationAccessibilityService"
}
