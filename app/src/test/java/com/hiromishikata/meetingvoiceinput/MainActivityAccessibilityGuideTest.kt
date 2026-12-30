package com.hiromishikata.meetingvoiceinput

import android.Manifest
import android.app.Application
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
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [SpeechRecognizerStatusShadow::class])
class MainActivityAccessibilityGuideTest {
    @Before
    fun initializeWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext())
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
                assertEquals("Turn on voice input", views.filterIsInstance<TextView>().first { it.text.toString() == "Turn on voice input" }.text.toString())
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
