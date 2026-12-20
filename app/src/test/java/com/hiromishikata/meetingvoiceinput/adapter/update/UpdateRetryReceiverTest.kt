package com.hiromishikata.meetingvoiceinput.adapter.update

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UpdateRetryReceiverTest {
    private lateinit var context: Context

    @Before
    fun initializeWorkManager() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
    }

    @Test
    fun tapQueuesOneConnectedImmediateUpdateCheck() {
        val receiverComponent = ComponentName(
            context,
            "com.hiromishikata.meetingvoiceinput.adapter.update.UpdateRetryReceiver",
        )
        val receiver = Class.forName(
            "com.hiromishikata.meetingvoiceinput.adapter.update.UpdateRetryReceiver",
        ).getDeclaredConstructor().newInstance() as android.content.BroadcastReceiver
        receiver.onReceive(context, Intent().setComponent(receiverComponent))

        val work = WorkManager.getInstance(context).getWorkInfosByTag(UpdateCheckWorker::class.java.name).get()
        assertEquals(1, work.size)
        assertTrue(work.single().constraints.requiredNetworkType == androidx.work.NetworkType.CONNECTED)
    }
}
