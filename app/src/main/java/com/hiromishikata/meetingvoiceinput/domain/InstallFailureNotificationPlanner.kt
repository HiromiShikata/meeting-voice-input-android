package com.hiromishikata.meetingvoiceinput.domain

object InstallFailureNotificationPlanner {
    fun shouldNotify(result: ApkInstallResult): Boolean = when (result) {
        Committed -> false
        is ApkStreamMissing, is WriteFailed -> true
    }
}
