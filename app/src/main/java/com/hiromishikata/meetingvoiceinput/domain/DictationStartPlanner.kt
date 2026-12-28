package com.hiromishikata.meetingvoiceinput.domain

enum class DictationStart { START, MICROPHONE_NOT_ALLOWED, RECOGNIZER_UNAVAILABLE }

object DictationStartPlanner {
    fun plan(microphoneAllowed: Boolean, recognizerAvailable: Boolean): DictationStart = when {
        !microphoneAllowed -> DictationStart.MICROPHONE_NOT_ALLOWED
        !recognizerAvailable -> DictationStart.RECOGNIZER_UNAVAILABLE
        else -> DictationStart.START
    }
}

object DictationStartMessages {
    const val RECORDING_START_FAILURE = "Cannot record. Close other apps using the mic, then retry."
    const val RECORDING_FAILURE = "Recording stopped: the microphone failed."

    fun buttonLabel(start: DictationStart): String = when (start) {
        DictationStart.START -> "🎙"
        DictationStart.MICROPHONE_NOT_ALLOWED -> "No mic access"
        DictationStart.RECOGNIZER_UNAVAILABLE -> "No recognizer"
    }

    fun explanation(start: DictationStart): String = when (start) {
        DictationStart.START -> ""
        DictationStart.MICROPHONE_NOT_ALLOWED -> "Microphone not allowed. Allow it in Meeting Voice Input."
        DictationStart.RECOGNIZER_UNAVAILABLE -> "No speech recognition service on this device."
    }
}
