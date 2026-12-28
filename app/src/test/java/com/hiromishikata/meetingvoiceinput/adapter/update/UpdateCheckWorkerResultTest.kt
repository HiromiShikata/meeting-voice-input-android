package com.hiromishikata.meetingvoiceinput.adapter.update

import android.content.Context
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

    private fun installedVersionCode(): Long = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode

    private fun releasesWithVersionCode(versionCode: Long): String =
        """[{"tag_name":"v$versionCode","body":"notes","draft":false,"prerelease":false,"assets":[{"name":"meeting-voice-input-$versionCode.apk","url":"https://example.invalid/meeting-voice-input-$versionCode.apk"}]}]"""

    private data class UpdateCheckCase(val token: String, val response: MockResponse, val expectedResult: String)
}
