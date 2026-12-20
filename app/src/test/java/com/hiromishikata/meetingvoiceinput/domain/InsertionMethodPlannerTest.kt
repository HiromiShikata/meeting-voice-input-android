package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.*
import org.junit.Test

class InsertionMethodPlannerTest {
    @Test
    fun plansInsertionMethodCases() {
        data class Case(
            val hasFocus: Boolean,
            val setText: Boolean,
            val paste: Boolean?,
            val expected: InsertionMethod
        )

        val cases = arrayOf(
            Case(false, true, null, InsertionMethod.NO_FOCUSED_FIELD),
            Case(false, false, null, InsertionMethod.NO_FOCUSED_FIELD),
            Case(true, true, null, InsertionMethod.SET_TEXT),
            Case(true, false, true, InsertionMethod.PASTE_DICTATED_TEXT),
            Case(true, false, false, InsertionMethod.FAILED),
            Case(true, false, null, InsertionMethod.FAILED)
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                InsertionMethodPlanner.plan(case.hasFocus, case.setText, case.paste)
            )
        }
    }
}
