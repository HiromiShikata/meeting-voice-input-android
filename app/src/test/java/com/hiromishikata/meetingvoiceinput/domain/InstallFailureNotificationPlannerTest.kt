package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class InstallFailureNotificationPlannerTest {
    @Test
    fun plansWhetherToNotifyForInstallResults() {
        data class Case(
            val result: ApkInstallResult,
            val expected: Boolean,
        )

        val cases = arrayOf(
            Case(Committed, false),
            Case(ApkStreamMissing("missing"), true),
            Case(WriteFailed("failed"), true),
        )

        cases.forEach { case ->
            assertEquals(case.expected, InstallFailureNotificationPlanner.shouldNotify(case.result))
        }
    }
}
