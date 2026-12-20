package com.hiromishikata.meetingvoiceinput.adapter.update

import android.Manifest
import android.app.PendingIntent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat

object InstallFailureNotifier {
    fun show(context: Context, statusMessage: String? = null) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Notification permission is not granted; install failure was not shown")
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("updates", "Updates", NotificationManager.IMPORTANCE_DEFAULT))
        val contentText = buildString {
            append("Check available storage and try the update notification again.")
            statusMessage?.let { append("\nFailure reason: ").append(it) }
        }
        manager.notify(3, NotificationCompat.Builder(context, "updates")
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Unable to install update")
            .setContentText(contentText)
            .setContentIntent(PendingIntent.getBroadcast(context, 3, Intent(context, UpdateRetryReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true).build())
    }

    private const val TAG = "InstallFailureNotifier"
}
