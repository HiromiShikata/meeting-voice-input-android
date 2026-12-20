package com.hiromishikata.meetingvoiceinput.domain

/**
 * Holds the latest partial recognition text of the running session so that it is inserted when the
 * session ends without a usable final result, and never leaks into a later session.
 */
class PartialTextBuffer {
    private var latest = ""

    fun update(text: String) {
        if (text.isNotBlank()) latest = text
    }

    /** Text to insert for a final result; the buffer is emptied. */
    fun takeForFinal(finalText: String): String = RecognitionResultSelector.select(finalText, latest).also { latest = "" }

    /** Text to insert when the user stops dictation; the buffer is emptied. */
    fun takeOnStop(): String = latest.also { latest = "" }
}
