package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.os.ParcelFileDescriptor
import java.io.FileOutputStream
import java.io.FileInputStream

class RecognitionPipe private constructor(
    val readEnd: ParcelFileDescriptor,
    private val writeEnd: ParcelFileDescriptor,
) {
    fun openOutput(): FileOutputStream = FileOutputStream(writeEnd.fileDescriptor)

    fun openInput(): FileInputStream = FileInputStream(readEnd.fileDescriptor)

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
