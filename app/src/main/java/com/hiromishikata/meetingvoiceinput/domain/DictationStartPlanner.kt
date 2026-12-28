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
    const val RECORDING_START_FAILURE = "Cannot start recording. Close other apps using the microphone, then try again."
    const val RECORDING_FAILURE = "Recording stopped because the microphone failed."

    fun buttonLabel(start: DictationStart): String = when (start) {
        DictationStart.START -> "🎙"
        DictationStart.MICROPHONE_NOT_ALLOWED -> "No mic access"
        DictationStart.RECOGNIZER_UNAVAILABLE -> "No recognizer"
    }

    fun explanation(start: DictationStart): String = when (start) {
        DictationStart.START -> ""
        DictationStart.MICROPHONE_NOT_ALLOWED -> "Voice input did not start: microphone permission is not allowed. Open Meeting Voice Input and tap the permission button."
        DictationStart.RECOGNIZER_UNAVAILABLE -> "Voice input did not start: this device has no speech recognition service available."
    }
}
