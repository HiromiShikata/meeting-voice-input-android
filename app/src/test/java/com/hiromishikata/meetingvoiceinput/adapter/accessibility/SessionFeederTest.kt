package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import com.hiromishikata.meetingvoiceinput.domain.AudioBacklog
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class SessionFeederTest {
    @Test
    fun finishInputWritesAllBacklogBytesBeforeClosingTheSink() {
        val backlog = AudioBacklog(32)
        backlog.append(byteArrayOf(1, 2, 3, 4), 0, 4)
        val sink = ByteArrayOutputStream()
        var closed = false
        val feeder = SessionFeeder(backlog, sink, PipedInputStream(), { closed = true })

        feeder.start()
        feeder.finishInput()

        assertEquals(listOf<Byte>(1, 2, 3, 4), sink.toByteArray().toList())
        assertTrue(closed)
    }

    @Test
    fun stopAndReclaimReturnsUnreadBytesToTheFrontInOriginalOrder() {
        val backlog = AudioBacklog(32)
        backlog.append(byteArrayOf(5, 6), 0, 2)
        val sink = PipedOutputStream()
        val unread = PipedInputStream(sink, 32)
        val feeder = SessionFeeder(backlog, sink, unread) { sink.close() }

        feeder.start()
        TimeUnit.MILLISECONDS.sleep(50)
        val writerEnded = feeder.stopAndReclaim(1000)

        assertTrue(writerEnded)
        assertEquals(listOf<Byte>(5, 6), backlog.take(32).toList())
    }

    @Test(timeout = 15_000)
    fun stopAndReclaimDoesNotLeaveFinishInputWithAnUncaughtException() {
        val originalBytes = ByteArray(3200) { index -> (index % 127).toByte() }
        val backlog = AudioBacklog(4096)
        backlog.append(originalBytes, 0, originalBytes.size)
        val sink = PipedOutputStream()
        val unread = PipedInputStream(sink, 1024)
        val feeder = SessionFeeder(backlog, sink, unread) { sink.close() }
        val uncaught = AtomicReference<Throwable?>()
        val originalHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, error -> uncaught.set(error) }

        try {
            feeder.start()
            repeat(100) {
                if (unread.available() > 0) return@repeat
                Thread.sleep(5)
            }
            val finishThread = Thread { feeder.finishInput() }
            finishThread.start()
            assertTrue(unread.available() > 0)
            assertTrue(feeder.stopAndReclaim(6000))
            finishThread.join(2000)

            assertTrue(!finishThread.isAlive)
            assertEquals(null, uncaught.get())
            assertEquals(originalBytes.toList(), backlog.take(originalBytes.size).toList())
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(originalHandler)
        }
    }

    @Test
    fun sinkFailureLogsTheExceptionAndReturnsBytesToTheFrontOfTheBacklog() {
        ShadowLog.clear()
        val backlog = AudioBacklog(32)
        backlog.append(byteArrayOf(7, 8, 9), 0, 3)
        val failure = IllegalStateException("sink failed")
        val feeder = SessionFeeder(backlog, object : OutputStream() {
            override fun write(value: Int) = throw failure
            override fun write(data: ByteArray, offset: Int, count: Int) = throw failure
        }, PipedInputStream()) {}

        feeder.start()
        feeder.finishInput()

        val log = ShadowLog.getLogsForTag("DictationService").single { it.msg == "Session feeder failed" }
        assertEquals(Log.ERROR, log.type)
        assertSame(failure, log.throwable)
        assertEquals(listOf<Byte>(7, 8, 9), backlog.take(32).toList())
    }
}
