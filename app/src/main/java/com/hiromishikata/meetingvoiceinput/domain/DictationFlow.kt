package com.hiromishikata.meetingvoiceinput.domain

sealed interface DictationAction {
    data class StartSession(val id: Int, val delayMillis: Long, val recreateRecognizer: Boolean) : DictationAction
    data class Insert(val text: String) : DictationAction
    data class FinishInput(val id: Int) : DictationAction
    data object Complete : DictationAction
}

class DictationFlow {
    private var nextId = 0
    private var currentId = 0
    private var terminalHandled = false
    private var latestPartial = ""
    private var started = false
    private var stoppingState = false

    val isStopping: Boolean
        get() = stoppingState

    fun start(): List<DictationAction> {
        started = true
        stoppingState = false
        latestPartial = ""
        return listOf(newSession(recreateRecognizer = true, delayMillis = 0))
    }

    fun partial(id: Int, text: String): List<DictationAction> {
        if (isCurrent(id) && text.isNotBlank()) latestPartial = text
        return emptyList()
    }

    fun segment(id: Int, text: String?): List<DictationAction> {
        if (!isCurrent(id)) return emptyList()
        val segmentText = text?.takeIf { it.isNotBlank() } ?: latestPartial
        latestPartial = ""
        return segmentText.takeIf { it.isNotBlank() }?.let { listOf(DictationAction.Insert(it)) } ?: emptyList()
    }

    fun result(id: Int, text: String?, backlogBytes: Int): List<DictationAction> = terminal(id) {
        val insert = text?.takeIf { it.isNotBlank() } ?: latestPartial
        latestPartial = ""
        if (stoppingState) {
            val actions = insertAction(insert)
            if (backlogBytes > 0) actions + newSession(recreateRecognizer = false, delayMillis = 0) else actions + DictationAction.Complete
        } else {
            insertAction(insert) + newSession(recreateRecognizer = false, delayMillis = 0)
        }
    }

    fun error(id: Int, code: Int, backlogBytes: Int): List<DictationAction> = terminal(id) {
        val actions = insertAction(latestPartial)
        latestPartial = ""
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

    fun abort(): List<DictationAction> {
        if (!started) return listOf(DictationAction.Complete)
        started = false
        terminalHandled = true
        val actions = insertAction(latestPartial)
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
        return DictationAction.StartSession(currentId, delayMillis, recreateRecognizer)
    }

    private fun isCurrent(id: Int): Boolean = started && id == currentId

    private fun insertAction(text: String): List<DictationAction> = text.takeIf { it.isNotBlank() }?.let { listOf(DictationAction.Insert(it)) } ?: emptyList()
}
