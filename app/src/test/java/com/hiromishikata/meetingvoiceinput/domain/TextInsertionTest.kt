package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TextInsertionTest {
    @Test
    fun insertsTextAtClampedAndNormalisedSelection() {
        data class Case(
            val existing: String,
            val start: Int,
            val end: Int,
            val inserted: String,
            val expected: InsertionResult
        )
        val cases = arrayOf(
            Case("hello", 1, 4, "i", InsertionResult("hio", 2)),
            Case("hello", 4, 1, "X", InsertionResult("hXo", 2)),
            Case("hello", -3, 99, "world", InsertionResult("world", 5)),
            Case("hello", 2, 2, "!", InsertionResult("he!llo", 3)),
            Case("hello", 5, 5, "!", InsertionResult("hello!", 6))
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                TextInsertion.insertAtSelection(case.existing, case.start, case.end, case.inserted)
            )
        }
    }
}
