package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseResponsePlannerTest {
    @Test
    fun planReturnsExpectedActionForEveryReleaseResponse() {
        data class ReleaseResponseCase(
            val code: Int,
            val hasStoredToken: Boolean,
            val isImmediate: Boolean,
            val expected: ReleaseResponseAction
        )

        val cases = listOf(
            ReleaseResponseCase(403, false, true, ReleaseResponseAction.RETRY_LATER),
            ReleaseResponseCase(429, false, true, ReleaseResponseAction.RETRY_LATER),
            ReleaseResponseCase(403, false, false, ReleaseResponseAction.CONTINUE),
            ReleaseResponseCase(429, false, false, ReleaseResponseAction.CONTINUE),
            ReleaseResponseCase(401, false, true, ReleaseResponseAction.CONTINUE),
            ReleaseResponseCase(403, true, true, ReleaseResponseAction.SHOW_REJECTED_TOKEN),
            ReleaseResponseCase(401, true, true, ReleaseResponseAction.SHOW_REJECTED_TOKEN),
            ReleaseResponseCase(403, true, false, ReleaseResponseAction.SHOW_REJECTED_TOKEN),
            ReleaseResponseCase(429, true, true, ReleaseResponseAction.CONTINUE),
            ReleaseResponseCase(200, false, true, ReleaseResponseAction.CONTINUE),
            ReleaseResponseCase(200, true, false, ReleaseResponseAction.CONTINUE),
            ReleaseResponseCase(500, true, true, ReleaseResponseAction.CONTINUE)
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                ReleaseResponsePlanner.plan(case.code, case.hasStoredToken, case.isImmediate)
            )
        }
    }
}
