package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingLoopNegativeReadTest {
    @Test
    fun treatsNegativeReadsAsOneFailureAndStopsWithoutWritingThem() {
        val failures = CountDownLatch(1)
        val sourceCalls = AtomicInteger()
        val sink = ByteArrayOutputStream()
        val loop = RecordingLoop(
            source = { sourceCalls.incrementAndGet(); -3 },
            sink = sink,
            onFailure = {
                assertTrue(it is Exception)
                failures.countDown()
            },
        )

        assertEquals(1L, failures.count)
        loop.start()

        assertTrue(failures.await(5, TimeUnit.SECONDS))
        assertTrue(loop.stop(2000))
        Thread.sleep(20)
        assertEquals(1, sourceCalls.get())
        assertTrue(sink.toByteArray().isEmpty())
    }

    @Test
    fun treatsZeroReadsAsNotFailure() {
        val failures = CountDownLatch(1)
        val reads = CountDownLatch(2)
        val loop = RecordingLoop(
            source = { reads.countDown(); 0 },
            sink = ByteArrayOutputStream(),
            onFailure = { failures.countDown() },
        )

        loop.start()
        assertTrue(reads.await(5, TimeUnit.SECONDS))
        assertTrue(loop.stop(2000))
        assertEquals(1L, failures.count)
    }
}
