package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RecognitionResultSelectorTest {
    @Test
    fun usesTheFinalTextWhenPresent() {
        assertEquals("Hello Today", RecognitionResultSelector.select("Hello Today", "Hello"))
    }

    @Test
    fun fallsBackToTheLastPartialWhenTheFinalTextIsEmpty() {
        assertEquals("Hello Today is nice", RecognitionResultSelector.select("", "Hello Today is nice"))
    }

    @Test
    fun staysEmptyWhenNothingWasRecognized() {
        assertEquals("", RecognitionResultSelector.select("  ", ""))
    }
}
