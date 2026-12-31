package com.hiromishikata.meetingvoiceinput

import android.content.Context
import android.Manifest
import android.app.Application
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadow.api.Shadow

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [SpeechRecognizerStatusShadow::class])
class MainActivitySpeechRecognizerStatusTest {
    @Before
    fun initializeWorkManager() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        shadowOf(context.applicationContext as Application).grantPermissions(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        Settings.Secure.putString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            "${context.packageName}/com.hiromishikata.meetingvoiceinput.adapter.accessibility.DictationAccessibilityService",
        )
    }

    @Test
    fun rendersTheNextStepForSpeechRecognizerAvailability() {
        val cases = arrayOf(
            true to ("Try voice input" to null),
            false to ("Speech recognition is unavailable" to "Check again"),
        )

        cases.forEach { (recognitionAvailable, expected) ->
            SpeechRecognizerStatusShadow.recognitionAvailable = recognitionAvailable
            val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
            val title = findText(activity.window.decorView, expected.first)
            val button = expected.second?.let { findText(activity.window.decorView, it) }

            assertEquals(expected.first, title.text.toString())
            if (expected.second == null) {
                assertEquals(View.GONE, findButton(activity.window.decorView).visibility)
            } else {
                assertEquals(expected.second, button!!.text.toString())
            }
        }
    }

    private fun findButton(view: View): Button {
        if (view is Button) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                try { return findButton(view.getChildAt(index)) } catch (_: IllegalStateException) { }
            }
        }
        error("no button")
    }

    private fun findText(view: View, text: String): TextView {
        if (view is TextView && view.text.toString() == text) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                try { return findText(view.getChildAt(index), text) } catch (_: IllegalStateException) { }
            }
        }
        error("no text: $text")
    }
}

@Implements(SpeechRecognizer::class)
class SpeechRecognizerStatusShadow {
    companion object {
        var recognitionAvailable = false
        @Implementation
        @JvmStatic
        fun isRecognitionAvailable(context: Context): Boolean = recognitionAvailable

        @Implementation
        @JvmStatic
        fun createSpeechRecognizer(context: Context): SpeechRecognizer =
            Shadow.newInstanceOf(SpeechRecognizer::class.java)
    }

    @Implementation
    fun setRecognitionListener(listener: RecognitionListener?) {
    }

    @Implementation
    fun startListening(intent: android.content.Intent) = Unit
}
