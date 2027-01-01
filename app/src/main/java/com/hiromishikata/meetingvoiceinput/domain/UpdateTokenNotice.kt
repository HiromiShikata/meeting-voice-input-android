package com.hiromishikata.meetingvoiceinput.domain

enum class UpdateTokenNotice { INVALID }

object UpdateTokenNotices {
    fun textFor(notice: UpdateTokenNotice): String = when (notice) {
        UpdateTokenNotice.INVALID -> "GitHub rejected the update token. Enter a new token on the Settings screen. Tap this notice to open it."
    }
}
