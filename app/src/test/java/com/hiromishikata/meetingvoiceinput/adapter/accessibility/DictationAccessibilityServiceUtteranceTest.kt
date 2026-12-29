package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class DictationAccessibilityServiceUtteranceTest {
    private val original = DictationAccessibilityService.speechSessions
    private lateinit var listener: RecognitionListener
    private lateinit var service: DictationAccessibilityService

    @Before
    fun setUp() {
        ShadowLog.clear()
        DictationAccessibilityService.speechSessions = object : SpeechSessions {
            override fun isAvailable(context: Context) = true
            override fun create(context: Context, recognitionListener: RecognitionListener): SpeechSession {
                listener = recognitionListener
                return object : SpeechSession {
                    override fun start(intent: Intent) = Unit
                    override fun finish() = Unit
                    override fun destroy() = Unit
                }
            }
        }
        service = Robolectric.setupService(DictationAccessibilityService::class.java)
        shadowOf(service.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        invoke("startDictation")
    }

    @After
    fun tearDown() {
        runCatching { service.onDestroy() }
        DictationAccessibilityService.speechSessions = original
    }

    @Test
    fun insertsEachUtteranceOnceBeforeTheNullFinalResultAfterStop() {
        partial("\\u4e00")
        listener.onEndOfSpeech()
        listener.onBeginningOfSpeech()
        partial("\\u4e8c")
        listener.onEndOfSpeech()
        invoke("stopDictation")
        listener.onResults(null)

        val attempts = ShadowLog.getLogsForTag("DictationService")
            .filter { it.msg.contains("no focused editable field") }
        assertEquals(2, attempts.size)
    }

    private fun partial(text: String) {
        listener.onPartialResults(Bundle().apply {
            putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(text))
        })
    }

    private fun invoke(name: String) {
        DictationAccessibilityService::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(service)
    }
}
