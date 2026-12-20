package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateTokenNoticesTest {
    @Test
    fun tokenNoticeTextUsesTheUpdateTokenField() {
        assertEquals(
            "GitHub rejected the update token. Enter a new token in the app's Update token field.",
            UpdateTokenNotices.textFor(UpdateTokenNotice.INVALID)
        )
    }
}
