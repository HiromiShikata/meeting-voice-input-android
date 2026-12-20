package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MainContentPaddingTest {
    @Test
    fun addsSystemBarInsetsToContentPadding() {
        data class Case(
            val leftInsetPx: Int,
            val topInsetPx: Int,
            val rightInsetPx: Int,
            val bottomInsetPx: Int,
            val expected: MainContentPadding,
        )
        val cases = arrayOf(
            Case(0, 0, 0, 0, MainContentPadding(32, 32, 32, 32)),
            Case(1, 2, 3, 4, MainContentPadding(33, 34, 35, 36)),
            Case(24, 48, 24, 80, MainContentPadding(56, 80, 56, 112)),
        )

        cases.forEach { case ->
            assertEquals(
                case.expected,
                MainContentPaddingCalculator.calculate(
                    case.leftInsetPx,
                    case.topInsetPx,
                    case.rightInsetPx,
                    case.bottomInsetPx,
                ),
            )
        }
    }
}
