package com.hiromishikata.meetingvoiceinput.domain

enum class UpdateTokenNotice { MISSING, INVALID }

object UpdateTokenNotices {
    fun textFor(notice: UpdateTokenNotice): String = when (notice) {
        UpdateTokenNotice.MISSING -> "No update token is configured. Enter it in the app's Update token field."
        UpdateTokenNotice.INVALID -> "GitHub rejected the update token. Enter a new token in the app's Update token field."
    }

    fun forToken(token: String): UpdateTokenNotice? =
        if (UpdateAuthorization.headerValue(token) == null) UpdateTokenNotice.MISSING else null

    /** A stored token that GitHub rejects (revoked or expired) must be visible to the owner. */
    fun forResponseCode(code: Int): UpdateTokenNotice? =
        if (code == 401 || code == 403) UpdateTokenNotice.INVALID else null
}
