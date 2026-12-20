package com.hiromishikata.meetingvoiceinput.fakemeeting

import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeMeetingRecordingSessionTest {
    @Test
    fun stopsAndReleasesThePreviousRecorderBeforeStartingTheNextSession() {
        val events = Collections.synchronizedList(mutableListOf<String>())
        val firstStarted = CountDownLatch(1)
        val allowFirstToFinish = CountDownLatch(1)
        val first = ControlledFakeMeetingRecorder("first", events, firstStarted, allowFirstToFinish)
        val second = ControlledFakeMeetingRecorder("second", events, CountDownLatch(0), CountDownLatch(0))
        var created = 0
        val session = FakeMeetingRecordingSession {
            created += 1
            if (created == 1) first else second.also { assertTrue(first.finished) }
        }

        session.start()
        assertTrue(firstStarted.await(5, TimeUnit.SECONDS))
        session.stop()
        assertTrue(first.finished)

        session.start()
        session.stop()

        assertEquals(listOf("first.start", "first.stop", "first.release", "second.start", "second.stop", "second.release"), events)
    }

    private class ControlledFakeMeetingRecorder(
        private val name: String,
        private val events: MutableList<String>,
        private val started: CountDownLatch,
        private val finishGate: CountDownLatch,
    ) : FakeMeetingRecorder {
        var finished = false

        override fun startRecording() {
            events += "$name.start"
            started.countDown()
        }

        override fun readUntilStopped() {
            finishGate.await(5, TimeUnit.SECONDS)
            finished = true
        }

        override fun stopRecording() {
            events += "$name.stop"
            finishGate.countDown()
        }

        override fun release() {
            events += "$name.release"
        }
    }
}
