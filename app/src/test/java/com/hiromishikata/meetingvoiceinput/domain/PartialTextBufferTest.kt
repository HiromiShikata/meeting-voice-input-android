package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PartialTextBufferTest {
    @Test
    fun finalTextWinsAndTheBufferIsEmptied() {
        val buffer = PartialTextBuffer()
        buffer.update("Today")
        assertEquals("Today is sunny", buffer.takeForFinal("Today is sunny"))
        assertEquals("", buffer.takeOnStop())
    }

    @Test
    fun emptyFinalFallsBackToTheLatestPartial() {
        val buffer = PartialTextBuffer()
        buffer.update("Today")
        buffer.update("Today is")
        assertEquals("Today is", buffer.takeForFinal(""))
    }

    @Test
    fun stoppingReturnsThePendingPartialOnce() {
        val buffer = PartialTextBuffer()
        buffer.update("Today")
        assertEquals("Today", buffer.takeOnStop())
        assertEquals("", buffer.takeOnStop())
    }

    @Test
    fun blankPartialsAreIgnored() {
        val buffer = PartialTextBuffer()
        buffer.update("Today")
        buffer.update("  ")
        assertEquals("Today", buffer.takeOnStop())
    }
}
