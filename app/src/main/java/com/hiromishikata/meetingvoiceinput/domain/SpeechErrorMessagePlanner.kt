package com.hiromishikata.meetingvoiceinput.domain

enum class SpeechFailure { NO_SPEECH, NETWORK, INSUFFICIENT_PERMISSIONS, OTHER }

object SpeechErrorMessagePlanner {
    fun messageFor(failure: SpeechFailure): String = when (failure) {
        SpeechFailure.NO_SPEECH -> "No speech was heard. Tap Speak and say one sentence."
        SpeechFailure.NETWORK -> "Speech recognition needs an internet connection. Check it, then tap Speak."
        SpeechFailure.INSUFFICIENT_PERMISSIONS -> "Microphone permission is missing. Allow it, then tap Speak."
        SpeechFailure.OTHER -> "Speech recognition failed. Tap Speak to try again."
    }

    fun failureFor(androidErrorCode: Int): SpeechFailure = when (androidErrorCode) {
        7, 6 -> SpeechFailure.NO_SPEECH
        2, 1, 4 -> SpeechFailure.NETWORK
        9 -> SpeechFailure.INSUFFICIENT_PERMISSIONS
        else -> SpeechFailure.OTHER
    }
}
