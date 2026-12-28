package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertTrue
import org.junit.Test

class DictationCallbackOrderTest {
    private sealed interface Callback {
        data class Partial(val text: String) : Callback
        data object EndOfSpeech : Callback
        data object BeginningOfSpeech : Callback
        data object SegmentTimeout : Callback
        data class Segment(val text: String?) : Callback
        data class Result(val text: String?, val backlogBytes: Int = 0) : Callback
        data object Error : Callback
        data object EndOfSegmentedSession : Callback
        data object Stop : Callback
        data object Abort : Callback
        data class Old(val callback: Callback, val id: Int) : Callback
    }

    private data class Row(
        val name: String,
        val actions: List<Callback>,
        val expectedText: String,
        val expectedCursor: Int,
        val expectedNewSessions: Int
    )

    private class SimulatedField(initialText: String = "", initialCursor: Int = 0) {
        var text = initialText
        var cursor = initialCursor
        private var pendingStart = initialCursor
        private var pendingEnd = initialCursor

        fun insert(action: DictationAction.Insert) {
            val result = if (action.replacePending) {
                TextInsertion.insertAtSelection(text, pendingStart, pendingEnd, action.text)
            } else {
                TextInsertion.insertAtSelection(text, cursor, cursor, action.text)
            }
            text = result.text
            cursor = result.selection
            pendingStart = result.selection - action.text.length
            pendingEnd = result.selection
        }
    }

