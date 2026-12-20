package com.hiromishikata.meetingvoiceinput.adapter.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class UpdateRetryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        UpdateScheduler.scheduleImmediateCheck(context)
    }
}
