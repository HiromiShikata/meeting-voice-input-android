package com.hiromishikata.meetingvoiceinput

import android.app.Activity
import android.os.Bundle
import android.util.Log
import com.hiromishikata.meetingvoiceinput.adapter.update.PackageInstallSession
import com.hiromishikata.meetingvoiceinput.adapter.update.InstallFailureNotifier
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateInstallIntents
import com.hiromishikata.meetingvoiceinput.adapter.update.UpdateScheduler
import com.hiromishikata.meetingvoiceinput.domain.ApkInstallResult
import com.hiromishikata.meetingvoiceinput.domain.ApkStreamMissing
import com.hiromishikata.meetingvoiceinput.domain.InstallActivityAction
import com.hiromishikata.meetingvoiceinput.domain.InstallActivityPlanner
import com.hiromishikata.meetingvoiceinput.domain.InstallFailureNotificationPlanner
import com.hiromishikata.meetingvoiceinput.domain.InstallResultAction
import com.hiromishikata.meetingvoiceinput.domain.InstallResultPlanner
import com.hiromishikata.meetingvoiceinput.domain.WriteFailed

class InstallApkActivity : Activity() {
    private var awaitingUnknownSourcesReturn = false
    private var installStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        awaitingUnknownSourcesReturn = savedInstanceState?.getBoolean(AWAITING_UNKNOWN_SOURCES_RETURN) ?: false
    }

    override fun onResume() {
        super.onResume()
        when (InstallActivityPlanner.plan(packageManager.canRequestPackageInstalls(), awaitingUnknownSourcesReturn, intent.data != null)) {
            InstallActivityAction.OPEN_UNKNOWN_SOURCES_SETTINGS -> {
                awaitingUnknownSourcesReturn = true
                startActivity(UpdateInstallIntents.unknownAppSourcesSettingsIntent(packageName))
            }
            InstallActivityAction.FINISH_UNKNOWN_SOURCES_DECLINED -> finish()
            InstallActivityAction.FINISH_MISSING_APK_URI -> {
                Log.e(TAG, "APK URI is missing")
                finish()
            }
            InstallActivityAction.INSTALL_APK -> {
                val apkUri = intent.data
                if (apkUri == null) {
                    Log.e(TAG, "APK URI is missing")
                    finish()
                    return
                }
                if (installStarted) return
                installStarted = true
                Thread {
                    val result = PackageInstallSession.install(this, apkUri)
                    runOnUiThread { handleInstallResult(result) }
                }.start()
            }
        }
    }

    private fun handleInstallResult(result: ApkInstallResult) {
        when (InstallResultPlanner.plan(result)) {
            InstallResultAction.NONE -> Unit
            InstallResultAction.LOG_MISSING_APK_AND_RESCHEDULE_UPDATE -> when (result) {
                is ApkStreamMissing -> {
                    Log.e(TAG, "APK is missing: ${result.reason}")
                    UpdateScheduler.scheduleImmediateCheck(this)
                }
                else -> Unit
            }
            InstallResultAction.LOG_WRITE_FAILURE -> when (result) {
                is WriteFailed -> Log.e(TAG, "APK install could not start: ${result.reason}")
                else -> Unit
            }
        }
        if (InstallFailureNotificationPlanner.shouldNotify(result)) InstallFailureNotifier.show(this)
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(AWAITING_UNKNOWN_SOURCES_RETURN, awaitingUnknownSourcesReturn)
        super.onSaveInstanceState(outState)
    }

    private companion object {
        const val AWAITING_UNKNOWN_SOURCES_RETURN = "awaitingUnknownSourcesReturn"
        const val TAG = "InstallApkActivity"
    }
}
