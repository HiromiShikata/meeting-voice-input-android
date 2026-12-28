package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationFlowTest {
    @Test
    fun startsWithOneRecreatedSession() {
        val actions = DictationFlow().start()

        assertEquals(listOf(DictationAction.StartSession(1, 0, true)), actions)
    }

    @Test
    fun insertsFinalTextThenStartsTheNextSessionWithoutRecreatingRecognizer() {
        val flow = DictationFlow()
        flow.start()

        assertEquals(
            listOf(DictationAction.Insert("first"), DictationAction.StartSession(2, 0, false)),
            flow.result(1, "first", 0)
        )
    }

    @Test
    fun segmentInsertsTextWithoutStartingANewSession() {
        val flow = DictationFlow()
        flow.start()

        assertEquals(listOf(DictationAction.Insert("segment")), flow.segment(1, "segment"))
    }

    @Test
    fun segmentUsesLatestPartialWithoutStartingANewSession() {
        val flow = DictationFlow()
        flow.start()
        flow.partial(1, "latest")

        assertEquals(listOf(DictationAction.Insert("latest")), flow.segment(1, null))
    }

    @Test
    fun ignoresRepeatedAndStaleTerminalCallbacks() {
        val flow = DictationFlow()
        flow.start()
        val first = flow.error(1, 11, 0)

        assertEquals(listOf(DictationAction.StartSession(2, 300, true)), first)
        assertTrue(flow.error(1, 8, 0).isEmpty())
        assertTrue(flow.result(99, "late", 0).isEmpty())
    }

    @Test
    fun ignoresLateErrorAfterResult() {
        val flow = DictationFlow()
        flow.start()

        assertEquals(
            listOf(DictationAction.Insert("first"), DictationAction.StartSession(2, 0, false)),
            flow.result(1, "first", 0)
        )
        assertTrue(flow.error(1, 11, 0).isEmpty())
    }

    @Test
    fun recreatesRecognizerOnlyForSpecifiedErrors() {
        val flow = DictationFlow()
        flow.start()
        val errors = listOf(5, 8, 11)

        errors.forEachIndexed { index, code ->
            val id = index + 1
            assertEquals(listOf(DictationAction.StartSession(id + 1, 300, true)), flow.error(id, code, 0))
        }
    }

    @Test
    fun stopFinishesCurrentInputAndWaitsForBacklogBeforeCompleting() {
        val flow = DictationFlow()
        flow.start()

        assertEquals(listOf(DictationAction.FinishInput(1)), flow.stop())
        assertTrue(flow.isStopping)
        assertEquals(
            listOf(DictationAction.Insert("done"), DictationAction.StartSession(2, 0, false)),
            flow.result(1, "done", 1)
        )
        flow.partial(2, "last")
        assertEquals(listOf(DictationAction.Insert("last"), DictationAction.Complete), flow.abort())
    }

    @Test
    fun stoppingWithoutBacklogCompletesAfterTerminalText() {
        val flow = DictationFlow()
        flow.start()
        flow.partial(1, "partial")
        flow.stop()

        assertEquals(listOf(DictationAction.Insert("final"), DictationAction.Complete), flow.result(1, "final", 0))
    }
}
