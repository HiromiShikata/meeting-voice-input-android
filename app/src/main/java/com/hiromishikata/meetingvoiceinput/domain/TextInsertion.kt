package com.hiromishikata.meetingvoiceinput.domain

data class InsertionResult(val text: String, val selection: Int)
object TextInsertion {
    fun insertAtSelection(existing: String, selectionStart: Int, selectionEnd: Int, inserted: String): InsertionResult {
        val start = selectionStart.coerceIn(0, existing.length)
        val end = selectionEnd.coerceIn(0, existing.length)
        val lower = minOf(start, end)
        val upper = maxOf(start, end)
        return InsertionResult(existing.substring(0, lower) + inserted + existing.substring(upper), lower + inserted.length)
    }
}
