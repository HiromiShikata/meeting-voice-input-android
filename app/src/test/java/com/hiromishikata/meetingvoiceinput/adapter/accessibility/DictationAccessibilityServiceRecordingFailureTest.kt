package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.AudioRecord
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.widget.TextView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
@Config(shadows = [AccessibilityServiceShadow::class, RecordingFailureAudioRecordShadow::class])
class DictationAccessibilityServiceRecordingFailureTest {
    private val originalSpeechSessions = DictationAccessibilityService.speechSessions
    private lateinit var service: DictationAccessibilityService
    private lateinit var listener: RecognitionListener
    private var destroyedSessions = 0

    @Before
    fun setUp() {
        ShadowLog.clear()
        RecordingFailureAudioRecordShadow.current = RecordingFailureAudioRecordShadow.FailureMode.START_RECORDING
        RecordingFailureAudioRecordShadow.allowFailureAfterPartial = false
        DictationAccessibilityService.speechSessions = object : SpeechSessions {
            override fun isAvailable(context: Context) = true
            override fun create(context: Context, listener: RecognitionListener) = object : SpeechSession {
                init { this@DictationAccessibilityServiceRecordingFailureTest.listener = listener }
                override fun start(intent: Intent) = Unit
                override fun finish() = Unit
                override fun destroy() { destroyedSessions++ }
            }
        }
        service = Robolectric.setupService(DictationAccessibilityService::class.java)
        invoke("onServiceConnected")
        shadowOf(service.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        shadowOf(service.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        service.getSystemService(android.app.NotificationManager::class.java).cancelAll()
    }

    @After
    fun tearDown() {
        runCatching { invoke("stopDictation") }
        runCatching { service.onDestroy() }
        DictationAccessibilityService.speechSessions = originalSpeechSessions
    }

    @Test
    fun startRecordingFailureReturnsToIdleAndExplainsHowToRetry() {
        invoke("startDictation")

        assertEquals("🎙", button().text.toString())
        assertEquals("Cannot start recording. Close other apps using the microphone, then try again.", ShadowToast.getTextOfLatestToast())
        assertEquals(1, destroyedSessions)
    }

    @Test
    fun audioRecordCreationFailureReturnsToIdleAndExplainsHowToRetry() {
        RecordingFailureAudioRecordShadow.current = RecordingFailureAudioRecordShadow.FailureMode.CREATE_AUDIO_RECORD

        invoke("startDictation")

        assertEquals("🎙", button().text.toString())
        assertEquals("Cannot start recording. Close other apps using the microphone, then try again.", ShadowToast.getTextOfLatestToast())
        assertEquals(0, destroyedSessions)
    }

    @Test
    fun recordingFailureStopsListeningShowsToastAndKeepsTheFailureNotification() {
        RecordingFailureAudioRecordShadow.current = RecordingFailureAudioRecordShadow.FailureMode.READ_FAILURE

        invoke("startDictation")

        waitForToast("Recording stopped because the microphone failed.")
        assertEquals("🎙", button().text.toString())
        assertNotNull(shadowOf(service.getSystemService(android.app.NotificationManager::class.java)).getNotification(4))
    }

    @Test
    fun recordingFailureAttemptsToInsertPendingPartialText() {
        RecordingFailureAudioRecordShadow.current = RecordingFailureAudioRecordShadow.FailureMode.READ_FAILURE_AFTER_PARTIAL

        invoke("startDictation")
        listener.onPartialResults(Bundle().apply {
            putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("Today"))
        })
        RecordingFailureAudioRecordShadow.allowFailureAfterPartial = true

        waitForToast("Recording stopped because the microphone failed.")

        assertEquals(1, ShadowLog.getLogsForTag("DictationService").count { it.msg.contains("no focused editable field") })
    }

    private fun button(): TextView = DictationAccessibilityService::class.java.getDeclaredField("button")
        .apply { isAccessible = true }
        .get(service) as TextView

    private fun invoke(name: String) {
        DictationAccessibilityService::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(service)
    }

    private fun waitForToast(expected: String) {
        repeat(100) {
            shadowOf(Looper.getMainLooper()).idle()
            if (ShadowToast.getTextOfLatestToast() == expected) return
            Thread.sleep(10)
        }
        assertTrue(ShadowToast.getTextOfLatestToast() == expected)
    }
}

@org.robolectric.annotation.Implements(AudioRecord::class)
class RecordingFailureAudioRecordShadow {
    enum class FailureMode { START_RECORDING, CREATE_AUDIO_RECORD, READ_FAILURE, READ_FAILURE_AFTER_PARTIAL }

    companion object {
        var current = FailureMode.START_RECORDING
        var allowFailureAfterPartial = false

        @JvmStatic
        @org.robolectric.annotation.Implementation
        fun native_get_min_buff_size(sampleRateInHz: Int, channelConfig: Int, audioFormat: Int): Int {
            if (current == FailureMode.CREATE_AUDIO_RECORD) throw IllegalStateException("recorder unavailable")
            return 3200
        }
    }

    @org.robolectric.annotation.Implementation
    fun native_start(event: Int, syncEvent: Int): Int {
        if (current == FailureMode.START_RECORDING) throw IllegalStateException("recording unavailable")
        return 0
    }

    @org.robolectric.annotation.Implementation
    fun native_setup(vararg arguments: Any?): Int = 0

    @org.robolectric.annotation.Implementation
    fun native_read_in_byte_array(audioData: ByteArray, offsetInBytes: Int, sizeInBytes: Int, blocking: Boolean): Int =
        when {
            current == FailureMode.READ_FAILURE -> -1
            current == FailureMode.READ_FAILURE_AFTER_PARTIAL && allowFailureAfterPartial -> -1
            else -> 0
        }

    @org.robolectric.annotation.Implementation
    fun native_stop() = Unit

    @org.robolectric.annotation.Implementation
    fun native_release() = Unit
}
