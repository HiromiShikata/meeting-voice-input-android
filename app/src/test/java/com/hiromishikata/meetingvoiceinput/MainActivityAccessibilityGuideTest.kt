package com.hiromishikata.meetingvoiceinput

import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MainActivityAccessibilityGuideTest {
    @Before
    fun initializeWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun showsAccessibilityGuidanceInAndroidSixteenOrder() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val views = findViews(activity.window.decorView)
                val guidance = views.filterIsInstance<TextView>().first { it.text.startsWith("The accessibility service is off.") }
                assertEquals(
                    "The accessibility service is off. Turn it on:\n" +
                        "1. Tap Open accessibility settings and tap Meeting Voice Input under Downloaded apps. If App was denied access appears, tap Close. If it does not appear, turn on Use Meeting Voice Input, tap Allow, and you are done.\n" +
                        "2. Tap Open app info, tap the menu at the top right, choose Allow restricted settings, and confirm with your fingerprint or PIN.\n" +
                        "3. Tap Open accessibility settings, tap Meeting Voice Input, turn on Use Meeting Voice Input, and tap Allow.",
                    guidance.text.toString(),
                )
                val buttons = views.filterIsInstance<Button>()
                val accessibilityIndex = buttons.indexOfFirst { it.text.toString() == "Open accessibility settings" }
                val appInfoIndex = buttons.indexOfFirst { it.text.toString() == "Open app info" }
                assertTrue(accessibilityIndex >= 0)
                assertTrue(appInfoIndex >= 0)
                assertTrue(accessibilityIndex < appInfoIndex)
            }
        }
    }

    private fun findViews(view: View): List<View> = listOf(view) + if (view is android.view.ViewGroup) {
        (0 until view.childCount).flatMap { findViews(view.getChildAt(it)) }
    } else {
        emptyList()
    }
}
