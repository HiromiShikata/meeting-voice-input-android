package com.hiromishikata.meetingvoiceinput.adapter.update

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.hiromishikata.meetingvoiceinput.InstallApkActivity
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UpdateInstallIntentsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun buildsInstallActivityIntentForDownloadedApk() {
        val apkUri = Uri.parse("content://com.hiromishikata.meetingvoiceinput.fileprovider/updates/update.apk")

        val intent = UpdateInstallIntents.installActivity(context, apkUri)

        assertEquals(InstallApkActivity::class.java.name, intent.component?.className)
        assertEquals(apkUri, intent.data)
    }

    @Test
    fun unknownAppSourcesSettingsIntentUsesThePackageAndExpectedAction() {
        val packageName = "com.hiromishikata.meetingvoiceinput"

        val intent = UpdateInstallIntents.unknownAppSourcesSettingsIntent(packageName)

        assertEquals(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, intent.action)
        assertEquals(Uri.parse("package:$packageName"), intent.data)
    }
}
