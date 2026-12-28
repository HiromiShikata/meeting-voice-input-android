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
    @Volatile private var finishRequested = false
    private var thread: Thread? = null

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
                    } else sink.write(pending)
                    pending = ByteArray(0)
                }
                if (finishRequested) {
                    while (true) {
                        pending = backlog.take(CHUNK_BYTES)
                        if (pending.isEmpty()) break
                        sink.write(pending)
                        pending = ByteArray(0)
                    }
                    closeSink()
                }
            } catch (_: Exception) {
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

    fun stopAndReclaim(joinMillis: Long): Boolean {
        running = false
        finishRequested = false
        val reclaimed = ByteArrayOutputStream()
        val current = thread
        val deadline = System.nanoTime() + joinMillis * 1_000_000
        val drainer = if (current?.isAlive == true) Thread {
            val buffer = ByteArray(CHUNK_BYTES)
            try {
                while (current.isAlive) {
                    val count = unread.read(buffer)
                    if (count > 0) synchronized(reclaimed) { reclaimed.write(buffer, 0, count) }
                }
            } catch (_: Exception) {
            }
        }.also { it.start() } else null
        while (current?.isAlive == true && System.nanoTime() < deadline) {
            Thread.yield()
        }
        val remainingMillis = (deadline - System.nanoTime()) / 1_000_000
        if (remainingMillis > 0) current?.join(remainingMillis)
        val writerEnded = current == null || !current.isAlive
        if (writerEnded) {
            closeSink()
            drainer?.join(POLL_MILLIS * 2)
            while (drain(reclaimed)) {
            }
        } else {
            drainer?.interrupt()
        }
        thread = null
        synchronized(reclaimed) { backlog.returnToFront(reclaimed.toByteArray()) }
        return writerEnded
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
