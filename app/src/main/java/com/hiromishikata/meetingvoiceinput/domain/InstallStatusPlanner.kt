package com.hiromishikata.meetingvoiceinput.domain

enum class InstallSessionStatus {
    PENDING_USER_ACTION,
    SUCCESS,
    FAILURE,
}

enum class InstallStatusAction {
    START_CONFIRMATION,
    LOG_MISSING_CONFIRMATION,
    LOG_SUCCESS,
    LOG_FAILURE,
}

object InstallStatusPlanner {
    fun plan(status: InstallSessionStatus, hasConfirmationIntent: Boolean): InstallStatusAction = when (status) {
        InstallSessionStatus.PENDING_USER_ACTION -> if (hasConfirmationIntent) {
            InstallStatusAction.START_CONFIRMATION
        } else {
            InstallStatusAction.LOG_MISSING_CONFIRMATION
        }
        InstallSessionStatus.SUCCESS -> InstallStatusAction.LOG_SUCCESS
        InstallSessionStatus.FAILURE -> InstallStatusAction.LOG_FAILURE
    }
}
