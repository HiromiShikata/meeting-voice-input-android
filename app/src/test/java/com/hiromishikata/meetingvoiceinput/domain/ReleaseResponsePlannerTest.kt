package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseResponsePlannerTest {
    @Test
    fun planReturnsExpectedActionForEveryReleaseResponse() {
        data class ReleaseResponseCase(
            val code: Int,
            val hasStoredToken: Boolean,
            val expected: ReleaseResponseAction
        )

        val cases = listOf(
            ReleaseResponseCase(401, true, ReleaseResponseAction.SHOW_REJECTED_TOKEN),
            ReleaseResponseCase(403, true, ReleaseResponseAction.SHOW_REJECTED_TOKEN),
            ReleaseResponseCase(401, false, ReleaseResponseAction.CONTINUE),
            ReleaseResponseCase(403, false, ReleaseResponseAction.RETRY_LATER),
            ReleaseResponseCase(429, false, ReleaseResponseAction.RETRY_LATER),
            ReleaseResponseCase(429, true, ReleaseResponseAction.CONTINUE),
            ReleaseResponseCase(500, false, ReleaseResponseAction.CONTINUE),
            ReleaseResponseCase(500, true, ReleaseResponseAction.CONTINUE),
            ReleaseResponseCase(200, false, ReleaseResponseAction.CONTINUE),
            ReleaseResponseCase(200, true, ReleaseResponseAction.CONTINUE),
            ReleaseResponseCase(404, true, ReleaseResponseAction.CONTINUE)
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                ReleaseResponsePlanner.plan(case.code, case.hasStoredToken)
            )
        }
    }
}
