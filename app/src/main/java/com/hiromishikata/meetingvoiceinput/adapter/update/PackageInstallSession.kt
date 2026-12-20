package com.hiromishikata.meetingvoiceinput.adapter.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import com.hiromishikata.meetingvoiceinput.domain.ApkInstallCommitter
import com.hiromishikata.meetingvoiceinput.domain.ApkInstallResult
import com.hiromishikata.meetingvoiceinput.domain.ApkInstallSessionPort
import java.io.InputStream

object PackageInstallSession {
    fun install(context: Context, apkUri: Uri): ApkInstallResult {
        val installer = context.packageManager.packageInstaller
        return ApkInstallCommitter.commitWithSession(
            openSession = {
                val sessionId = installer.createSession(
                    PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL),
                )
                PackageInstallSessionPortImpl(context, sessionId, installer.openSession(sessionId))
            },
            openApk = { context.contentResolver.openInputStream(apkUri) },
        )
    }
}

private class PackageInstallSessionPortImpl(
    private val context: Context,
    private val sessionId: Int,
    private val session: PackageInstaller.Session,
) : ApkInstallSessionPort {
    override fun writeApk(input: InputStream) {
        session.openWrite("base.apk", 0, -1).use { output ->
            input.copyTo(output)
            session.fsync(output)
        }
    }

    override fun commit() {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            sessionId,
            Intent(context, InstallResultReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        try {
            session.commit(pendingIntent.intentSender)
        } finally {
            session.close()
        }
    }

    override fun abandon() {
        try {
            session.abandon()
        } finally {
            session.close()
        }
    }
}
