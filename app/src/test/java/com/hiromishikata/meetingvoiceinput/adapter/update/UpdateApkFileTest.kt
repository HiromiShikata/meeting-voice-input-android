package com.hiromishikata.meetingvoiceinput.adapter.update

import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test
    fun removesDownloadsAtOrBelowTheInstalledVersionAndKeepsNewerOnes() {
        val updates = temporaryFolder.newFolder("updates")
        val names = listOf("meeting-voice-input-23.apk", "meeting-voice-input-24.apk", "meeting-voice-input-25.apk", "other.txt")
        names.forEach { File(updates, it).writeText("bytes") }

        val failedNames = UpdateApkFile.deleteStaleDownloads(updates, installedVersionCode = 24)

        assertEquals(emptyList<String>(), failedNames)
        assertFalse(File(updates, "meeting-voice-input-23.apk").exists())
        assertFalse(File(updates, "meeting-voice-input-24.apk").exists())
        assertTrue(File(updates, "meeting-voice-input-25.apk").exists())
        assertTrue(File(updates, "other.txt").exists())
    }

    @Test
    fun reportsDownloadsThatCannotBeDeletedAndStillDeletesTheRest() {
        val updates = temporaryFolder.newFolder("updates")
        File(updates, "meeting-voice-input-23.apk").writeText("bytes")
        File(updates, "meeting-voice-input-22.apk").writeText("bytes")

        val failedNames = UpdateApkFile.deleteStaleDownloads(updates, installedVersionCode = 24) { file -> file.name != "meeting-voice-input-23.apk" && file.delete() }

        assertEquals(listOf("meeting-voice-input-23.apk"), failedNames)
        assertTrue(File(updates, "meeting-voice-input-23.apk").exists())
        assertFalse(File(updates, "meeting-voice-input-22.apk").exists())
    }
}
