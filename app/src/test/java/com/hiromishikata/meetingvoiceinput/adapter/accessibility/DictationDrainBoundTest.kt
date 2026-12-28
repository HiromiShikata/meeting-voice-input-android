package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [AccessibilityServiceShadow::class, StableAudioRecordShadow::class])
class DictationDrainBoundTest {
    private val originalSpeechSessions = DictationAccessibilityService.speechSessions
    private val listeners = mutableListOf<RecognitionListener>()
    private lateinit var service: DictationAccessibilityService

    @Before
    fun setUp() {
        listeners.clear()
        DictationAccessibilityService.speechSessions = object : SpeechSessions {
            override fun isAvailable(context: Context) = true
            override fun create(context: Context, listener: RecognitionListener): SpeechSession {
                listeners += listener
                return object : SpeechSession {
                    override fun start(intent: Intent) = Unit
                    override fun finish() = Unit
                    override fun destroy() = Unit
                    override fun useListener(listener: RecognitionListener) {
                        listeners += listener
                    }
                }
            }
        }
        service = Robolectric.setupService(DictationAccessibilityService::class.java)
        shadowOf(service.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        invoke("onServiceConnected")
    }

    @After
    fun tearDown() {
        try { service.onDestroy() } catch (_: Exception) {}
        DictationAccessibilityService.speechSessions = originalSpeechSessions
    }

    @Test
    fun stopsDrainingAtTheTwoSecondDeadlineWithBufferedAudioAndRepeatedErrors() {
        invoke("startDictation")
        invoke("stopDictation")
        val backlog = DictationAccessibilityService::class.java.getDeclaredField("backlog").apply { isAccessible = true }
        val draining = DictationAccessibilityService::class.java.getDeclaredField("draining").apply { isAccessible = true }
        repeat(5) { index ->
            (backlog.get(service) as com.hiromishikata.meetingvoiceinput.domain.AudioBacklog).append(byteArrayOf(index.toByte()), 0, 1)
            listeners[index].onError(SpeechRecognizer.ERROR_NO_MATCH)
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(500))
        }
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(1))
        assertFalse(draining.getBoolean(service))
    }

    @Test
    fun laterUtteranceWaitsForItsOwnSegmentTimeout() {
        invoke("startDictation")
        listeners[0].onPartialResults(Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("a")) })
        listeners[0].onEndOfSpeech()
        listeners[0].onSegmentResults(Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("a")) })
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(1500))
        listeners[0].onBeginningOfSpeech()
        listeners[0].onPartialResults(Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("b")) })
        listeners[0].onEndOfSpeech()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600))
        assertTrue(insertionAttempts() == 1)
    }

    private fun insertionAttempts() = serviceLogs().count { it.contains("no focused editable field") }

    private fun serviceLogs() = org.robolectric.shadows.ShadowLog.getLogsForTag("DictationService").map { it.msg }

    private fun invoke(name: String) {
        DictationAccessibilityService::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(service)
    }
}
