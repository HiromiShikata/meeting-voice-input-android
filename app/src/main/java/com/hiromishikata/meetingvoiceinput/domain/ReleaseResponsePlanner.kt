package com.hiromishikata.meetingvoiceinput.domain

enum class ReleaseResponseAction { RETRY_LATER, SHOW_REJECTED_TOKEN, CONTINUE }

object ReleaseResponsePlanner {
    fun plan(code: Int, hasStoredToken: Boolean, isImmediate: Boolean): ReleaseResponseAction = when {
        hasStoredToken && (code == 401 || code == 403) -> ReleaseResponseAction.SHOW_REJECTED_TOKEN
        !hasStoredToken && isImmediate && (code == 403 || code == 429) -> ReleaseResponseAction.RETRY_LATER
        else -> ReleaseResponseAction.CONTINUE
    }
}
