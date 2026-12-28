package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DictationStartPlannerTest {
    @Test
    fun plansTheStartOutcomeForEveryCombination() {
        val cases = listOf(
            Triple(true, true, DictationStart.START),
            Triple(false, true, DictationStart.MICROPHONE_NOT_ALLOWED),
            Triple(true, false, DictationStart.RECOGNIZER_UNAVAILABLE),
            Triple(false, false, DictationStart.MICROPHONE_NOT_ALLOWED),
        )
        cases.forEach { (microphoneAllowed, recognizerAvailable, expected) ->
            assertEquals(
                "microphone=$microphoneAllowed recognizer=$recognizerAvailable",
                expected,
                DictationStartPlanner.plan(microphoneAllowed, recognizerAvailable),
            )
        }
    }

    @Test
    fun explainsEveryProblemOutcomeAndLeavesSuccessSilent() {
        val cases = listOf(
            Triple(DictationStart.START, "🎙", ""),
            Triple(DictationStart.MICROPHONE_NOT_ALLOWED, "No mic access", "Microphone not allowed. Allow it in Meeting Voice Input."),
            Triple(DictationStart.RECOGNIZER_UNAVAILABLE, "No recognizer", "No speech recognition service on this device."),
        )
        cases.forEach { (start, label, explanation) ->
            assertEquals(label, DictationStartMessages.buttonLabel(start))
            assertEquals(explanation, DictationStartMessages.explanation(start))
        }
    }
}
