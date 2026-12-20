package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DailyUpdateScheduleTest {
    @Test
    fun calculatesDelayToTheNextUtcOccurrence() {
        data class Case(val now: Long, val checkTime: String, val expectedDelay: Long)
        val cases = arrayOf(
            Case(1704106799000L, "11:00", 1000L),
            Case(1704106800000L, "11:00", 86_400_000L),
            Case(1704106801000L, "11:00", 86_399_000L),
            Case(1704106800000L, "00:00", 46_800_000L)
        )

        cases.forEach { case ->
            assertEquals(case.expectedDelay, DailyUpdateSchedule.delayMillisUntilNextCheck(case.now, case.checkTime))
        }
    }

    @Test
    fun exposesDefaultCheckTime() {
        assertEquals("11:00", DailyUpdateSchedule.DEFAULT_CHECK_TIME_UTC)
    }
}
