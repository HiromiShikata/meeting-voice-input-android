package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class DictationPendingPartialTest {
    private val original = DictationAccessibilityService.speechSessions
    private lateinit var listener: RecognitionListener
    private lateinit var service: DictationAccessibilityService

    @Before
    fun startDictation() {
        ShadowLog.clear()
        DictationAccessibilityService.speechSessions = object : SpeechSessions {
            override fun isAvailable(context: Context) = true
            override fun create(context: Context, recognitionListener: RecognitionListener): SpeechSession {
                listener = recognitionListener
                return object : SpeechSession {
                    override fun start(intent: Intent) {}
                    override fun finish() {}
                    override fun destroy() {}
                    override fun useListener(recognitionListener: RecognitionListener) {
                        listener = recognitionListener
                    }
                }
            }
        }
        service = Robolectric.setupService(DictationAccessibilityService::class.java)
        shadowOf(service.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        invoke("startDictation")
    }

    @After
    fun restore() {
        DictationAccessibilityService.speechSessions = original
    }

    private fun invoke(name: String) {
        val method = DictationAccessibilityService::class.java.getDeclaredMethod(name)
        method.isAccessible = true
        method.invoke(service)
    }

    private fun partial(text: String) {
        listener.onPartialResults(Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(text)) })
    }

    private fun insertionAttempts() = ShadowLog.getLogsForTag("DictationService").count { it.msg.contains("no focused editable field") }

    @Test
    fun stoppingWithAPendingPartialWaitsForTerminalResult() {
        partial("Today")
        invoke("stopDictation")
        assertEquals(0, insertionAttempts())
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(2_001))
        assertEquals(1, insertionAttempts())
    }

    @Test
    fun stoppingWithoutPendingTextInsertsNothing() {
        invoke("stopDictation")
        assertFalse(insertionAttempts() > 0)
    }

    @Test
    fun aRecognitionErrorAttemptsToInsertThePendingPartialOnce() {
        partial("Today")
        listener.onError(SpeechRecognizer.ERROR_NO_MATCH)
        assertEquals(0, insertionAttempts())
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(300))
        listener.onError(SpeechRecognizer.ERROR_NO_MATCH)
        assertTrue(insertionAttempts() == 1)
    }
}
