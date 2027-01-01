package com.hiromishikata.meetingvoiceinput

import android.Manifest
import android.app.Application
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.hiromishikata.meetingvoiceinput.adapter.storage.SetupGuidancePreferences
import com.hiromishikata.meetingvoiceinput.domain.LastOsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [SpeechRecognizerStatusShadow::class])
class MainActivityAccessibilityGuideTest {
    @Before
    fun initializeWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext())
        SetupGuidancePreferences(ApplicationProvider.getApplicationContext()).apply {
            lastOsScreen = LastOsScreen.NONE
            microphoneDeniedPermanently = false
            notificationsDeniedPermanently = false
            speechTestPassed = false
        }
    }

    @Test
    fun showsAccessibilityGuidanceInAndroidSixteenOrder() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        SpeechRecognizerStatusShadow.recognitionAvailable = true
        shadowOf(application).grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(application.packageManager).setCanRequestPackageInstalls(true)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val views = findViews(activity.window.decorView)
                assertTrue(views.filterIsInstance<TextView>().any { it.text.toString() == "On the next screen, tap" })
                assertEquals(1, views.filterIsInstance<Button>().size)
                assertEquals("Open accessibility settings", views.filterIsInstance<Button>().single().text.toString())
            }
        }
    }

    private fun findViews(view: View): List<View> = listOf(view) + if (view is android.view.ViewGroup) {
        (0 until view.childCount).flatMap { findViews(view.getChildAt(it)) }
    } else {
        emptyList()
    }
}
