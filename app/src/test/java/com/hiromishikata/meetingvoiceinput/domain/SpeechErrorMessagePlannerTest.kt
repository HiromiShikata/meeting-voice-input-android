package com.hiromishikata.meetingvoiceinput.domain

import android.speech.SpeechRecognizer
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechErrorMessagePlannerTest {
    @Test
    fun mapsEverySpeechFailureCodeToItsUserMessage() {
        val cases = arrayOf(
            SpeechRecognizer.ERROR_NO_MATCH to (SpeechFailure.NO_SPEECH to "No speech was heard. Tap Speak and say one sentence."),
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT to (SpeechFailure.NO_SPEECH to "No speech was heard. Tap Speak and say one sentence."),
            SpeechRecognizer.ERROR_NETWORK to (SpeechFailure.NETWORK to "Speech recognition needs an internet connection. Check it, then tap Speak."),
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT to (SpeechFailure.NETWORK to "Speech recognition needs an internet connection. Check it, then tap Speak."),
            SpeechRecognizer.ERROR_SERVER to (SpeechFailure.NETWORK to "Speech recognition needs an internet connection. Check it, then tap Speak."),
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS to (SpeechFailure.INSUFFICIENT_PERMISSIONS to "Microphone permission is missing. Allow it, then tap Speak."),
            999 to (SpeechFailure.OTHER to "Speech recognition failed. Tap Speak to try again."),
        )

        cases.forEach { (errorCode, expected) ->
            assertEquals(expected.first, SpeechErrorMessagePlanner.failureFor(errorCode))
            assertEquals(expected.second, SpeechErrorMessagePlanner.messageFor(expected.first))
        }
    }
}
