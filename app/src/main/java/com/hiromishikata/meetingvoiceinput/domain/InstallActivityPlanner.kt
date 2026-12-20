package com.hiromishikata.meetingvoiceinput.domain

enum class InstallActivityAction {
    OPEN_UNKNOWN_SOURCES_SETTINGS,
    FINISH_UNKNOWN_SOURCES_DECLINED,
    INSTALL_APK,
    FINISH_MISSING_APK_URI,
}

object InstallActivityPlanner {
    fun plan(
        canRequestPackageInstalls: Boolean,
        awaitingUnknownSourcesReturn: Boolean,
        hasApkUri: Boolean,
    ): InstallActivityAction = if (!canRequestPackageInstalls) {
        if (awaitingUnknownSourcesReturn) {
            InstallActivityAction.FINISH_UNKNOWN_SOURCES_DECLINED
        } else {
            InstallActivityAction.OPEN_UNKNOWN_SOURCES_SETTINGS
        }
    } else if (hasApkUri) {
        InstallActivityAction.INSTALL_APK
    } else {
        InstallActivityAction.FINISH_MISSING_APK_URI
    }
}
