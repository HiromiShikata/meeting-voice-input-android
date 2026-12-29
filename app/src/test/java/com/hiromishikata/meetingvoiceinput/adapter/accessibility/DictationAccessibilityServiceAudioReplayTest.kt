package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.hiromishikata.meetingvoiceinput.domain.AudioBacklog
import java.io.FileInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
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

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [StableAudioRecordShadow::class])
class DictationAccessibilityServiceAudioReplayTest {
    private val originalSpeechSessions = DictationAccessibilityService.speechSessions
    private val listeners = mutableListOf<RecognitionListener>()
    private val audioBySession = mutableListOf<AtomicReference<ByteArray>>()
    private val audioReady = mutableListOf<CountDownLatch>()
    private val audioReaders = mutableListOf<FileInputStream>()
    private lateinit var service: DictationAccessibilityService

    @Before
    fun setUp() {
        StableAudioRecordShadow.instances.clear()
        DictationAccessibilityService.speechSessions = object : SpeechSessions {
            override fun isAvailable(context: Context) = true
            override fun create(context: Context, listener: RecognitionListener): SpeechSession {
                listeners += listener
                return fakeSession()
            }
        }
        service = Robolectric.setupService(DictationAccessibilityService::class.java)
        shadowOf(service.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        invoke("startDictation")
    }

    @After
    fun tearDown() {
        try { service.onDestroy() } catch (_: Exception) {}
        DictationAccessibilityService.speechSessions = originalSpeechSessions
    }

    @Test
    fun recognitionErrorReplaysAudioAlreadyReadByTheFailedSession() {
        val backlog = DictationAccessibilityService::class.java.getDeclaredField("backlog").apply { isAccessible = true }
        (backlog.get(service) as AudioBacklog).append(byteArrayOf(1, 2, 3), 0, 3)
        assertTrue(audioReady[0].await(2, TimeUnit.SECONDS))
        assertEquals(byteArrayOf(1, 2, 3).toList(), audioBySession[0].get().toList())

        listeners[0].onPartialResults(Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("A B")) })
        listeners[0].onError(SpeechRecognizer.ERROR_NO_MATCH)
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(300))

        assertTrue("The replaying session was not started", audioReady.size >= 2)
        assertTrue(audioReady[1].await(2, TimeUnit.SECONDS))
        assertEquals(byteArrayOf(1, 2, 3).toList(), audioBySession[1].get().toList())
    }

    private fun fakeSession() = object : SpeechSession {
        override fun start(intent: Intent) {
            val source = intent.getParcelableExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, ParcelFileDescriptor::class.java)!!
            val input = FileInputStream(source.fileDescriptor)
            audioReaders += input
            val bytes = AtomicReference(ByteArray(0))
            val ready = CountDownLatch(1)
            audioBySession += bytes
            audioReady += ready
            Thread {
                val buffer = ByteArray(3)
                var offset = 0
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1)
                while (offset < buffer.size && System.nanoTime() < deadline) {
                    val count = input.read(buffer, offset, buffer.size - offset)
                    if (count >= 0) {
                        offset += count
                    } else {
                        Thread.sleep(5)
                    }
                }
                bytes.set(buffer.copyOf(offset))
                ready.countDown()
            }.start()
        }
        override fun finish() = Unit
        override fun destroy() = Unit
    }

    private fun invoke(name: String) {
        DictationAccessibilityService::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(service)
    }
}
