package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.content.Context
import android.speech.RecognitionListener
import android.widget.TextView
import com.hiromishikata.meetingvoiceinput.domain.DictationStartMessages
import com.hiromishikata.meetingvoiceinput.domain.DictationStart
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
class DictationStartFeedbackTest {
    private val original = DictationAccessibilityService.speechSessions

    @After
    fun restore() {
        DictationAccessibilityService.speechSessions = original
    }

    @Test
    fun explainsWhyTheMicrophoneButtonDidNotStart() {
        val cases = listOf(
            Triple(true, false, DictationStart.RECOGNIZER_UNAVAILABLE),
            Triple(false, true, DictationStart.MICROPHONE_NOT_ALLOWED),
        )
        cases.forEach { (microphoneAllowed, recognizerAvailable, expected) ->
            DictationAccessibilityService.speechSessions = object : SpeechSessions {
                override fun isAvailable(context: Context) = recognizerAvailable
                override fun create(context: Context, listener: RecognitionListener): SpeechSession = error("must not start")
            }
            val service = Robolectric.setupService(DictationAccessibilityService::class.java)
            if (microphoneAllowed) shadowOf(service.application).grantPermissions(Manifest.permission.RECORD_AUDIO) else shadowOf(service.application).denyPermissions(Manifest.permission.RECORD_AUDIO)
            val buttonField = DictationAccessibilityService::class.java.getDeclaredField("button").apply { isAccessible = true }
            buttonField.set(service, TextView(service))

            val start = DictationAccessibilityService::class.java.getDeclaredMethod("startDictation")
            start.isAccessible = true
            start.invoke(service)

            val button = buttonField.get(service) as TextView
            assertEquals("button label for $expected", DictationStartMessages.buttonLabel(expected), button.text.toString())
            assertEquals("toast for $expected", DictationStartMessages.explanation(expected), ShadowToast.getTextOfLatestToast())
        }
    }
}
