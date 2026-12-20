package com.hiromishikata.meetingvoiceinput.domain

/**
 * The speech service may end a session with an empty final result after it already reported the
 * text through partial results; the last partial text is then the recognized text.
 */
object RecognitionResultSelector {
    fun select(finalText: String, lastPartial: String): String = finalText.ifBlank { lastPartial }
}
