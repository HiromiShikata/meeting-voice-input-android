package com.hiromishikata.meetingvoiceinput.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateTokenNoticesTest {
    @Test
    fun rejectedTokenIsReportedAsInvalid() {
        assertEquals(UpdateTokenNotice.INVALID, UpdateTokenNotices.forResponseCode(401))
        assertEquals(UpdateTokenNotice.INVALID, UpdateTokenNotices.forResponseCode(403))
    }

    @Test
    fun otherStatusCodesAreNotTokenProblems() {
        assertNull(UpdateTokenNotices.forResponseCode(200))
        assertNull(UpdateTokenNotices.forResponseCode(404))
        assertNull(UpdateTokenNotices.forResponseCode(500))
    }

    @Test
    fun tokenNoticeTextUsesTheUpdateTokenField() {
        assertEquals(
            "GitHub rejected the update token. Enter a new token in the app's Update token field.",
            UpdateTokenNotices.textFor(UpdateTokenNotice.INVALID)
        )
    }
}
