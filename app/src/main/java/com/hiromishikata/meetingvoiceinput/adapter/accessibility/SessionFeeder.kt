package com.hiromishikata.meetingvoiceinput.adapter.accessibility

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
    private var thread: Thread? = null

    fun start() {
        if (running) return
        running = true
        thread = Thread {
            var pending = ByteArray(0)
            try {
                while (running) {
                    pending = backlog.take(CHUNK_BYTES)
                    if (pending.isEmpty()) Thread.sleep(POLL_MILLIS) else sink.write(pending)
                    pending = ByteArray(0)
                }
            } catch (_: Exception) {
                backlog.returnToFront(pending)
            }
        }.also { it.start() }
    }

    fun finishInput() {
        running = false
        thread?.join()
        try {
            while (true) {
                val chunk = backlog.take(CHUNK_BYTES)
                if (chunk.isEmpty()) break
                sink.write(chunk)
            }
        } finally {
            closeSink()
        }
    }

    fun stopAndReclaim(joinMillis: Long): Boolean {
        running = false
        closeSink()
        val reclaimed = ByteArrayOutputStream()
        val current = thread
        val deadline = System.nanoTime() + joinMillis * 1_000_000
        while (current?.isAlive == true && System.nanoTime() < deadline) {
            drain(reclaimed)
            Thread.sleep(POLL_MILLIS)
        }
        current?.join(maxOf(0, (deadline - System.nanoTime()) / 1_000_000))
        drain(reclaimed)
        thread = null
        backlog.returnToFront(reclaimed.toByteArray())
        return current == null || !current.isAlive
    }

    private fun drain(target: ByteArrayOutputStream) {
        while (unread.available() > 0) {
            val buffer = ByteArray(CHUNK_BYTES)
            val count = unread.read(buffer)
            if (count <= 0) break
            target.write(buffer, 0, count)
        }
    }

    private companion object {
        const val CHUNK_BYTES = 3200
        const val POLL_MILLIS = 5L
    }
}
