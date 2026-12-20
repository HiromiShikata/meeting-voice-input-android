package com.hiromishikata.meetingvoiceinput.domain

enum class InstallResultAction {
    NONE,
    LOG_MISSING_APK_AND_RESCHEDULE_UPDATE,
    LOG_WRITE_FAILURE,
}

object InstallResultPlanner {
    fun plan(result: ApkInstallResult): InstallResultAction = when (result) {
        Committed -> InstallResultAction.NONE
        is ApkStreamMissing -> InstallResultAction.LOG_MISSING_APK_AND_RESCHEDULE_UPDATE
        is WriteFailed -> InstallResultAction.LOG_WRITE_FAILURE
    }
}
