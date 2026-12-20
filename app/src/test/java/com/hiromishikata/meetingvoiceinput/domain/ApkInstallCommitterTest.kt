package com.hiromishikata.meetingvoiceinput.domain

import java.io.ByteArrayInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkInstallCommitterTest {
    @Test
    fun reportsMissingApkStreamAndAbandonsSession() {
        val session = RecordingApkInstallSessionPort()

        val result = ApkInstallCommitter.commit({ null }, session)

        assertEquals(ApkStreamMissing("APK stream is missing"), result)
        assertEquals(listOf("abandon"), session.calls)
        assertTrue(session.writtenBytes.isEmpty())
    }

    @Test
    fun reportsMissingApkFileAndAbandonsSession() {
        val session = RecordingApkInstallSessionPort()

        val result = ApkInstallCommitter.commit(
            { throw FileNotFoundException("gone") },
            session,
        )

        assertTrue(result is ApkStreamMissing)
        assertTrue((result as ApkStreamMissing).reason.contains("gone"))
        assertEquals(listOf("abandon"), session.calls)
        assertTrue(session.writtenBytes.isEmpty())
    }

    @Test
    fun reportsWriteFailureAndAbandonsSessionWithoutCommitting() {
        val session = RecordingApkInstallSessionPort(writeFailure = IOException("disk full"))

        val result = ApkInstallCommitter.commit({ ByteArrayInputStream("apk-bytes".toByteArray()) }, session)

        assertTrue(result is WriteFailed)
        assertTrue((result as WriteFailed).reason.contains("disk full"))
        assertEquals(listOf("writeApk", "abandon"), session.calls)
        assertFalse(session.committed)
    }

    @Test
    fun writesAndCommitsApkStreamInOrder() {
        val input = CloseTrackingInputStream("apk-bytes".toByteArray())
        val session = RecordingApkInstallSessionPort()

        val result = ApkInstallCommitter.commit({ input }, session)

        assertEquals(Committed, result)
        assertEquals("apk-bytes", session.writtenBytes.toString(Charsets.UTF_8))
        assertTrue(session.committed)
        assertEquals(listOf("writeApk", "commit"), session.calls)
        assertTrue(input.closed)
        assertFalse(session.abandoned)
    }

    private class RecordingApkInstallSessionPort(
        private val writeFailure: IOException? = null,
    ) : ApkInstallSessionPort {
        val calls = mutableListOf<String>()
        var writtenBytes = ByteArray(0)
            private set
        var committed = false
            private set
        var abandoned = false
            private set

        override fun writeApk(input: InputStream) {
            calls += "writeApk"
            writtenBytes = input.readBytes()
            writeFailure?.let { throw it }
        }

        override fun commit() {
            calls += "commit"
            committed = true
        }

        override fun abandon() {
            calls += "abandon"
            abandoned = true
        }
    }

    private class CloseTrackingInputStream(bytes: ByteArray) : ByteArrayInputStream(bytes) {
        var closed = false
            private set

        override fun close() {
            closed = true
            super.close()
        }
    }
}
