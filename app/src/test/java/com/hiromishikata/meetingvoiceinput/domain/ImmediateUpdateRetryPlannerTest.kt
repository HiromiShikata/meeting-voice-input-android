package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.*
import org.junit.Test

class ImmediateUpdateRetryPlannerTest {
    @Test
    fun plansImmediateUpdateRetryCases() {
        data class Case(
            val isImmediate: Boolean,
            val networkError: Boolean,
            val attempts: Int,
            val expected: ImmediateUpdateRetry
        )

        val cases = arrayOf(
            Case(false, false, 0, ImmediateUpdateRetry.GIVE_UP),
            Case(false, true, 0, ImmediateUpdateRetry.GIVE_UP),
            Case(false, true, 3, ImmediateUpdateRetry.GIVE_UP),
            Case(true, false, 0, ImmediateUpdateRetry.GIVE_UP),
            Case(true, false, 7, ImmediateUpdateRetry.GIVE_UP),
            Case(true, true, 0, ImmediateUpdateRetry.RETRY),
            Case(true, true, 1, ImmediateUpdateRetry.RETRY),
            Case(true, true, 2, ImmediateUpdateRetry.RETRY),
            Case(true, true, 3, ImmediateUpdateRetry.GIVE_UP),
            Case(true, true, 4, ImmediateUpdateRetry.GIVE_UP),
            Case(true, true, 7, ImmediateUpdateRetry.GIVE_UP)
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                ImmediateUpdateRetryPlanner.plan(case.isImmediate, case.networkError, case.attempts)
            )
        }
    }
}
