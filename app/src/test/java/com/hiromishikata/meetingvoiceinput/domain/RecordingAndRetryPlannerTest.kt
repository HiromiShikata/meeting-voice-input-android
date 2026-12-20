package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.*
import org.junit.Test

class RecordingAndRetryPlannerTest {
    @Test
    fun plansRecordingStartCases() {
        data class Case(val recordAudioGranted: Boolean, val expected: RecordingStart)

        val cases = arrayOf(
            Case(true, RecordingStart.START),
            Case(false, RecordingStart.PERMISSION_MISSING)
        )

        cases.forEach { case ->
            assertEquals(case.expected, RecordingStartPlanner.plan(case.recordAudioGranted))
        }
    }

}
