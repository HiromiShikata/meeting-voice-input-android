package com.hiromishikata.meetingvoiceinput.domain

data class SetupSavePlan(val saveUpdateCheckTimeUtc: String?, val startImmediateUpdate: Boolean)

object SetupSavePlanner {
    fun plan(link: SetupLink, installedVersionCode: Int): SetupSavePlan = SetupSavePlan(
        saveUpdateCheckTimeUtc = link.updateCheckTimeUtc,
        startImmediateUpdate = VersionPolicy.isUpdateRequired(installedVersionCode, link.minimumVersionCode)
    )
}

enum class UpdateCheckAction { NONE, DOWNLOAD_AND_NOTIFY, DOWNLOAD_ONLY_NOTIFICATION_DENIED }

object UpdateCheckPlanner {
    fun plan(newerReleases: List<ReleaseWithAsset>, notificationsAllowed: Boolean): UpdateCheckAction = when {
        newerReleases.isEmpty() -> UpdateCheckAction.NONE
        notificationsAllowed -> UpdateCheckAction.DOWNLOAD_AND_NOTIFY
        else -> UpdateCheckAction.DOWNLOAD_ONLY_NOTIFICATION_DENIED
    }
}

enum class InsertionMethod { SET_TEXT, PASTE_DICTATED_TEXT, NO_FOCUSED_FIELD, FAILED }

object InsertionMethodPlanner {
    fun plan(hasFocusedEditableField: Boolean, setTextSucceeded: Boolean, pasteSucceeded: Boolean?): InsertionMethod = when {
        !hasFocusedEditableField -> InsertionMethod.NO_FOCUSED_FIELD
        setTextSucceeded -> InsertionMethod.SET_TEXT
        pasteSucceeded == true -> InsertionMethod.PASTE_DICTATED_TEXT
        else -> InsertionMethod.FAILED
    }
}

object TextInsertionGuard { fun shouldInsert(inserted: String): Boolean = inserted.isNotBlank() }

enum class RecordingStart { START, PERMISSION_MISSING }

object RecordingStartPlanner {
    fun plan(recordAudioGranted: Boolean): RecordingStart =
        if (recordAudioGranted) RecordingStart.START else RecordingStart.PERMISSION_MISSING
}

enum class ImmediateUpdateRetry { RETRY, GIVE_UP }

object ImmediateUpdateRetryPlanner {
    fun plan(isImmediateRequest: Boolean, failedWithNetworkError: Boolean, previousAttempts: Int): ImmediateUpdateRetry =
        if (isImmediateRequest && failedWithNetworkError && previousAttempts < 3) ImmediateUpdateRetry.RETRY else ImmediateUpdateRetry.GIVE_UP
}
