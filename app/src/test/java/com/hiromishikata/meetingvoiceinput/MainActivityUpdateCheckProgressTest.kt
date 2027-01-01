package com.hiromishikata.meetingvoiceinput

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkInfo
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.core.app.ActivityScenario
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.hiromishikata.meetingvoiceinput.adapter.storage.UpdatePreferences
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateCheckWorker
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkInfo
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(RobolectricTestRunner::class)
class MainActivityUpdateCheckProgressTest {
    private val server = MockWebServer()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val defaultReleasesUrl = UpdateCheckWorker.releasesUrlProvider

    @Before
    fun startServer() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        server.start()
        UpdateCheckWorker.releasesUrlProvider = { server.url("/releases").toString() }
        UpdatePreferences(context).apply {
            updateToken = ""
            lastUpdateCheckMillis = 0L
            lastUpdateCheckResult = ""
        }
    }

    @After
    fun stopServer() {
        UpdateCheckWorker.releasesUrlProvider = defaultReleasesUrl
        server.shutdown()
    }

    @Test
    fun showsThatTheCheckIsWaitingForNetwork() {
        setActiveNetwork(false)
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> clickCheck(activity) }
            waitForText(scenario, "Update check is waiting for a network connection.")
        }
    }

    @Test
    fun showsThatTheCheckIsWaitingToStartOnAnActiveNetwork() {
        setActiveNetwork(true)
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> clickCheck(activity) }
            waitForText(scenario, "Update check is waiting to start.")
        }
    }

    @Test
    fun showsRetryProgressAndRecordedRateLimitResult() {
        setActiveNetwork(true)
        server.enqueue(MockResponse().setResponseCode(403))
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> clickCheck(activity) }
            val work = waitForImmediateWork()
            val driver = WorkManagerTestInitHelper.getTestDriver(context)
            requireNotNull(driver).setAllConstraintsMet(work.id)
            waitForWork { it.state == WorkInfo.State.ENQUEUED && it.runAttemptCount == 1 }
            waitForText(scenario, "Update check did not finish. Retrying automatically.")
            scenario.onActivity { activity ->
                val lastCheck = findTextView(activity.window.decorView, "Last update check:").text.toString()
                assertTrue(lastCheck.startsWith("Last update check: 20"))
                assertTrue(lastCheck.endsWith("Result: Failed: GitHub rate limited the check (HTTP 403). Retrying."))
            }
        }
    }

    @Test
    fun showsTheFinishedResultAndLastCheck() {
        setActiveNetwork(true)
        val versionCode = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            "[{\"tag_name\":\"v$versionCode\",\"body\":\"notes\",\"draft\":false,\"prerelease\":false,\"assets\":[]}]",
        ))
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> clickCheck(activity) }
            val work = waitForImmediateWork()
            requireNotNull(WorkManagerTestInitHelper.getTestDriver(context)).setAllConstraintsMet(work.id)
            waitForWork { it.state.isFinished }
            waitForText(scenario, "Update check finished: succeeded.")
            scenario.onActivity { activity ->
                assertTrue(findTextView(activity.window.decorView, "Last update check:").text.toString().contains("Result: Up to date."))
            }
        }
    }

    private fun clickCheck(activity: SettingsActivity) {
        findViews(activity.window.decorView).filterIsInstance<Button>().first { it.text.toString() == "Check for updates now" }.performClick()
    }

    private fun setActiveNetwork(active: Boolean) {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        shadowOf(manager).setActiveNetworkInfo(
            if (active) ShadowNetworkInfo.newInstance(NetworkInfo.DetailedState.CONNECTED, 1, 0, true, true) else null,
        )
        if (active) {
            val capabilities = ShadowNetworkCapabilities.newInstance()
            shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadowOf(manager).setNetworkCapabilities(manager.activeNetwork, capabilities)
        }
    }

    private fun waitForImmediateWork(): WorkInfo {
        repeat(100) {
            shadowOf(Looper.getMainLooper()).idle()
            val work = WorkManager.getInstance(context).getWorkInfosByTag(UpdateCheckWorker::class.java.name).get()
                .filter { it.periodicityInfo == null }
                .lastOrNull()
            if (work != null && work.state == WorkInfo.State.ENQUEUED) return work
            Thread.sleep(10)
        }
        return WorkManager.getInstance(context).getWorkInfosByTag(UpdateCheckWorker::class.java.name).get().last()
    }

    private fun waitForWork(expected: (WorkInfo) -> Boolean) {
        repeat(200) {
            shadowOf(Looper.getMainLooper()).idle()
            val work = WorkManager.getInstance(context).getWorkInfosByTag(UpdateCheckWorker::class.java.name).get()
                .filter { it.periodicityInfo == null }
                .lastOrNull()
            if (work != null && expected(work)) return
            Thread.sleep(10)
        }
        assertTrue(expected(WorkManager.getInstance(context).getWorkInfosByTag(UpdateCheckWorker::class.java.name).get()
            .filter { it.periodicityInfo == null }
            .last()))
    }

    private fun waitForText(scenario: ActivityScenario<SettingsActivity>, expected: String) {
        repeat(200) {
            shadowOf(Looper.getMainLooper()).idle()
            var found = false
            scenario.onActivity { activity -> found = findViews(activity.window.decorView).filterIsInstance<TextView>().any { it.text.toString() == expected } }
            if (found) return
            Thread.sleep(10)
        }
        scenario.onActivity { activity -> assertEquals(expected, findTextView(activity.window.decorView, expected.substringBeforeLast(".") + ".").text.toString()) }
    }

    private fun findTextView(view: View, prefix: String): TextView =
        findViews(view).filterIsInstance<TextView>().first { it.text.startsWith(prefix) }

    private fun findViews(view: View): List<View> = listOf(view) + if (view is android.view.ViewGroup) {
        (0 until view.childCount).flatMap { findViews(view.getChildAt(it)) }
    } else {
        emptyList()
    }
}
