package com.hiromishikata.meetingvoiceinput.adapter.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.hiromishikata.meetingvoiceinput.MainActivity
import com.hiromishikata.meetingvoiceinput.adapter.storage.SetupGuidanceStateReader
import java.io.File

class UpdateInstalledReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val installed = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
        UpdateApkFile.deleteStaleDownloads(File(context.filesDir, "updates"), installed).forEach { fileName ->
            Log.w("UpdateInstalledReceiver", "Could not delete stale update download $fileName")
        }
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return

        val state = SetupGuidanceStateReader(context).read()
        if (state.microphoneAllowed && state.notificationsAllowed && state.unknownSourcesAllowed && state.accessibilityEnabled && state.speechTestPassed) return

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("setup", "Setup", NotificationManager.IMPORTANCE_HIGH))
        manager.notify(3, NotificationCompat.Builder(context, "setup")
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Update installed")
            .setContentText("Tap to finish setting up voice input.")
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    3,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .setAutoCancel(true)
            .build())
    }
}
