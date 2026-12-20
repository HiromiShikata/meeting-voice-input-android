package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class InstallStatusPlannerTest {
    @Test
    fun plansInstallStatusActionForSessionStatusAndConfirmationIntent() {
        data class Case(
            val status: InstallSessionStatus,
            val hasConfirmationIntent: Boolean,
            val expected: InstallStatusAction,
        )

        val cases = arrayOf(
            Case(
                InstallSessionStatus.PENDING_USER_ACTION,
                true,
                InstallStatusAction.START_CONFIRMATION,
            ),
            Case(
                InstallSessionStatus.PENDING_USER_ACTION,
                false,
                InstallStatusAction.LOG_MISSING_CONFIRMATION,
            ),
            Case(InstallSessionStatus.SUCCESS, false, InstallStatusAction.LOG_SUCCESS),
            Case(InstallSessionStatus.SUCCESS, true, InstallStatusAction.LOG_SUCCESS),
            Case(InstallSessionStatus.FAILURE, false, InstallStatusAction.LOG_FAILURE),
            Case(InstallSessionStatus.FAILURE, true, InstallStatusAction.LOG_FAILURE),
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                InstallStatusPlanner.plan(case.status, case.hasConfirmationIntent),
            )
        }
    }
}
