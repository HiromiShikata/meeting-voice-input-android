package com.hiromishikata.meetingvoiceinput.domain

sealed interface DictationAction {
    data class StartSession(val id: Int, val delayMillis: Long, val recreateRecognizer: Boolean) : DictationAction
    data class Insert(val text: String, val replacePending: Boolean = false) : DictationAction
    data class FinishInput(val id: Int) : DictationAction
    data class AwaitSegment(val id: Int, val delayMillis: Long) : DictationAction
    data object Complete : DictationAction
}

class DictationFlow {
    private var nextId = 0
    private var currentId = 0
    private var terminalHandled = false
    private var latestPartial = ""
    private var committedText = ""
    private var utteranceEnded = false
    private var segmentSeen = false
    private var started = false
    private var stoppingState = false
    private var pendingReplacement = false
    private var awaitingNextUtterance = false

    val isStopping: Boolean
        get() = stoppingState

    fun start(): List<DictationAction> {
        started = true
        stoppingState = false
        latestPartial = ""
        committedText = ""
        utteranceEnded = false
        segmentSeen = false
        return listOf(newSession(recreateRecognizer = true, delayMillis = 0))
    }

    fun partial(id: Int, text: String): List<DictationAction> {
        if (isCurrent(id) && text.isNotBlank()) {
            if (awaitingNextUtterance) {
                committedText = ""
                pendingReplacement = false
                awaitingNextUtterance = false
                segmentSeen = false
            }
            latestPartial = text
        }
        return emptyList()
    }

    fun segment(id: Int, text: String?): List<DictationAction> {
        if (!isCurrent(id)) return emptyList()
        segmentSeen = true
        utteranceEnded = false
        val segmentText = text?.takeIf { it.isNotBlank() } ?: latestPartial
        latestPartial = ""
        awaitingNextUtterance = false
        if (pendingReplacement) {
            pendingReplacement = false
            return if (segmentText == committedText) emptyList() else listOf(DictationAction.Insert(segmentText, replacePending = true))
        }
        return insertUncommitted(segmentText)
    }

    fun result(id: Int, text: String?, backlogBytes: Int): List<DictationAction> = terminal(id) {
        val insert = text?.takeIf { it.isNotBlank() } ?: latestPartial
        latestPartial = ""
        utteranceEnded = false
        if (stoppingState) {
            val actions = insertUncommitted(insert)
            if (backlogBytes > 0) actions + newSession(recreateRecognizer = false, delayMillis = 0) else actions + DictationAction.Complete
        } else {
            insertUncommitted(insert) + newSession(recreateRecognizer = false, delayMillis = 0)
        }
    }

    fun error(id: Int, code: Int, backlogBytes: Int): List<DictationAction> = terminal(id) {
        val actions = insertUncommitted(latestPartial)
        latestPartial = ""
        utteranceEnded = false
        if (stoppingState) {
            if (backlogBytes > 0) actions + newSession(recreateRecognizer = false, delayMillis = 0) else actions + DictationAction.Complete
        } else {
            actions + newSession(recreateRecognizer = code == 5 || code == 8 || code == 11, delayMillis = 300)
        }
    }

    fun stop(): List<DictationAction> {
        if (!started || stoppingState || terminalHandled) return emptyList()
        stoppingState = true
        return listOf(DictationAction.FinishInput(currentId))
    }

    fun endOfSpeech(id: Int): List<DictationAction> {
        if (!isCurrent(id) || segmentSeen || utteranceEnded) return emptyList()
        utteranceEnded = true
        return listOf(DictationAction.AwaitSegment(id, SEGMENT_WAIT_MILLIS))
    }

    fun beginningOfSpeech(id: Int): List<DictationAction> {
        if (!isCurrent(id) || !utteranceEnded) return emptyList()
        return commitEndedUtterance(false)
    }

    fun segmentTimeout(id: Int): List<DictationAction> {
        if (!isCurrent(id) || !utteranceEnded || segmentSeen) return emptyList()
        return commitEndedUtterance(true)
    }

    fun abort(): List<DictationAction> {
        if (!started) return listOf(DictationAction.Complete)
        started = false
        terminalHandled = true
        val actions = insertUncommitted(latestPartial)
        latestPartial = ""
        return actions + DictationAction.Complete
    }

    private fun terminal(id: Int, action: () -> List<DictationAction>): List<DictationAction> {
        if (!isCurrent(id) || terminalHandled) return emptyList()
        terminalHandled = true
        return action()
    }

    private fun newSession(recreateRecognizer: Boolean, delayMillis: Long): DictationAction.StartSession {
        nextId += 1
        currentId = nextId
        terminalHandled = false
        segmentSeen = false
        utteranceEnded = false
        return DictationAction.StartSession(currentId, delayMillis, recreateRecognizer)
    }

    private fun isCurrent(id: Int): Boolean = started && id == currentId

    private fun insertUncommitted(text: String): List<DictationAction> {
        if (text.isBlank() || text == committedText) return emptyList()
        committedText = text
        return listOf(DictationAction.Insert(text))
    }

    private fun commitEndedUtterance(pendingInsert: Boolean): List<DictationAction> {
        utteranceEnded = false
        val text = latestPartial
        val actions = insertUncommitted(text)
        pendingReplacement = pendingInsert && actions.isNotEmpty()
        awaitingNextUtterance = actions.isNotEmpty()
        latestPartial = ""
        return actions
    }

    private companion object {
        const val SEGMENT_WAIT_MILLIS = 2000L
    }
}
