package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.AudioRecord
import android.os.Looper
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
import org.robolectric.annotation.Config
import java.util.Collections
import org.robolectric.annotation.RealObject

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [StableAudioRecordShadow::class])
class DictationSessionBoundaryTest {
    private val original = DictationAccessibilityService.speechSessions
    private val listeners = mutableListOf<RecognitionListener>()
    private var startCalls = 0

    @Before
    fun setUp() {
        StableAudioRecordShadow.instances.clear()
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
    }

    @After
    fun tearDown() {
        DictationAccessibilityService.speechSessions = original
    }

    @Test
    fun aResultBoundaryKeepsOneAudioRecordAndOneRecordingLoop() {
        val service = Robolectric.setupService(DictationAccessibilityService::class.java)
        shadowOf(service.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        invoke(service, "startDictation")
        listeners.first().onResults(null)
        listeners.first().onError(SpeechRecognizer.ERROR_NO_MATCH)
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400))

        Thread.sleep(50)
        assertEquals(1, StableAudioRecordShadow.instances.size)
        assertEquals(2, startCalls)
    }

    private fun invoke(service: DictationAccessibilityService, name: String) {
        DictationAccessibilityService::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(service)
    }
}

@org.robolectric.annotation.Implements(AudioRecord::class)
class StableAudioRecordShadow {
    companion object {
        val instances = Collections.synchronizedSet(mutableSetOf<AudioRecord>())

        @JvmStatic
        @org.robolectric.annotation.Implementation
        fun native_get_min_buff_size(sampleRateInHz: Int, channelConfig: Int, audioFormat: Int): Int = 3200
    }

    @org.robolectric.annotation.Implementation
    fun native_setup(vararg arguments: Any?): Int = 0

    @org.robolectric.annotation.Implementation
    fun native_start(event: Int, syncEvent: Int): Int {
        instances += audioRecord
        return 0
    }

    @org.robolectric.annotation.Implementation
    fun native_read_in_byte_array(audioData: ByteArray, offsetInBytes: Int, sizeInBytes: Int, blocking: Boolean): Int = 0

    @org.robolectric.annotation.Implementation
    fun native_stop() = Unit

    @org.robolectric.annotation.Implementation
    fun native_release() = Unit

    @RealObject
    lateinit var audioRecord: AudioRecord
}
