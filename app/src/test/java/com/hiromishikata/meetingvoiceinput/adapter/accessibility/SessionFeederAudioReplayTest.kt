package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import com.hiromishikata.meetingvoiceinput.domain.AudioBacklog
import java.io.ByteArrayOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SessionFeederAudioReplayTest {
    @Test
    fun stopAndReclaimReplaysOnlyAudioFedSinceTheCheckpointWhenRequested() {
        val backlog = AudioBacklog(32)
        val sink = PipedOutputStream()
        val unread = PipedInputStream(sink, 32)
        val feeder = SessionFeeder(backlog, sink, unread) { sink.close() }
        backlog.append(byteArrayOf(1, 2), 0, 2)

        feeder.start()
        waitFor { unread.available() == 2 }
        val consumed = ByteArray(2)
        assertEquals(2, unread.read(consumed))
        assertEquals(listOf<Byte>(1, 2), consumed.toList())
        feeder.checkpoint()
        backlog.append(byteArrayOf(3, 4), 0, 2)
        waitFor { unread.available() == 2 }

        assertTrue(feeder.stopAndReclaim(1000, replaySinceCheckpoint = true))
        assertEquals(listOf<Byte>(3, 4), backlog.take(32).toList())
    }

    @Test
    fun stopAndReclaimReplaysAudioUnreadAtTheCheckpointBeforeAudioFedAfterIt() {
        val backlog = AudioBacklog(32)
        val sink = PipedOutputStream()
        val unread = PipedInputStream(sink, 32)
        val feeder = SessionFeeder(backlog, sink, unread) { sink.close() }
        backlog.append(byteArrayOf(1, 2, 3, 4), 0, 4)

        feeder.start()
        waitFor { unread.available() == 4 }
        feeder.checkpoint()
        backlog.append(byteArrayOf(5, 6, 7, 8), 0, 4)
        waitFor { unread.available() == 8 }

        val consumed = ByteArray(2)
        assertEquals(2, unread.read(consumed))
        assertEquals(listOf<Byte>(1, 2), consumed.toList())

        assertTrue(feeder.stopAndReclaim(1000, replaySinceCheckpoint = true))
        assertEquals(listOf<Byte>(1, 2, 3, 4, 5, 6, 7, 8), backlog.take(32).toList())
    }

    @Test
    fun stopAndReclaimReplaysUnreadAudioFedBeforeTheCheckpoint() {
        val backlog = AudioBacklog(32)
        val sink = PipedOutputStream()
        val unread = PipedInputStream(sink, 32)
        val feeder = SessionFeeder(backlog, sink, unread) { sink.close() }
        backlog.append(byteArrayOf(1, 2, 3, 4), 0, 4)

        feeder.start()
        waitFor { unread.available() == 4 }
        feeder.checkpoint()

        assertTrue(feeder.stopAndReclaim(1000, replaySinceCheckpoint = true))
        assertEquals(listOf<Byte>(1, 2, 3, 4), backlog.take(32).toList())
    }

    @Test
    fun stopAndReclaimBoundsReplayedFedAudioByBacklogCapacity() {
        val backlog = AudioBacklog(4)
        val sink = ByteArrayOutputStream()
        val feeder = SessionFeeder(backlog, sink, PipedInputStream()) {}
        backlog.append(byteArrayOf(1, 2, 3, 4), 0, 4)

        feeder.start()
        waitFor { sink.size() == 4 }
        feeder.checkpoint()
        backlog.append(byteArrayOf(5, 6, 7, 8), 0, 4)
        waitFor { sink.size() == 8 }

        assertTrue(feeder.stopAndReclaim(1000, replaySinceCheckpoint = true))
        assertEquals(listOf<Byte>(5, 6, 7, 8), backlog.take(4).toList())
    }

    private fun waitFor(condition: () -> Boolean) {
        repeat(200) {
            if (condition()) return
            Thread.sleep(5)
        }
        assertTrue(condition())
    }
}