    @Test
    fun appliesEveryRecognizerCallbackOrderWithoutLossOrDuplication() {
        val rows = arrayOf(
            Row("partial-eos-segment", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.Segment("a")), "a", 1, 0),
            Row("partial-eos-segment-replacement", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.Segment("A")), "A", 1, 0),
            Row("partial-eos-timeout-segment", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.SegmentTimeout, Callback.Segment("a")), "a", 1, 0),
            Row("partial-eos-timeout-segment-replacement", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.SegmentTimeout, Callback.Segment("A")), "A", 1, 0),
            Row("two-utterances-with-beginning", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.BeginningOfSpeech, Callback.Segment("a"), Callback.Partial("b"), Callback.EndOfSpeech, Callback.Segment("b")), "ab", 2, 0),
            Row("two-utterances-with-beginning-replacement", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.BeginningOfSpeech, Callback.Segment("A"), Callback.Partial("b"), Callback.EndOfSpeech, Callback.Segment("b")), "Ab", 2, 0),
            Row("identical-utterances", listOf(Callback.Partial("y"), Callback.EndOfSpeech, Callback.Segment("y"), Callback.BeginningOfSpeech, Callback.Partial("y"), Callback.EndOfSpeech, Callback.Segment("y")), "yy", 2, 0),
            Row("segments-without-partials", listOf(Callback.Segment("y"), Callback.Segment("y")), "yy", 2, 0),
            Row("two-timeout-utterances", listOf(Callback.Partial("y"), Callback.EndOfSpeech, Callback.SegmentTimeout, Callback.BeginningOfSpeech, Callback.Partial("y"), Callback.EndOfSpeech, Callback.SegmentTimeout), "yy", 2, 0),
            Row("two-timeout-utterances-without-beginning", listOf(Callback.Partial("y"), Callback.EndOfSpeech, Callback.SegmentTimeout, Callback.Partial("y"), Callback.EndOfSpeech, Callback.SegmentTimeout), "yy", 2, 0),
            Row("segment-then-timeout", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.Segment("a"), Callback.BeginningOfSpeech, Callback.Partial("b"), Callback.EndOfSpeech, Callback.SegmentTimeout), "ab", 2, 0),
            Row("late-segment-replaces-timeout", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.Segment("a"), Callback.BeginningOfSpeech, Callback.Partial("b"), Callback.EndOfSpeech, Callback.SegmentTimeout, Callback.Segment("B")), "aB", 2, 0),
            Row("beginning-after-timeout", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.SegmentTimeout, Callback.BeginningOfSpeech, Callback.EndOfSpeech, Callback.Segment("b")), "ab", 2, 0),
            Row("null-segment-uses-partial", listOf(Callback.Partial("a"), Callback.Segment(null)), "a", 1, 0),
            Row("null-segment-without-partial", listOf(Callback.Segment(null)), "", 0, 0),
            Row("segment-before-end-of-speech", listOf(Callback.Partial("a"), Callback.Segment("a"), Callback.EndOfSpeech, Callback.SegmentTimeout), "a", 1, 0),
            Row("end-of-segmented-session", listOf(Callback.Partial("a"), Callback.Segment("a"), Callback.EndOfSegmentedSession), "a", 1, 1),
            Row("result-after-segment", listOf(Callback.Partial("a"), Callback.Segment("a"), Callback.Result("a")), "a", 1, 1),
            Row("second-segment-after-partial", listOf(Callback.Partial("a"), Callback.Segment("a"), Callback.Partial("b"), Callback.EndOfSegmentedSession), "ab", 2, 1),
            Row("error-after-segment", listOf(Callback.Partial("a"), Callback.Segment("a"), Callback.Error), "a", 1, 1),
            Row("error-after-partial", listOf(Callback.Partial("a"), Callback.Error), "a", 1, 1),
            Row("timeout-then-error", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.SegmentTimeout, Callback.Error), "a", 1, 1),
            Row("timeout-then-end-of-segmented-session", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.SegmentTimeout, Callback.EndOfSegmentedSession), "a", 1, 1),
            Row("fallback-result", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.Result("a")), "a", 1, 1),
            Row("fallback-result-replacement", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.Result("A")), "A", 1, 1),
            Row("fallback-null-result", listOf(Callback.Partial("a"), Callback.Result(null)), "a", 1, 1),
            Row("fallback-timeout-result", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.SegmentTimeout, Callback.Result("a")), "a", 1, 1),
            Row("fallback-timeout-result-replacement", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.SegmentTimeout, Callback.Result("A")), "A", 1, 1),
            Row("fallback-timeout-null-result", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.SegmentTimeout, Callback.Result(null)), "a", 1, 1),
            Row("identical-fallback-results", listOf(Callback.Result("y"), Callback.Result("y")), "yy", 2, 2),
            Row("identical-fallback-results-with-partials", listOf(Callback.Partial("y"), Callback.EndOfSpeech, Callback.Result("y"), Callback.Partial("y"), Callback.EndOfSpeech, Callback.Result("y")), "yy", 2, 2),
            Row("same-partial-and-result-across-sessions", listOf(Callback.Partial("y"), Callback.Result("y"), Callback.Partial("y"), Callback.Result("y")), "yy", 2, 2),
            Row("empty-fallback-result", listOf(Callback.Result("")), "", 0, 1),
            Row("stop-final-result", listOf(Callback.Partial("a"), Callback.Stop, Callback.Result("A")), "A", 1, 0),
            Row("stop-abort", listOf(Callback.Partial("a"), Callback.Stop, Callback.Abort), "a", 1, 0),
            Row("stop-with-backlog", listOf(Callback.Partial("a"), Callback.Stop, Callback.Result("a", 1), Callback.Partial("b"), Callback.Result("b")), "ab", 2, 1),
            Row("stop-after-segment", listOf(Callback.Partial("a"), Callback.Segment("a"), Callback.Stop, Callback.Result(null)), "a", 1, 0),
            Row("stop-error", listOf(Callback.Partial("a"), Callback.Stop, Callback.Error), "a", 1, 0),
            Row("stop-abort-ignores-late-callbacks", listOf(Callback.Partial("a"), Callback.Stop, Callback.Abort, Callback.Old(Callback.Segment("a"), 1), Callback.Old(Callback.Partial("z"), 1), Callback.Old(Callback.EndOfSpeech, 1), Callback.Old(Callback.SegmentTimeout, 1), Callback.Old(Callback.Result("z"), 1)), "a", 1, 0),
            Row("stop-result-ignores-late-callbacks", listOf(Callback.Partial("a"), Callback.Stop, Callback.Result("a"), Callback.Old(Callback.Segment("z"), 1), Callback.Old(Callback.Result("z"), 1), Callback.Old(Callback.EndOfSpeech, 1), Callback.Old(Callback.SegmentTimeout, 1)), "a", 1, 0),
            Row("old-session-callbacks", listOf(Callback.Result("a"), Callback.Old(Callback.Partial("x"), 1), Callback.Old(Callback.Segment("x"), 1), Callback.Old(Callback.EndOfSpeech, 1), Callback.Old(Callback.SegmentTimeout, 1), Callback.Old(Callback.Result("x"), 1), Callback.Old(Callback.Error, 1)), "a", 1, 1),
            Row("old-session-result-after-error", listOf(Callback.Partial("a"), Callback.Error, Callback.Old(Callback.Result("a"), 1)), "a", 1, 1),
            Row("cursor-insertion", listOf(Callback.Partial("a"), Callback.EndOfSpeech, Callback.Result("A")), "XAY", 2, 1)
        )

        val failures = mutableListOf<String>()
        rows.forEach { row ->
            val initialText = if (row.name == "cursor-insertion") "XY" else ""
            val initialCursor = if (row.name == "cursor-insertion") 1 else 0
            val field = SimulatedField(initialText, initialCursor)
            val flow = DictationFlow()
            var sessionId = 0
            var newSessions = 0
            var complete = false
            flow.start().forEach { action ->
                if (action is DictationAction.StartSession) sessionId = action.id
            }

            fun apply(actions: List<DictationAction>) {
                actions.forEach { action ->
                    when (action) {
                        is DictationAction.Insert -> field.insert(action)
                        is DictationAction.StartSession -> {
                            sessionId = action.id
                            newSessions += 1
                        }
                        DictationAction.Complete -> complete = true
                        else -> Unit
                    }
                }
            }

            fun invoke(callback: Callback, id: Int) {
                if (complete) return
                if (callback is Callback.Old) {
                    invoke(callback.callback, callback.id)
                    return
                }
                val actions = when (callback) {
                    is Callback.Partial -> flow.partial(id, callback.text)
                    Callback.EndOfSpeech -> flow.endOfSpeech(id)
                    Callback.BeginningOfSpeech -> flow.beginningOfSpeech(id)
                    Callback.SegmentTimeout -> flow.segmentTimeout(id)
                    is Callback.Segment -> flow.segment(id, callback.text)
                    is Callback.Result -> flow.result(id, callback.text, callback.backlogBytes)
                    Callback.Error -> flow.error(id, 7, 0)
                    Callback.EndOfSegmentedSession -> flow.result(id, null, 0)
                    Callback.Stop -> flow.stop()
                    Callback.Abort -> flow.abort()
                    is Callback.Old -> emptyList()
                }
                apply(actions)
            }

            row.actions.forEach { callback -> invoke(callback, sessionId) }
            val actual = "text=${field.text}, cursor=${field.cursor}, newSessions=$newSessions, complete=$complete"
            val expected = "text=${row.expectedText}, cursor=${row.expectedCursor}, newSessions=${row.expectedNewSessions}"
            if (field.text != row.expectedText || field.cursor != row.expectedCursor || newSessions != row.expectedNewSessions) {
                failures += "${row.name}: expected $expected but was $actual"
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
