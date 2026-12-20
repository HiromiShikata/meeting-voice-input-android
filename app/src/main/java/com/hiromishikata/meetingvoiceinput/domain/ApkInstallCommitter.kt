package com.hiromishikata.meetingvoiceinput.domain

import java.io.IOException
import java.io.InputStream

interface ApkInstallSessionPort {
    fun writeApk(input: InputStream)
    fun commit()
    fun abandon()
}

sealed interface ApkInstallResult

object Committed : ApkInstallResult

data class ApkStreamMissing(val reason: String) : ApkInstallResult

data class WriteFailed(val reason: String) : ApkInstallResult

object ApkInstallCommitter {
    fun commitWithSession(
        openSession: () -> ApkInstallSessionPort,
        openApk: () -> InputStream?,
    ): ApkInstallResult {
        val port = try {
            openSession()
        } catch (error: IOException) {
            return WriteFailed(error.message ?: "installer session could not be opened")
        }
        return commit(openApk, port)
    }

    fun commit(openApk: () -> InputStream?, session: ApkInstallSessionPort): ApkInstallResult {
        val input = try {
            openApk()
        } catch (error: IOException) {
            session.abandon()
            return ApkStreamMissing(error.message ?: "APK stream could not be opened")
        }

        if (input == null) {
            session.abandon()
            return ApkStreamMissing("APK stream is missing")
        }

        return try {
            input.use { session.writeApk(it) }
            session.commit()
            Committed
        } catch (error: IOException) {
            session.abandon()
            WriteFailed(error.message ?: "APK write failed")
        }
    }
}
