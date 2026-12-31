package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateTokenNoticesTest {
    @Test
    fun tokenNoticeTextNamesTheSettingsScreen() {
        assertEquals(
            "GitHub rejected the update token. Enter a new token on the Settings screen. Tap this notice to open it.",
            UpdateTokenNotices.textFor(UpdateTokenNotice.INVALID)
        )
    }
}
