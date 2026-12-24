package com.hiromishikata.meetingvoiceinput

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SetupLinkActivityInsetsTest {
    @Before
    fun initializeWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Context>())
    }

    @Test
    fun appliesSystemBarPaddingToAcceptedAndRejectedScreens() {
        data class Case(
            val name: String,
            val dataUri: String,
            val leftInset: Int,
            val topInset: Int,
            val rightInset: Int,
            val bottomInset: Int,
            val expectedLeftPadding: Int,
            val expectedTopPadding: Int,
            val expectedRightPadding: Int,
            val expectedBottomPadding: Int,
        )

        val cases = arrayOf(
            Case("accepted zero insets", "meetingvoiceinput://setup?updateCheckTimeUtc=12%3A30", 0, 0, 0, 0, 32, 32, 32, 32),
            Case("accepted standard insets", "meetingvoiceinput://setup?updateCheckTimeUtc=12%3A30", 0, 24, 0, 48, 32, 56, 32, 80),
            Case("accepted wide insets", "meetingvoiceinput://setup?updateCheckTimeUtc=12%3A30", 16, 24, 16, 80, 48, 56, 48, 112),
            Case("rejected zero insets", "https://example.com/setup?updateCheckTimeUtc=12%3A30", 0, 0, 0, 0, 32, 32, 32, 32),
            Case("rejected standard insets", "https://example.com/setup?updateCheckTimeUtc=12%3A30", 0, 24, 0, 48, 32, 56, 32, 80),
            Case("rejected wide insets", "https://example.com/setup?updateCheckTimeUtc=12%3A30", 16, 24, 16, 80, 48, 56, 48, 112),
        )

        cases.forEach { case ->
            val intent = Intent(ApplicationProvider.getApplicationContext(), SetupLinkActivity::class.java)
                .setData(Uri.parse(case.dataUri))

            ActivityScenario.launch<SetupLinkActivity>(intent).use { scenario ->
                scenario.onActivity { activity ->
                    val root = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
                    ViewCompat.dispatchApplyWindowInsets(
                        root,
                        WindowInsetsCompat.Builder()
                            .setInsets(
                                WindowInsetsCompat.Type.systemBars(),
                                Insets.of(case.leftInset, case.topInset, case.rightInset, case.bottomInset),
                            )
                            .build(),
                    )

                    assertEquals("${case.name}: left padding", case.expectedLeftPadding, root.paddingLeft)
                    assertEquals("${case.name}: top padding", case.expectedTopPadding, root.paddingTop)
                    assertEquals("${case.name}: right padding", case.expectedRightPadding, root.paddingRight)
                    assertEquals("${case.name}: bottom padding", case.expectedBottomPadding, root.paddingBottom)
                }
            }
        }
    }
}
