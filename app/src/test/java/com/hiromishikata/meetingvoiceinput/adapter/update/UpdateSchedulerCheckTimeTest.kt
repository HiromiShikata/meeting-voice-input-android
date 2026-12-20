package com.hiromishikata.meetingvoiceinput.adapter.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import androidx.work.impl.WorkManagerImpl
import androidx.work.impl.model.WorkSpec
import androidx.work.testing.WorkManagerTestInitHelper
import com.hiromishikata.meetingvoiceinput.adapter.storage.UpdatePreferences
import com.hiromishikata.meetingvoiceinput.domain.DailyUpdateSchedule
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UpdateSchedulerCheckTimeTest {
    private lateinit var context: Context

    @Before
    fun initializeWorkManager() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
    }

    @Test
    fun savedUpdateCheckTimesScheduleTheNextRunAtTheSavedTime() {
        val workManager = WorkManager.getInstance(context)
        val formatter = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneOffset.UTC)
        val nowMillis0 = System.currentTimeMillis()
        val a = formatter.format(Instant.ofEpochMilli(nowMillis0 + 2 * 60 * 60 * 1000L))
        val b = formatter.format(Instant.ofEpochMilli(nowMillis0 + 5 * 60 * 60 * 1000L))
        val cases = listOf(
            "new time saved after an earlier one" to true,
            "app opened again with the same saved time" to false
        )

        cases.forEach { (caseName, changedAfterSimulation) ->
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME).result.get()
            workManager.pruneWork().result.get()
            val preferences = UpdatePreferences(context)

            if (changedAfterSimulation) {
                preferences.updateCheckTimeUtc = a
                UpdateScheduler.schedule(context)
                val workId = workManager.getWorkInfosForUniqueWork(UNIQUE_WORK_NAME).get().single().id.toString()
                val db: Any = WorkManagerImpl.getInstance(context).getWorkDatabase()
                val workSpecDao = db.javaClass.getMethod("workSpecDao").invoke(db)
                val workSpec = requireNotNull(
                    workSpecDao.javaClass.getMethod("getWorkSpec", String::class.java)
                        .invoke(workSpecDao, workId) as WorkSpec?
                )
                val helper = db.javaClass.getMethod("getOpenHelper").invoke(db)
                val sqlDb = helper.javaClass.getMethod("getWritableDatabase").invoke(helper)
                sqlDb.javaClass.getMethod("execSQL", String::class.java).invoke(
                    sqlDb,
                    "UPDATE WorkSpec SET last_enqueue_time = ${workSpec.lastEnqueueTime - NINETY_MINUTES_MILLIS}, initial_delay = ${workSpec.initialDelay + NINETY_MINUTES_MILLIS} WHERE id = '$workId'"
                )
                preferences.updateCheckTimeUtc = b
            } else {
                preferences.updateCheckTimeUtc = b
                UpdateScheduler.schedule(context)
                val workId = workManager.getWorkInfosForUniqueWork(UNIQUE_WORK_NAME).get().single().id.toString()
                val db: Any = WorkManagerImpl.getInstance(context).getWorkDatabase()
                val workSpecDao = db.javaClass.getMethod("workSpecDao").invoke(db)
                val workSpec = requireNotNull(
                    workSpecDao.javaClass.getMethod("getWorkSpec", String::class.java)
                        .invoke(workSpecDao, workId) as WorkSpec?
                )
                val helper = db.javaClass.getMethod("getOpenHelper").invoke(db)
                val sqlDb = helper.javaClass.getMethod("getWritableDatabase").invoke(helper)
                sqlDb.javaClass.getMethod("execSQL", String::class.java).invoke(
                    sqlDb,
                    "UPDATE WorkSpec SET last_enqueue_time = ${workSpec.lastEnqueueTime - NINETY_MINUTES_MILLIS}, initial_delay = ${workSpec.initialDelay + NINETY_MINUTES_MILLIS} WHERE id = '$workId'"
                )
            }

            val nowMillis = System.currentTimeMillis()
            UpdateScheduler.schedule(context)
            val work = workManager.getWorkInfosForUniqueWork(UNIQUE_WORK_NAME).get().single()
            val expectedNextRunMillis = nowMillis + DailyUpdateSchedule.delayMillisUntilNextCheck(nowMillis, b)
            val difference = abs(work.nextScheduleTimeMillis - expectedNextRunMillis)
            assertTrue(
                "$caseName: B=$b, expected=$expectedNextRunMillis, actual=${work.nextScheduleTimeMillis}",
                difference <= 60_000L
            )
            assertEquals(24 * 60 * 60 * 1000L, work.periodicityInfo?.repeatIntervalMillis)
        }
    }

    private companion object {
        const val UNIQUE_WORK_NAME = "release-update-check"
        const val NINETY_MINUTES_MILLIS = 90 * 60 * 1000L
    }
}
