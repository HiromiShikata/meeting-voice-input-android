package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RecognitionRestartPolicyTest {
    @Test
    fun shouldStartNewSessionCases() {
        val cases = arrayOf(
            RestartCase(true, false, true),
            RestartCase(true, true, false),
            RestartCase(false, false, false),
            RestartCase(false, true, false)
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                RecognitionRestartPolicy.shouldStartNewSession(case.active, case.restartAlreadyScheduled)
            )
        }
    }

    private data class RestartCase(
        val active: Boolean,
        val restartAlreadyScheduled: Boolean,
        val expected: Boolean
    )
}
