package com.hiromishikata.meetingvoiceinput.adapter.update

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.hiromishikata.meetingvoiceinput.adapter.storage.UpdatePreferences
import com.hiromishikata.meetingvoiceinput.domain.DailyUpdateSchedule
import java.util.UUID
import java.util.concurrent.TimeUnit

object UpdateScheduler {
    fun schedule(context: Context) {
        val preferences = UpdatePreferences(context)
        val updateCheckTimeUtc = preferences.updateCheckTimeUtc
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInitialDelay(DailyUpdateSchedule.delayMillisUntilNextCheck(System.currentTimeMillis(), updateCheckTimeUtc), TimeUnit.MILLISECONDS).build()
        val policy = if (preferences.scheduledUpdateCheckTimeUtc == updateCheckTimeUtc) {
            ExistingPeriodicWorkPolicy.KEEP
        } else {
            ExistingPeriodicWorkPolicy.REPLACE
        }
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("release-update-check", policy, request)
        preferences.scheduledUpdateCheckTimeUtc = updateCheckTimeUtc
    }

    fun scheduleImmediateCheck(context: Context): UUID {
        val request = OneTimeWorkRequestBuilder<UpdateCheckWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setInputData(workDataOf("immediate" to true))
            .build()
        WorkManager.getInstance(context).enqueue(request)
        return request.id
    }
}
