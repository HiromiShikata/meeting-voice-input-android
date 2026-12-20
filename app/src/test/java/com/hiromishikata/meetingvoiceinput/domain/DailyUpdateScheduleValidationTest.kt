package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert
import org.junit.Test

class DailyUpdateScheduleValidationTest {
    @Test
    fun acceptsOnlyValidUtcCheckTimes() {
        data class Case(val input: String, val expected: Boolean)
        val cases = arrayOf(
            Case("00:00", true),
            Case("23:59", true),
            Case("09:30", true),
            Case("11:00", true),
            Case("24:00", false),
            Case("12:60", false),
            Case("9:30", false),
            Case("", false),
            Case("1100", false),
            Case("ab:cd", false),
            Case("12:5", false),
            Case(" 09:30", false),
            Case("09:30 ", false),
            Case("-1:00", false)
        )

        cases.forEach { case ->
            Assert.assertEquals(case.expected, DailyUpdateSchedule.isValidCheckTimeUtc(case.input))
        }
    }
}
