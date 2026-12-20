package com.hiromishikata.meetingvoiceinput.domain

object RecognitionRestartPolicy {
    fun shouldStartNewSession(active: Boolean, restartAlreadyScheduled: Boolean): Boolean =
        active && !restartAlreadyScheduled
}
