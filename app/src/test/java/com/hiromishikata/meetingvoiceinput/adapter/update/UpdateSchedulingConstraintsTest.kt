package com.hiromishikata.meetingvoiceinput.adapter.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.NetworkType
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UpdateSchedulingConstraintsTest {
    private lateinit var context: Context

    @Before
    fun initializeWorkManager() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
    }

    @Test
    fun periodicReleaseChecksRequireAConnectedNetwork() {
        UpdateScheduler.schedule(context)

        val work = WorkManager.getInstance(context).getWorkInfosForUniqueWork("release-update-check").get().single()
        assertEquals(NetworkType.CONNECTED, work.constraints.requiredNetworkType)
    }

    @Test
    fun immediateReleaseChecksRequireAConnectedNetwork() {
        UpdateScheduler.scheduleImmediateCheck(context)

        val work = WorkManager.getInstance(context).getWorkInfosByTag(UpdateCheckWorker::class.java.name).get().single()
        assertEquals(NetworkType.CONNECTED, work.constraints.requiredNetworkType)
    }
}
