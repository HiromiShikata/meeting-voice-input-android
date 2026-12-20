package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class InstallResultPlannerTest {
    @Test
    fun plansActionsForInstallResults() {
        data class Case(
            val result: ApkInstallResult,
            val expected: InstallResultAction,
        )

        val cases = arrayOf(
            Case(Committed, InstallResultAction.NONE),
            Case(ApkStreamMissing("missing"), InstallResultAction.LOG_MISSING_APK_AND_RESCHEDULE_UPDATE),
            Case(WriteFailed("failed"), InstallResultAction.LOG_WRITE_FAILURE),
        )

        cases.forEach { case ->
            assertEquals(case.expected, InstallResultPlanner.plan(case.result))
        }
    }
}
