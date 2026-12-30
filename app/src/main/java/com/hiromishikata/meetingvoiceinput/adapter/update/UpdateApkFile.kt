package com.hiromishikata.meetingvoiceinput.adapter.update

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object UpdateApkFile {
    fun writeCompleted(destination: File, input: InputStream) {
        val partial = File(destination.parentFile, destination.name + ".part")
        try {
            partial.outputStream().use { output -> input.copyTo(output) }
            Files.move(partial.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (error: IOException) {
            partial.delete()
            throw error
        }
    }
}
