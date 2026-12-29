package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.util.Log
import com.hiromishikata.meetingvoiceinput.domain.AudioBacklog
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

class SessionFeeder(
    private val backlog: AudioBacklog,
    private val sink: OutputStream,
    private val unread: InputStream,
    private val closeSink: () -> Unit,
) {
    @Volatile private var running = false
    @Volatile private var finishRequested = false
    private var thread: Thread? = null
    private val fedSinceCheckpoint = ByteArrayOutputStream()

    fun start() {
        if (running) return
        running = true
        finishRequested = false
        thread = Thread {
            var pending = ByteArray(0)
            try {
                while (running || finishRequested) {
                    pending = backlog.take(CHUNK_BYTES)
                    if (pending.isEmpty()) {
                        if (finishRequested) break
                        Thread.sleep(POLL_MILLIS)
                    } else {
                        sink.write(pending)
                        recordFedAudio(pending)
                    }
                    pending = ByteArray(0)
                }
                if (finishRequested) {
                    while (true) {
                        pending = backlog.take(CHUNK_BYTES)
                        if (pending.isEmpty()) break
                        sink.write(pending)
                        recordFedAudio(pending)
                        pending = ByteArray(0)
                    }
                    closeSink()
                }
            } catch (error: Exception) {
                Log.e("DictationService", "Session feeder failed", error)
                if (pending.isNotEmpty()) backlog.returnToFront(pending)
                if (finishRequested) closeSink()
            }
        }.also { it.start() }
    }

    fun finishInput() {
        finishRequested = true
        running = false
        thread?.join()
    }

    fun checkpoint() = synchronized(fedSinceCheckpoint) { fedSinceCheckpoint.reset() }

    fun stopAndReclaim(joinMillis: Long, replaySinceCheckpoint: Boolean = false): Boolean {
        running = false
        finishRequested = false
        val reclaimed = ByteArrayOutputStream()
        val current = thread
        val deadline = System.nanoTime() + joinMillis * 1_000_000
        val buffer = ByteArray(CHUNK_BYTES)
        while (current?.isAlive == true && System.nanoTime() < deadline) {
            val available = unread.available()
            if (available > 0) {
                val count = unread.read(buffer)
                if (count > 0) reclaimed.write(buffer, 0, count)
            } else {
                Thread.sleep(POLL_MILLIS)
            }
        }
        val writerEnded = current == null || !current.isAlive
        closeSink()
        while (drain(reclaimed)) { }
        thread = null
        val returned = if (replaySinceCheckpoint) {
            synchronized(fedSinceCheckpoint) {
                val fed = fedSinceCheckpoint.toByteArray()
                fedSinceCheckpoint.reset()
                if (fed.size >= reclaimed.size) fed else reclaimed.toByteArray()
            }
        } else {
            synchronized(fedSinceCheckpoint) { fedSinceCheckpoint.reset() }
            reclaimed.toByteArray()
        }
        backlog.returnToFront(returned)
        return writerEnded
    }

    private fun recordFedAudio(data: ByteArray) = synchronized(fedSinceCheckpoint) {
        fedSinceCheckpoint.write(data)
        if (fedSinceCheckpoint.size() > backlog.capacity) {
            val retained = fedSinceCheckpoint.toByteArray().takeLast(backlog.capacity).toByteArray()
            fedSinceCheckpoint.reset()
            fedSinceCheckpoint.write(retained)
        }
    }

    private fun drain(target: ByteArrayOutputStream): Boolean {
        if (unread.available() <= 0) return false
        val buffer = ByteArray(CHUNK_BYTES)
        val count = unread.read(buffer)
        if (count > 0) target.write(buffer, 0, count)
        return count > 0
    }

    private companion object {
        const val CHUNK_BYTES = 3200
        const val POLL_MILLIS = 5L
    }
}
