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

        assertEquals("Turn on voice input", accessibilityStatus(activity))

        Settings.Secure.putString(
            application.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            serviceComponent,
        )
        controller.resume()

        assertEquals("Try voice input", accessibilityStatus(activity))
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

            assertEquals(
                if (expectedEnabled) "Try voice input" else "Turn on voice input",
                accessibilityStatus(activity),
            )
        }
    }

    private fun accessibilityStatus(activity: MainActivity): String =
        findTextView(activity.window.decorView, "voice input").text.toString()

    private fun findTextView(view: View, prefix: String): TextView {
        if (view is TextView && view.text.toString().contains(prefix)) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                val found = findTextView(view.getChildAt(index), prefix)
                if (found.text.toString().contains(prefix)) return found
            }
        }
        return TextView(view.context)
    }
}
