package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class VersionPolicyTest {
    @Test
    fun evaluatesUpdateRequirement() {
        data class Case(val installed: Int, val minimum: Int?, val expected: Boolean)
        val cases = arrayOf(
            Case(10, null, false),
            Case(10, 10, false),
            Case(10, 11, true),
            Case(10, 9, false)
        )

        cases.forEach { case ->
            assertEquals(case.expected, VersionPolicy.isUpdateRequired(case.installed, case.minimum))
        }
    }
}
