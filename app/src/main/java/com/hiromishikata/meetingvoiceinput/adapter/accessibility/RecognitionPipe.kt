package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.os.ParcelFileDescriptor
import java.io.FileOutputStream

/**
 * Audio pipe between the microphone recording thread (write end) and the speech recognizer
 * (read end). The recognizer marshals the read end to another process after startListening()
 * returns, so the read end MUST stay open until [close] is called by the session owner.
 */
class RecognitionPipe private constructor(
    val readEnd: ParcelFileDescriptor,
    private val writeEnd: ParcelFileDescriptor,
) {
    fun openOutput(): FileOutputStream = FileOutputStream(writeEnd.fileDescriptor)

    fun closeWriteEnd() {
        writeEnd.close()
    }

    fun closeReadEnd() {
        readEnd.close()
    }

    fun close() {
        closeReadEnd()
        closeWriteEnd()
    }

    companion object {
        fun create(): RecognitionPipe {
            val pipe = ParcelFileDescriptor.createPipe()
            return RecognitionPipe(pipe[0], pipe[1])
        }
    }
}
