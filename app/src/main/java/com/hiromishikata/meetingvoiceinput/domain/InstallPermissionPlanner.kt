package com.hiromishikata.meetingvoiceinput.domain

enum class InstallPermissionAction {
    INSTALL_NOW,
    REQUEST_UNKNOWN_SOURCES_PERMISSION,
}

object InstallPermissionPlanner {
    fun plan(canRequestPackageInstalls: Boolean): InstallPermissionAction =
        if (canRequestPackageInstalls) {
            InstallPermissionAction.INSTALL_NOW
        } else {
            InstallPermissionAction.REQUEST_UNKNOWN_SOURCES_PERMISSION
        }
}
