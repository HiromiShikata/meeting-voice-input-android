package com.hiromishikata.meetingvoiceinput

import android.content.Context
import android.speech.SpeechRecognizer
import android.view.View
import android.view.ViewGroup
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

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [SpeechRecognizerStatusShadow::class])
class MainActivitySpeechRecognizerStatusTest {
    @Before
    fun initializeWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Context>())
    }

    @Test
    fun rendersTheSpeechRecognizerAvailabilityStatus() {
        val cases = arrayOf(
            true to "Speech recognizer: Available",
            false to "Speech recognizer: Not available",
        )

        cases.forEach { (recognitionAvailable, expectedStatus) ->
            SpeechRecognizerStatusShadow.recognitionAvailable = recognitionAvailable
            val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
            val status = findSpeechRecognizerStatus(activity.window.decorView).text.toString()

            assertEquals(expectedStatus, status)
            assertFalse(status.contains("Japanese"))
            assertFalse(status.contains("Supported"))
        }
    }

    private fun findSpeechRecognizerStatus(view: View): TextView {
        if (view is TextView && (view.text.startsWith("Japanese recognition:") || view.text.startsWith("Speech recognizer:"))) {
            return view
        }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                return try {
                    findSpeechRecognizerStatus(view.getChildAt(index))
                } catch (_: IllegalStateException) {
                    continue
                }
            }
        }
        error("no speech recognizer status text")
    }
}

@Implements(SpeechRecognizer::class)
class SpeechRecognizerStatusShadow {
    companion object {
        var recognitionAvailable = false

        @Implementation
        @JvmStatic
        fun isRecognitionAvailable(context: Context): Boolean = recognitionAvailable
    }
}
