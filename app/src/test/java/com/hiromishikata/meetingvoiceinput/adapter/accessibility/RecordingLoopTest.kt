package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingLoopTest {
    @Test
    fun copiesAudioToTheSinkUntilStopped() {
        val sink = ByteArrayOutputStream()
        val written = CountDownLatch(1)
        val observed = object : OutputStream() {
            override fun write(b: Int) = sink.write(b)
            override fun write(b: ByteArray, off: Int, len: Int) { sink.write(b, off, len); written.countDown() }
        }
        val loop = RecordingLoop({ buffer -> buffer.fill(7, 0, 4); Thread.sleep(1); 4 }, observed) { throw it }
        loop.start()
        assertTrue(written.await(5, TimeUnit.SECONDS))
        assertTrue(loop.stop(2000))
        assertArrayEquals(byteArrayOf(7, 7, 7, 7), sink.toByteArray().copyOf(4))
    }

    @Test(timeout = 10_000)
    fun stopReturnsInBoundedTimeWhenTheSinkIsBlockedByAReaderThatStoppedReading() {
        val blocked = CountDownLatch(1)
        val release = CountDownLatch(1)
        val stuckSink = object : OutputStream() {
            override fun write(b: Int) { blocked.countDown(); release.await() }
            override fun write(b: ByteArray, off: Int, len: Int) { blocked.countDown(); release.await() }
        }
        val loop = RecordingLoop({ 4 }, stuckSink) { }
        loop.start()
        assertTrue(blocked.await(5, TimeUnit.SECONDS))
        val startedAt = System.nanoTime()
        val ended = loop.stop(200)
        val elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
        release.countDown()
        assertFalse(ended)
        assertTrue("stop took $elapsedMillis ms", elapsedMillis < 2000)
    }
}
