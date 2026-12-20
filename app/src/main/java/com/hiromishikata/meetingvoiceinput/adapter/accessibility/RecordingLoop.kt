package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import java.io.OutputStream

/**
 * Copies audio from [source] to [sink] on its own thread. [stop] never waits longer than the
 * given time: the sink can block forever once the speech recognizer has stopped reading, and the
 * caller is the main thread.
 */
class RecordingLoop(
    private val source: (ByteArray) -> Int,
    private val sink: OutputStream,
    private val onFailure: (Exception) -> Unit,
) {
    @Volatile private var running = false
    private var thread: Thread? = null

    fun start() {
        running = true
        thread = Thread {
            try {
                sink.use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (running) {
                        val count = source(buffer)
                        if (count < 0) throw Exception("Audio source returned negative count: $count")
                        if (count > 0) output.write(buffer, 0, count)
                    }
                }
            } catch (error: Exception) {
                if (running) {
                    running = false
                    onFailure(error)
                }
            }
        }.also { it.start() }
    }

    /** Returns true when the thread ended within [joinMillis]. */
    fun stop(joinMillis: Long): Boolean {
        running = false
        val current = thread ?: return true
        thread = null
        if (current === Thread.currentThread()) return true
        current.join(joinMillis)
        return !current.isAlive
    }

    private companion object { const val BUFFER_SIZE = 3200 }
}
