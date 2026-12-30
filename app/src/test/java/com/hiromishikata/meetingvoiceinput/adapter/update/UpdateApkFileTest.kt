package com.hiromishikata.meetingvoiceinput.adapter.update

import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateApkFileTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun writesCompleteBytesAndRemovesPartFile() {
        val destination = temporaryFolder.newFile("meeting-voice-input-24.apk")
        destination.delete()
        val bytes = "complete apk bytes".toByteArray()

        UpdateApkFile.writeCompleted(destination, bytes.inputStream())

        assertArrayEquals(bytes, FileInputStream(destination).use(InputStream::readBytes))
        assertFalse(File(destination.path + ".part").exists())
    }

    @Test
    fun removesPartFileAndLeavesDestinationAbsentWhenCopyFails() {
        val destination = temporaryFolder.newFile("meeting-voice-input-25.apk")
        destination.delete()
        val failure = IOException("interrupted download")
        val input = object : InputStream() {
            private var sentBytes = false

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (sentBytes) throw failure
                sentBytes = true
                buffer[offset] = 1
                return 1
            }

            override fun read(): Int = if (sentBytes) throw failure else 1
        }

        assertThrows(IOException::class.java) {
            UpdateApkFile.writeCompleted(destination, input)
        }
        assertFalse(destination.exists())
        assertFalse(File(destination.path + ".part").exists())
    }
}
