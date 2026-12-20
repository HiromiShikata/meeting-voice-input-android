package com.hiromishikata.meetingvoiceinput.adapter.accessibility

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat

object RecordingFailureNotifier {
    fun show(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Notification permission is not granted; recording failure was not shown")
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("recording", "Recording", NotificationManager.IMPORTANCE_DEFAULT))
        manager.notify(4, NotificationCompat.Builder(context, "recording")
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Unable to record audio")
            .setContentText("Recording stopped. Please try again.")
            .setAutoCancel(true)
            .build())
    }

    private const val TAG = "RecordingFailureNotifier"
}
