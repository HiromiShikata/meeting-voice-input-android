package com.hiromishikata.meetingvoiceinput

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.view.WindowInsetsControllerCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SetupLinkActivityStatusBarTest {
    @Before
    fun initializeWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Context>())
    }

    @Test
    fun configuresLightStatusBarsForAcceptedAndRejectedLinks() {
        data class Case(
            val name: String,
            val dataUri: String,
        )

        val cases = arrayOf(
            Case("accepted link", "meetingvoiceinput://setup?updateCheckTimeUtc=12%3A30"),
            Case("rejected link", "https://example.com/setup?updateCheckTimeUtc=12%3A30"),
        )

        cases.forEach { case ->
            val intent = Intent(ApplicationProvider.getApplicationContext(), SetupLinkActivity::class.java)
                .setData(Uri.parse(case.dataUri))

            ActivityScenario.launch<SetupLinkActivity>(intent).use { scenario ->
                scenario.onActivity { activity ->
                    assertTrue(
                        "${case.name}: status bar icons are not light-mode",
                        WindowInsetsControllerCompat(activity.window, activity.window.decorView)
                            .isAppearanceLightStatusBars,
                    )
                }
            }
        }
    }
}
