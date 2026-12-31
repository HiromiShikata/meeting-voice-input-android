package com.hiromishikata.meetingvoiceinput

import android.content.Context
import android.Manifest
import android.app.Application
import android.util.Log
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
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
import org.robolectric.shadows.ShadowLog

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
            true to ("Try voice input" to "Speak"),
            false to ("Speech recognition is unavailable" to "Check again"),
        )

        cases.forEach { (recognitionAvailable, expected) ->
            SpeechRecognizerStatusShadow.recognitionAvailable = recognitionAvailable
            val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
            val title = findText(activity.window.decorView, expected.first)
            val button = findText(activity.window.decorView, expected.second)

            assertEquals(expected.first, title.text.toString())
            assertEquals(expected.second, button.text.toString())
        }
    }

    @Test
    fun showsSpeechErrorMessagesForKnownAndUnknownErrors() {
        val cases = arrayOf(
            SpeechRecognizer.ERROR_NO_MATCH to "No speech was heard. Tap Speak and say one sentence.",
            SpeechRecognizer.ERROR_NETWORK to "Speech recognition needs an internet connection. Check it, then tap Speak.",
            999 to "Speech recognition failed. Tap Speak to try again.",
        )
        SpeechRecognizerStatusShadow.recognitionAvailable = true
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()

        cases.forEach { (errorCode, expectedMessage) ->
            activity.showSpeechError(errorCode)
            assertEquals(expectedMessage, findText(activity.window.decorView, expectedMessage).text.toString())
        }
    }

    @Test
    fun recognitionListenerShowsAndLogsSpeechErrors() {
        SpeechRecognizerStatusShadow.recognitionAvailable = true
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        ShadowLog.clear()

        findText(activity.window.decorView, "Speak").performClick()
        val listener = SpeechRecognizerStatusShadow.recognitionListener
        assertNotNull(listener)

        listener!!.onError(SpeechRecognizer.ERROR_NO_MATCH)

        val expectedMessage = "No speech was heard. Tap Speak and say one sentence."
        assertEquals(expectedMessage, findText(activity.window.decorView, expectedMessage).text.toString())
        assertTrue(
            ShadowLog.getLogsForTag("MainActivity").any {
                it.type == Log.ERROR && it.msg.contains(SpeechRecognizer.ERROR_NO_MATCH.toString())
            },
        )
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
        var recognitionListener: RecognitionListener? = null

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
        recognitionListener = listener
    }

    @Implementation
    fun startListening(intent: android.content.Intent) = Unit
}
