package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationFlowAudioReplayTest {
    @Test
    fun anErrorReplaysOnceAndACompletedSessionEnablesReplayAgain() {
        val flow = DictationFlow()
        val firstSession = (flow.start().single() as DictationAction.StartSession).id

        assertTrue(flow.replaysAudioOnError(firstSession))
        flow.partial(firstSession, "A B")
        val replayActions = flow.error(firstSession, 2, 0)
        val replaySession = (replayActions.single() as DictationAction.StartSession).id

        assertFalse(flow.replaysAudioOnError(replaySession))
        flow.partial(replaySession, "A B C")
        val nextActions = flow.result(replaySession, "A B C", 0)
        val nextSession = (nextActions.single { it is DictationAction.StartSession } as DictationAction.StartSession).id

        assertTrue(flow.replaysAudioOnError(nextSession))
        assertEquals(emptyList<DictationAction.Insert>(), flow.error(nextSession, 2, 0).filterIsInstance<DictationAction.Insert>())
    }

    @Test
    fun aReplayedErrorInsertsItsLatestPartialAndDoesNotInsertTheKeptPartialTwice() {
        val flow = DictationFlow()
        val firstSession = (flow.start().single() as DictationAction.StartSession).id
        flow.partial(firstSession, "A B")
        val replaySession = (flow.error(firstSession, 2, 0).single() as DictationAction.StartSession).id

        val actions = flow.error(replaySession, 2, 0)

        assertEquals(listOf(DictationAction.Insert("A B")), actions.filterIsInstance<DictationAction.Insert>())
        assertEquals(emptyList<DictationAction.Insert>(), flow.abort().filterIsInstance<DictationAction.Insert>())
    }

    @Test
    fun abortingBeforeTheReplayProducesTextUsesTheKeptPartialAsFallback() {
        val flow = DictationFlow()
        val firstSession = (flow.start().single() as DictationAction.StartSession).id
        flow.partial(firstSession, "A B")
        flow.error(firstSession, 2, 0)

        assertEquals(listOf(DictationAction.Insert("A B")), flow.abort().filterIsInstance<DictationAction.Insert>())
    }

    @Test
    fun aSegmentInsertedDuringReplayAllowsThatSessionToReplayAgainWithoutTheKeptPartial() {
        val flow = DictationFlow()
        val firstSession = (flow.start().single() as DictationAction.StartSession).id
        flow.partial(firstSession, "A B")
        val replaySession = (flow.error(firstSession, 2, 0).single() as DictationAction.StartSession).id

        flow.partial(replaySession, "A B C")
        assertEquals(listOf(DictationAction.Insert("A B C")), flow.segment(replaySession, null))

        assertTrue(flow.replaysAudioOnError(replaySession))
        assertEquals(emptyList<DictationAction.Insert>(), flow.error(replaySession, 2, 0).filterIsInstance<DictationAction.Insert>())
    }

    @Test
    fun aProvisionalInsertDuringReplayAllowsThatSessionToReplayAgainWithoutTheKeptPartial() {
        val flow = DictationFlow()
        val firstSession = (flow.start().single() as DictationAction.StartSession).id
        flow.partial(firstSession, "A B")
        val replaySession = (flow.error(firstSession, 2, 0).single() as DictationAction.StartSession).id

        flow.partial(replaySession, "A B C")
        flow.endOfSpeech(replaySession)
        assertEquals(listOf(DictationAction.Insert("A B C")), flow.beginningOfSpeech(replaySession))

        assertTrue(flow.replaysAudioOnError(replaySession))
        assertEquals(emptyList<DictationAction.Insert>(), flow.error(replaySession, 2, 0).filterIsInstance<DictationAction.Insert>())
    }

    @Test
    fun aSegmentTimeoutInsertDuringReplayAllowsThatSessionToReplayAgainWithoutTheKeptPartial() {
        val flow = DictationFlow()
        val firstSession = (flow.start().single() as DictationAction.StartSession).id
        flow.partial(firstSession, "A B")
        val replaySession = (flow.error(firstSession, 2, 0).single() as DictationAction.StartSession).id

        flow.partial(replaySession, "A B C")
        flow.endOfSpeech(replaySession)
        assertEquals(listOf(DictationAction.Insert("A B C")), flow.segmentTimeout(replaySession))

        assertTrue(flow.replaysAudioOnError(replaySession))
        assertEquals(emptyList<DictationAction.Insert>(), flow.error(replaySession, 2, 0).filterIsInstance<DictationAction.Insert>())
    }
}
