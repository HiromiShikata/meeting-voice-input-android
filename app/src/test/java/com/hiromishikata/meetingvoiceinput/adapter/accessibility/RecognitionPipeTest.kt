package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import java.io.FileInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RecognitionPipeTest {
    @Test
    fun readEndStaysOpenAfterTheWriterIsDone() {
        val pipe = RecognitionPipe.create()
        pipe.openOutput().use { it.write(byteArrayOf(1, 2, 3)) }
        assertTrue(pipe.readEnd.fileDescriptor.valid())
        val received = ByteArray(3)
        assertEquals(3, FileInputStream(pipe.readEnd.fileDescriptor).read(received))
        assertEquals(listOf<Byte>(1, 2, 3), received.toList())
        pipe.close()
    }

    @Test
    fun closeReleasesBothEnds() {
        val pipe = RecognitionPipe.create()
        pipe.close()
        assertFalse(pipe.readEnd.fileDescriptor.valid())
    }
}
