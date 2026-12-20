package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class DictationServiceRecognitionPipeTest {
    private val startedIntents = mutableListOf<Intent>()
    private val original = DictationAccessibilityService.speechSessions

    @After
    fun restore() {
        DictationAccessibilityService.speechSessions = original
    }

    @Test
    fun audioSourceHandedToTheRecognizerStaysOpenWhileTheSessionRuns() {
        DictationAccessibilityService.speechSessions = object : SpeechSessions {
            override fun isAvailable(context: Context) = true
            override fun create(context: Context, listener: RecognitionListener) = object : SpeechSession {
                override fun start(intent: Intent) { startedIntents.add(intent) }
                override fun finish() {}
                override fun destroy() {}
            }
        }
        val service = Robolectric.setupService(DictationAccessibilityService::class.java)
        shadowOf(service.application).grantPermissions(Manifest.permission.RECORD_AUDIO)

        val start = DictationAccessibilityService::class.java.getDeclaredMethod("startDictation")
        start.isAccessible = true
        start.invoke(service)

        assertTrue(startedIntents.size == 1)
        val source = startedIntents[0].getParcelableExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, ParcelFileDescriptor::class.java)
        assertNotNull(source)
        assertTrue(source!!.fileDescriptor.valid())
    }
}
