package com.hiromishikata.meetingvoiceinput.adapter.update

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.hiromishikata.meetingvoiceinput.adapter.storage.UpdatePreferences
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNotificationManager

@RunWith(RobolectricTestRunner::class)
class UpdateCheckWorkerInstallPermissionTest {
    private val server = MockWebServer()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val defaultReleasesUrl = UpdateCheckWorker.releasesUrlProvider

    @Before
    fun startServer() {
        clearFileProviderRoots()
        server.start()
        UpdateCheckWorker.releasesUrlProvider = { server.url("/releases").toString() }
    }

    @After
    fun stopServer() {
        UpdateCheckWorker.releasesUrlProvider = defaultReleasesUrl
        shadowOf(context.packageManager).setCanRequestPackageInstalls(false)
        clearFileProviderRoots()
        server.shutdown()
    }

    private fun clearFileProviderRoots() {
        val roots = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        (roots.get(null) as MutableMap<*, *>).clear()
    }

    @Test
    fun downloadsOnlyAndExplainsInstallPermissionWhenUnknownSourcesAreBlocked() {
        val newerVersionCode = installedVersionCode() + 1
        val cases = listOf(
            InstallPermissionCase(
                canRequestPackageInstalls = false,
                expectedNotificationCount = 1,
                expectedResult = "Downloaded v$newerVersionCode; update notification posted. Allow installs from this app to install it.",
            ),
            InstallPermissionCase(
                canRequestPackageInstalls = true,
                expectedNotificationCount = 1,
                expectedResult = "Downloaded v$newerVersionCode; update notification posted.",
            ),
        )
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        cases.forEach { case ->
            ShadowNotificationManager.reset()
            UpdatePreferences(context).lastUpdateCheckResult = ""
            shadowOf(context.packageManager).setCanRequestPackageInstalls(case.canRequestPackageInstalls)
            shadowOf(notificationManager).setNotificationsEnabled(true)
            shadowOf(context.applicationContext as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            server.enqueue(
                MockResponse().setResponseCode(200)
                    .setBody(releasesWithApkUrl(newerVersionCode, server.url("/apk").toString())),
            )
            server.enqueue(MockResponse().setResponseCode(200).setBody("apk-bytes"))
            val worker = TestListenableWorkerBuilder<UpdateCheckWorker>(context)
                .setInputData(workDataOf("immediate" to false))
                .build()

            runBlocking { worker.doWork() }

            assertEquals(case.expectedNotificationCount, shadowOf(notificationManager).allNotifications.size)
            assertEquals(case.expectedResult, UpdatePreferences(context).lastUpdateCheckResult)
        }
    }

    private fun installedVersionCode(): Long =
        context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode

    private fun releasesWithApkUrl(versionCode: Long, apkUrl: String): String =
        """[{"tag_name":"v$versionCode","body":"notes","draft":false,"prerelease":false,"assets":[{"name":"meeting-voice-input-$versionCode.apk","url":"$apkUrl"}]}]"""

    private data class InstallPermissionCase(
        val canRequestPackageInstalls: Boolean,
        val expectedNotificationCount: Int,
        val expectedResult: String,
    )
}
