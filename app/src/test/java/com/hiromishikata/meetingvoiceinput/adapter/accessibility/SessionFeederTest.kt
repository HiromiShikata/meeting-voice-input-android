package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import com.hiromishikata.meetingvoiceinput.domain.AudioBacklog
import java.io.ByteArrayOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
        val feeder = SessionFeeder(backlog, sink, unread, {})

        feeder.start()
        TimeUnit.MILLISECONDS.sleep(50)
        val writerEnded = feeder.stopAndReclaim(1000)

        assertTrue(writerEnded)
        assertEquals(listOf<Byte>(5, 6), backlog.take(32).toList())
    }
}
