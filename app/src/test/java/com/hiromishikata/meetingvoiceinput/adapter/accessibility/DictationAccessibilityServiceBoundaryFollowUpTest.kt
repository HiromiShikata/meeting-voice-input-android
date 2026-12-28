package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.util.Log
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [AccessibilityServiceShadow::class, StableAudioRecordShadow::class])
class DictationAccessibilityServiceBoundaryFollowUpTest {
    private val originalSpeechSessions = DictationAccessibilityService.speechSessions
    private val listeners = mutableListOf<RecognitionListener>()
    private lateinit var service: DictationAccessibilityService
    private var startCalls = 0

    @Before
    fun setUp() {
        listeners.clear()
        startCalls = 0
        DictationAccessibilityService.speechSessions = object : SpeechSessions {
            override fun isAvailable(context: Context) = true

            override fun create(context: Context, listener: RecognitionListener): SpeechSession {
                listeners += listener
                return object : SpeechSession {
                    override fun start(intent: Intent) {
                        startCalls += 1
                    }

                    override fun finish() = Unit
                    override fun destroy() = Unit
                }
            }
        }
        service = Robolectric.setupService(DictationAccessibilityService::class.java)
        shadowOf(service.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        invoke("onServiceConnected")
    }

    @After
    fun tearDown() {
        try {
            service.onDestroy()
        } catch (_: Exception) {
        }
        DictationAccessibilityService.speechSessions = originalSpeechSessions
    }

    @Test
    fun stoppingDuringErrorBackoffFinishesTheNextSessionWithoutStartingAnother() {
        invoke("startDictation")
        listeners[0].onError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
        invoke("stopDictation")

        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(301))
        assertEquals(2, startCalls)
        listeners[1].onResults(null)
        assertEquals(2, startCalls)
        invoke("startDictation")
        assertEquals(3, startCalls)
    }

    @Test
    fun permissionRevocationAtTheNextSessionStartShowsTheMicrophoneExplanation() {
        invoke("startDictation")
        shadowOf(service.application).denyPermissions(Manifest.permission.RECORD_AUDIO)
        listeners[0].onError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
        ShadowLog.clear()

        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(301))

        assertEquals("Microphone not allowed. Allow it in Meeting Voice Input.", ShadowToast.getTextOfLatestToast())
        assertEquals(1, startCalls)
        assertTrue(ShadowLog.getLogsForTag("DictationService").any { it.type == Log.ERROR })
    }

    @Test
    fun partialResultsAreShownOnTheFloatingButton() {
        invoke("startDictation")
        listeners[0].onPartialResults(Bundle().apply {
            putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("Today"))
        })

        val button = DictationAccessibilityService::class.java.getDeclaredField("button")
            .apply { isAccessible = true }
            .get(service) as android.widget.TextView
        assertEquals("Today", button.text.toString())
    }

    @Test
    fun abortDuringErrorBackoffPreventsTheDelayedSessionFromStarting() {
        invoke("startDictation")
        listeners[0].onError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
        invoke("onInterrupt")

        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(301))

        assertEquals(1, startCalls)
        assertTrue(listeners.size == 1)
    }

    @Test
    fun recognitionErrorShowsTheErrorButtonWithoutShowingAToast() {
        ShadowToast.reset()
        invoke("startDictation")
        listeners[0].onError(SpeechRecognizer.ERROR_NO_MATCH)

        val button = DictationAccessibilityService::class.java.getDeclaredField("button")
            .apply { isAccessible = true }
            .get(service) as android.widget.TextView
        assertEquals("Error", button.text.toString())
        assertEquals(null, ShadowToast.getTextOfLatestToast())
    }

    private fun invoke(name: String) {
        DictationAccessibilityService::class.java.getDeclaredMethod(name)
            .apply { isAccessible = true }
            .invoke(service)
    }
}
