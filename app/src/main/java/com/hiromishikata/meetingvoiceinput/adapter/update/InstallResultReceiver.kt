package com.hiromishikata.meetingvoiceinput.adapter.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import com.hiromishikata.meetingvoiceinput.domain.InstallSessionStatus
import com.hiromishikata.meetingvoiceinput.domain.InstallStatusAction
import com.hiromishikata.meetingvoiceinput.domain.InstallStatusPlanner

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> InstallSessionStatus.PENDING_USER_ACTION
            PackageInstaller.STATUS_SUCCESS -> InstallSessionStatus.SUCCESS
            else -> InstallSessionStatus.FAILURE
        }
        val confirmationIntent = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        when (InstallStatusPlanner.plan(status, confirmationIntent != null)) {
            InstallStatusAction.START_CONFIRMATION -> {
                confirmationIntent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                confirmationIntent?.let(context::startActivity)
            }
            InstallStatusAction.LOG_MISSING_CONFIRMATION -> Log.e(TAG, "Package installer confirmation intent is missing")
            InstallStatusAction.LOG_SUCCESS -> Log.i(TAG, "APK installation succeeded")
            InstallStatusAction.LOG_FAILURE -> {
                Log.e(TAG, "APK installation failed: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                InstallFailureNotifier.show(context, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
            }
        }
    }

    private companion object {
        const val TAG = "InstallResultReceiver"
    }
}
