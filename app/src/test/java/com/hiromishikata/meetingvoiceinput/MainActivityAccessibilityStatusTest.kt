package com.hiromishikata.meetingvoiceinput

import android.content.Context
import android.Manifest
import android.app.Application
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [SpeechRecognizerStatusShadow::class])
class MainActivityAccessibilityStatusTest {
    @Before
    fun initializeWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun showsTheExactAccessibilityServiceStatusAndRefreshesWhenTheScreenResumes() {
        val application = ApplicationProvider.getApplicationContext<Context>()
        SpeechRecognizerStatusShadow.recognitionAvailable = true
        shadowOf(application.applicationContext as Application).grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(application.packageManager).setCanRequestPackageInstalls(true)
        val serviceComponent = "${application.packageName}/com.hiromishikata.meetingvoiceinput.adapter.accessibility.DictationAccessibilityService"
        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        val activity = controller.get()

        assertAccessibilityStep(activity)

        Settings.Secure.putString(
            application.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            serviceComponent,
        )
        controller.resume()

        assertEquals("Try voice input", visibleTextView(activity, "Try voice input").text.toString())
    }

    @Test
    fun enablesOnlyTheExactAccessibilityServiceComponent() {
        val application = ApplicationProvider.getApplicationContext<Context>()
        SpeechRecognizerStatusShadow.recognitionAvailable = true
        shadowOf(application.applicationContext as Application).grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(application.packageManager).setCanRequestPackageInstalls(true)
        val serviceComponent = "${application.packageName}/com.hiromishikata.meetingvoiceinput.adapter.accessibility.DictationAccessibilityService"
        val cases = arrayOf(
            "" to false,
            "${application.packageName}.other/com.example.OtherService" to false,
            "com.example.${application.packageName}/com.example.OtherService" to false,
            serviceComponent to true,
            "com.example.Other/other:$serviceComponent:com.example.Another/another" to true,
        )

        cases.forEach { (enabledServices, expectedEnabled) ->
            Settings.Secure.putString(
                application.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                enabledServices,
            )
            val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()

            if (expectedEnabled) {
                assertEquals("Try voice input", visibleTextView(activity, "Try voice input").text.toString())
            } else {
                assertAccessibilityStep(activity)
            }
        }
    }

    private fun assertAccessibilityStep(activity: MainActivity) {
        assertEquals("On the next screen, tap", visibleTextView(activity, "On the next screen, tap").text.toString())
        assertEquals("Meeting Voice Input", visibleTextView(activity, "Meeting Voice Input").text.toString())
        assertEquals("Open accessibility settings", visibleTextView(activity, "Open accessibility settings").text.toString())
        assertTrue(findViews(activity.window.decorView).any { it.visibility == View.VISIBLE && it.tag == "osTarget" })
    }

    private fun visibleTextView(activity: MainActivity, text: String): TextView =
        findViews(activity.window.decorView).filterIsInstance<TextView>().first {
            it.visibility == View.VISIBLE && it.text.toString() == text
        }

    private fun findViews(view: View): List<View> = listOf(view) + if (view is ViewGroup) {
        (0 until view.childCount).flatMap { findViews(view.getChildAt(it)) }
    } else {
        emptyList()
    }
}
