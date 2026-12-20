package com.hiromishikata.meetingvoiceinput.domain

enum class UpdateTokenNotice { INVALID }

object UpdateTokenNotices {
    fun textFor(notice: UpdateTokenNotice): String = when (notice) {
        UpdateTokenNotice.INVALID -> "GitHub rejected the update token. Enter a new token in the app's Update token field."
    }

    /** A stored token that GitHub rejects (revoked or expired) must be visible to the owner. */
    fun forResponseCode(code: Int, hasStoredToken: Boolean): UpdateTokenNotice? =
        if (hasStoredToken && (code == 401 || code == 403)) UpdateTokenNotice.INVALID else null
}
