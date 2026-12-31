package com.hiromishikata.meetingvoiceinput.adapter.update

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.hiromishikata.meetingvoiceinput.adapter.storage.UpdatePreferences
import com.hiromishikata.meetingvoiceinput.SettingsActivity
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNotificationManager

@RunWith(RobolectricTestRunner::class)
class UpdateCheckWorkerResultTest {
    private val server = MockWebServer()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val defaultReleasesUrl = UpdateCheckWorker.releasesUrlProvider

    @Before
    fun startServer() {
        server.start()
        UpdateCheckWorker.releasesUrlProvider = { server.url("/releases").toString() }
    }

    @After
    fun stopServer() {
        UpdateCheckWorker.releasesUrlProvider = defaultReleasesUrl
        server.shutdown()
    }

    @Test
    fun recordsTheOutcomeOfEachImmediateUpdateCheck() {
        val cases = listOf(
            UpdateCheckCase(
                token = "",
                response = MockResponse().setResponseCode(200).setBody(releasesWithVersionCode(installedVersionCode())),
                expectedResult = "Up to date. Latest release: v${installedVersionCode()}.",
            ),
            UpdateCheckCase(
                token = "stored-token",
                response = MockResponse().setResponseCode(401),
                expectedResult = "Failed: GitHub rejected the update token.",
            ),
            UpdateCheckCase(
                token = "",
                response = MockResponse().setResponseCode(200).setBody("not json"),
                expectedResult = "Failed: GitHub returned an invalid release response.",
            ),
            UpdateCheckCase(
                token = "",
                response = MockResponse().setResponseCode(429),
                expectedResult = "Failed: GitHub rate limited the check (HTTP 429). Retrying.",
            ),
        )
        cases.forEach { case ->
            UpdatePreferences(context).updateToken = case.token
            server.enqueue(case.response)
            val worker = TestListenableWorkerBuilder<UpdateCheckWorker>(context)
                .setInputData(workDataOf("immediate" to true))
                .build()
            runBlocking { worker.doWork() }
            assertEquals(case.expectedResult, UpdatePreferences(context).lastUpdateCheckResult)
        }
    }

    @Test
    fun tokenProblemNotificationOpensSettingsActivity() {
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        ShadowNotificationManager.reset()
        shadowOf(notificationManager).setNotificationsEnabled(true)
        shadowOf(context.applicationContext as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        UpdatePreferences(context).updateToken = "stored-token"
        server.enqueue(MockResponse().setResponseCode(401))

        val worker = TestListenableWorkerBuilder<UpdateCheckWorker>(context)
            .setInputData(workDataOf("immediate" to true))
            .build()
        runBlocking { worker.doWork() }

        val notification = shadowOf(notificationManager).allNotifications.single()
        val contentIntent = notification.contentIntent
        assertNotNull(contentIntent)
        assertEquals(
            SettingsActivity::class.java.name,
            shadowOf(contentIntent).savedIntent.component?.className,
        )
    }

    @Test
    fun recordsTheOutcomeOfEachDownloadRetryAndFailureBranch() {
        val newerVersionCode = installedVersionCode() + 1
        val downloadResponses = listOf(
            MockResponse().setResponseCode(200).setBody(releasesWithApkUrl(newerVersionCode, server.url("/apk").toString())),
            MockResponse().setResponseCode(200).setBody("apk-bytes"),
        )
        val cases = listOf(
            UpdateCheckOutcomeCase(
                token = "",
                isImmediate = false,
                runAttemptCount = 0,
                notificationsAllowed = true,
                responses = downloadResponses,
                expectedResult = "Downloaded v$newerVersionCode; update notification posted.",
            ),
            UpdateCheckOutcomeCase(
                token = "",
                isImmediate = false,
                runAttemptCount = 0,
                notificationsAllowed = false,
                responses = downloadResponses,
                expectedResult = "Downloaded v$newerVersionCode; not notified because notifications are not allowed.",
            ),
            UpdateCheckOutcomeCase(
                token = "",
                isImmediate = true,
                runAttemptCount = 0,
                notificationsAllowed = true,
                responses = listOf(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START)),
                expectedResult = "Network error; retrying.",
            ),
            UpdateCheckOutcomeCase(
                token = "",
                isImmediate = true,
                runAttemptCount = 3,
                notificationsAllowed = true,
                responses = listOf(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START)),
                expectedResult = "Failed: network error (unexpected end of stream on ${server.url("/")}...).",
            ),
            UpdateCheckOutcomeCase(
                token = "",
                isImmediate = true,
                runAttemptCount = 3,
                notificationsAllowed = true,
                responses = listOf(MockResponse().setResponseCode(429)),
                expectedResult = "Failed: GitHub rate limited the check (HTTP 429).",
            ),
            UpdateCheckOutcomeCase(
                token = "",
                isImmediate = false,
                runAttemptCount = 0,
                notificationsAllowed = true,
                responses = listOf(MockResponse().setResponseCode(500)),
                expectedResult = "Failed: GitHub release request failed: 500.",
            ),
        )
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        cases.forEach { case ->
            UpdatePreferences(context).lastUpdateCheckResult = ""
            UpdatePreferences(context).updateToken = case.token
            shadowOf(notificationManager).setNotificationsEnabled(case.notificationsAllowed)
            shadowOf(context.applicationContext as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
            case.responses.forEach(server::enqueue)
            val worker = TestListenableWorkerBuilder<UpdateCheckWorker>(context)
                .setInputData(workDataOf("immediate" to case.isImmediate))
                .setRunAttemptCount(case.runAttemptCount)
                .build()
            runBlocking { worker.doWork() }
            assertEquals(case.expectedResult, UpdatePreferences(context).lastUpdateCheckResult)
        }
    }

    private fun installedVersionCode(): Long = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode

    private fun releasesWithApkUrl(versionCode: Long, apkUrl: String): String =
        """[{"tag_name":"v$versionCode","body":"notes","draft":false,"prerelease":false,"assets":[{"name":"meeting-voice-input-$versionCode.apk","url":"$apkUrl"}]}]"""

    private fun releasesWithVersionCode(versionCode: Long): String =
        """[{"tag_name":"v$versionCode","body":"notes","draft":false,"prerelease":false,"assets":[{"name":"meeting-voice-input-$versionCode.apk","url":"https://example.invalid/meeting-voice-input-$versionCode.apk"}]}]"""

    private data class UpdateCheckCase(val token: String, val response: MockResponse, val expectedResult: String)

    private data class UpdateCheckOutcomeCase(
        val token: String,
        val isImmediate: Boolean,
        val runAttemptCount: Int,
        val notificationsAllowed: Boolean,
        val responses: List<MockResponse>,
        val expectedResult: String,
    )
}
