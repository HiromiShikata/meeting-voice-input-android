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
    private var utteranceEnded = false
    private var provisional: String? = null
    private var speechSinceProvisional = false
    private var lastSegmentText: String? = null
    private var started = false
    private var stoppingState = false

    val isStopping: Boolean
        get() = stoppingState

    fun start(): List<DictationAction> {
        started = true
        stoppingState = false
        latestPartial = ""
        utteranceEnded = false
        provisional = null
        speechSinceProvisional = false
        lastSegmentText = null
        return listOf(newSession(recreateRecognizer = true, delayMillis = 0))
    }

    fun partial(id: Int, text: String): List<DictationAction> {
        if (isCurrent(id) && text.isNotBlank()) {
            latestPartial = text
            provisional = null
            speechSinceProvisional = false
            lastSegmentText = null
        }
        return emptyList()
    }

    fun segment(id: Int, text: String?): List<DictationAction> {
        if (!isCurrent(id)) return emptyList()
        val oldProvisional = provisional
        val value = text?.takeIf { it.isNotBlank() } ?: latestPartial
        val actions = finalize(value)
        val fieldValue = value.ifBlank { oldProvisional.orEmpty() }
        if (fieldValue.isNotBlank()) lastSegmentText = fieldValue
        return actions
    }

    fun result(id: Int, text: String?, backlogBytes: Int): List<DictationAction> = terminal(id) {
        val value = text?.takeIf { it.isNotBlank() } ?: latestPartial
        val echo = provisional == null && latestPartial.isBlank() && value.isNotBlank() && value == lastSegmentText
        val actions = if (echo) {
            finalize(value)
            emptyList()
        } else {
            finalize(value)
        }
        if (stoppingState) {
            if (backlogBytes > 0) actions + newSession(recreateRecognizer = false, delayMillis = 0) else {
                started = false
                actions + DictationAction.Complete
            }
        } else {
            actions + newSession(recreateRecognizer = false, delayMillis = 0)
        }
    }

    fun error(id: Int, code: Int, backlogBytes: Int): List<DictationAction> = terminal(id) {
        val actions = if (latestPartial.isBlank()) emptyList() else listOf(DictationAction.Insert(latestPartial))
        latestPartial = ""
        utteranceEnded = false
        if (stoppingState) {
            if (backlogBytes > 0) actions + newSession(recreateRecognizer = false, delayMillis = 0) else {
                started = false
                actions + DictationAction.Complete
            }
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
        if (!isCurrent(id) || utteranceEnded) return emptyList()
        if (provisional != null && speechSinceProvisional) provisional = null
        utteranceEnded = true
        return listOf(DictationAction.AwaitSegment(id, SEGMENT_WAIT_MILLIS))
    }

    fun beginningOfSpeech(id: Int): List<DictationAction> {
        if (!isCurrent(id)) return emptyList()
        lastSegmentText = null
        if (utteranceEnded) {
            utteranceEnded = false
            val text = latestPartial
            latestPartial = ""
            return if (text.isBlank()) emptyList() else {
                provisional = text
                speechSinceProvisional = true
                listOf(DictationAction.Insert(text))
            }
        }
        if (provisional != null) speechSinceProvisional = true
        return emptyList()
    }

    fun segmentTimeout(id: Int): List<DictationAction> {
        if (!isCurrent(id) || !utteranceEnded) return emptyList()
        utteranceEnded = false
        val text = latestPartial
        latestPartial = ""
        return if (text.isBlank()) emptyList() else {
            provisional = text
            speechSinceProvisional = false
            listOf(DictationAction.Insert(text))
        }
    }

    fun abort(): List<DictationAction> {
        if (!started) return listOf(DictationAction.Complete)
        started = false
        terminalHandled = true
        val actions = if (latestPartial.isBlank()) emptyList() else listOf(DictationAction.Insert(latestPartial))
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
        latestPartial = ""
        utteranceEnded = false
        provisional = null
        speechSinceProvisional = false
        lastSegmentText = null
        return DictationAction.StartSession(currentId, delayMillis, recreateRecognizer)
    }

    private fun isCurrent(id: Int): Boolean = started && id == currentId

    private fun finalize(value: String): List<DictationAction> {
        latestPartial = ""
        utteranceEnded = false
        val oldProvisional = provisional
        provisional = null
        speechSinceProvisional = false
        if (oldProvisional != null) {
            return if (value.isBlank() || value == oldProvisional) emptyList() else listOf(DictationAction.Insert(value, replacePending = true))
        }
        return if (value.isBlank()) emptyList() else listOf(DictationAction.Insert(value))
    }

    private companion object {
        const val SEGMENT_WAIT_MILLIS = 2000L
    }
}
